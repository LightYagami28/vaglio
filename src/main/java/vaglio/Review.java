// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

/** Coda di revisione: una modifica = un file {@code .vaglio/changes/N.properties}; ogni decisione va nell'audit. */
final class Review {
    /** Esito del controllo di integrabilità. */
    record Status(boolean ok, List<String> reasons) {}

    private final Path repo;
    private final Path dir;
    private final Path audit;

    Review(Path repo) {
        this.repo = repo;
        this.dir = repo.resolve(".vaglio").resolve("changes");
        this.audit = repo.resolve(".vaglio").resolve("audit.log");
    }

    Path auditFile() {
        return audit;
    }

    int submit(String author, String base, String head, String title, int priority) throws IOException {
        Keys.checkName(author);
        if (priority < 1 || priority > 3) throw new IllegalArgumentException("priorità da 1 (alta) a 3 (bassa)");
        String baseSha = Git.rev(repo, base);
        String headSha = Git.rev(repo, head);
        List<String> files = Git.changedFiles(repo, baseSha, headSha);
        Rules rules = Rules.load(repo);
        Rules.Level level = rules.classifyAll(files);
        Files.createDirectories(dir);
        int id = 1;
        while (true) {
            try {
                Files.createFile(dir.resolve(id + ".properties"));
                break;
            } catch (FileAlreadyExistsException e) {
                id++;
            }
        }
        Properties p = new Properties();
        p.setProperty("title", title);
        p.setProperty("author", author);
        p.setProperty("base", base);
        p.setProperty("head", head);
        p.setProperty("headSha", headSha);
        p.setProperty("priority", String.valueOf(priority));
        p.setProperty("level", level.label());
        p.setProperty("files", String.join("\n", files));
        p.setProperty("tests", "none");
        p.setProperty("closed", "false");
        save(id, p);
        Audit.append(audit, author, "submit", "#" + id + " " + level.label() + " " + headSha);
        return id;
    }

    void decide(int id, String reviewer, boolean approve) throws IOException, GeneralSecurityException {
        Properties p = load(id);
        if (reviewer.equals(p.getProperty("author"))) throw new IOException("l'autore non può revisionare la propria modifica");
        String sha = Git.rev(repo, p.getProperty("head"));
        String decision = approve ? "approve" : "reject";
        String sig = Keys.sign(reviewer, message(id, sha, reviewer, decision));
        int n = p.stringPropertyNames().stream().filter(k -> k.startsWith("approval."))
                .mapToInt(k -> {
                    try { return Integer.parseInt(k.substring(9)); } catch (NumberFormatException e) { return -1; }
                }).max().orElse(0);
        p.setProperty("approval." + (n + 1), reviewer + "|" + decision + "|" + sha + "|" + sig);
        save(id, p);
        Audit.append(audit, reviewer, decision, "#" + id + " " + sha);
    }

    void testResult(int id, boolean pass, String actor) throws IOException {
        Keys.checkName(actor);
        Properties p = load(id);
        p.setProperty("tests", pass ? "pass" : "fail");
        p.setProperty("testsSha", Git.rev(repo, p.getProperty("head")));
        save(id, p);
        Audit.append(audit, actor, pass ? "tests-pass" : "tests-fail", "#" + id);
    }

    void close(int id, String actor) throws IOException {
        Keys.checkName(actor);
        Properties p = load(id);
        p.setProperty("closed", "true");
        save(id, p);
        Audit.append(audit, actor, "close", "#" + id);
    }

    Status status(int id) throws IOException {
        Properties p = load(id);
        List<String> why = new ArrayList<>();
        String sha = Git.rev(repo, p.getProperty("head"));
        if (!sha.equals(p.getProperty("headSha"))) {
            why.add("la testa " + p.getProperty("head") + " è cambiata dopo l'invio: reinvia la modifica");
        }
        if (!"pass".equals(p.getProperty("tests"))) why.add("test non superati (stato: " + p.getProperty("tests") + ")");
        else if (!sha.equals(p.getProperty("testsSha"))) why.add("test registrati su un commit diverso dalla testa");
        // l'ultima decisione valida di ogni revisore, sul commit attuale, con firma verificata
        Map<String, String> last = new LinkedHashMap<>();
        for (String k : p.stringPropertyNames().stream().sorted(Comparator.comparingInt(s -> {
            if (!s.startsWith("approval.")) return -1;
            try { return Integer.parseInt(s.substring(9)); } catch (NumberFormatException e) { return -1; }
        })).toList()) {
            if (!k.startsWith("approval.")) continue;
            String[] f = p.getProperty(k).split("\\|");
            if (f.length == 4 && f[2].equals(sha) && !f[0].equals(p.getProperty("author"))
                    && Keys.verify(repo, f[0], message(id, f[2], f[0], f[1]), f[3])) {
                last.put(f[0], f[1]);
            }
        }
        last.forEach((who, d) -> {
            if (d.equals("reject")) why.add("modifiche richieste da " + who);
        });
        List<String> req = Rules.load(repo).required(Rules.Level.parse(p.getProperty("level")));
        if (req.equals(List.of("*"))) {
            if (!last.containsValue("approve")) why.add("serve l'approvazione di almeno un revisore");
        } else {
            for (String who : req) {
                if (!"approve".equals(last.get(who))) why.add("manca l'approvazione firmata di " + who);
            }
        }
        return new Status(why.isEmpty(), why);
    }

    /** Righe riassuntive, ordinate per priorità e numero; le chiuse solo con {@code all}. */
    List<String> list(boolean all) throws IOException {
        List<int[]> rows = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.list(dir)) {
                s.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".properties"))
                        .forEach(n -> ids.add(Integer.parseInt(n.substring(0, n.length() - 11))));
            }
        }
        List<String> out = new ArrayList<>();
        for (int id : ids) {
            Properties p = load(id);
            if (p.getProperty("closed").equals("true") && !all) continue;
            rows.add(new int[] {Integer.parseInt(p.getProperty("priority")), id});
        }
        rows.sort(Comparator.<int[]>comparingInt(r -> r[0]).thenComparingInt(r -> r[1]));
        for (int[] r : rows) {
            Properties p = load(r[1]);
            out.add("#" + r[1] + " [P" + r[0] + "] " + p.getProperty("level") + " " + p.getProperty("author") + ": "
                    + p.getProperty("title") + (p.getProperty("closed").equals("true") ? " (chiusa)" : ""));
        }
        return out;
    }

    Properties load(int id) throws IOException {
        Path f = dir.resolve(id + ".properties");
        if (!Files.exists(f)) throw new IOException("modifica #" + id + " inesistente");
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        return p;
    }

    private void save(int id, Properties p) throws IOException {
        Path f = dir.resolve(id + ".properties");
        try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
            p.store(w, null);
        }
    }

    private static String message(int id, String sha, String reviewer, String decision) {
        return "vaglio-v1\nid=" + id + "\nsha=" + sha + "\nreviewer=" + reviewer + "\ndecision=" + decision;
    }
}
