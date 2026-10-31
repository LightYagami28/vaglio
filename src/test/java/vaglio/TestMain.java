// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Mini harness di test nostro: ogni metodo statico {@code t_*} e un test. Uscita 0 solo se tutti passano. */
public final class TestMain {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static String stdout = "";
    private static String stderr = "";

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("vaglio-home");
        System.setProperty("vaglio.home", home.toString());
        for (var m : TestMain.class.getDeclaredMethods()) {
            if (!m.getName().startsWith("t_")) continue;
            try {
                m.invoke(null);
                passed++;
                System.out.println("ok   " + m.getName());
            } catch (Throwable e) {
                Throwable c = e.getCause() != null ? e.getCause() : e;
                failures.add(m.getName() + ": " + c);
                System.out.println("FAIL " + m.getName() + ": " + c);
            }
        }
        System.out.println(passed + " passed, " + failures.size() + " failed");
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    // ---- utilita ----
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void eq(Object exp, Object act, String msg) {
        if (!exp.equals(act)) throw new AssertionError(msg + ": atteso <" + exp + "> trovato <" + act + ">");
    }

    private static int vaglio(Path repo, String... a) {
        List<String> all = new ArrayList<>(List.of("--repo", repo.toString()));
        all.addAll(List.of(a));
        var o = new ByteArrayOutputStream();
        var e = new ByteArrayOutputStream();
        int rc = Main.run(all.toArray(new String[0]), new PrintStream(o, true, StandardCharsets.UTF_8),
                new PrintStream(e, true, StandardCharsets.UTF_8));
        stdout = o.toString(StandardCharsets.UTF_8);
        stderr = e.toString(StandardCharsets.UTF_8);
        return rc;
    }

    private static void write(Path repo, String rel, String content) throws IOException {
        Path f = repo.resolve(rel);
        Files.createDirectories(f.getParent());
        Files.writeString(f, content);
    }

    private static void git(Path repo, String... a) throws IOException {
        List<String> cmd = new ArrayList<>(List.of("-c", "user.name=t", "-c", "user.email=t@example.org",
                "-c", "commit.gpgsign=false", "-c", "core.hooksPath=" + (System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null")));
        cmd.addAll(List.of(a));
        Git.run(repo, cmd.toArray(new String[0]));
    }

    /** Repo git temporaneo con main e un ramo "feat" che tocca i file indicati. */
    private static Path repoWithBranch(String... files) throws IOException {
        Path repo = Files.createTempDirectory("vaglio-repo");
        git(repo, "init", "-q", "-b", "main");
        write(repo, "base.txt", "base\n");
        git(repo, "add", "-A");
        git(repo, "commit", "-q", "-m", "base");
        git(repo, "checkout", "-q", "-b", "feat");
        for (String f : files) write(repo, f, "x\n");
        git(repo, "add", "-A");
        git(repo, "commit", "-q", "-m", "feat");
        return repo;
    }

    // ---- classificazione ----
    static void t_classifica_per_tipo_e_percorso() throws IOException {
        Rules r = Rules.load(Files.createTempDirectory("vaglio-norules"));
        eq(Rules.Level.BANALE, r.classify("README.md"), "md");
        eq(Rules.Level.BANALE, r.classify("docs/a.html"), "docs");
        eq(Rules.Level.NORMALE, r.classify("src/Util.java"), "java");
        eq(Rules.Level.SENSIBILE, r.classify("src/crypto/Aes.java"), "crypto");
        eq(Rules.Level.SENSIBILE, r.classify("db/migrations/1.sql"), "sql");
        eq(Rules.Level.SENSIBILE, r.classify(".github/workflows/ci.yml"), "workflow");
        eq(Rules.Level.SENSIBILE, r.classifyAll(List.of("README.md", "src/Auth.java")), "massimo");
        eq(Rules.Level.BANALE, r.classifyAll(List.of()), "vuoto");
    }

    static void t_regole_di_repo_hanno_la_precedenza() throws IOException {
        Path repo = Files.createTempDirectory("vaglio-rules");
        write(repo, ".vaglio/regole.txt", "# c\nsrc/net/**=sensibile\n**/*.md = normale\nrichiedi.sensibile = claude,light\n");
        Rules r = Rules.load(repo);
        eq(Rules.Level.SENSIBILE, r.classify("src/net/Sock.java"), "regola cartella");
        eq(Rules.Level.NORMALE, r.classify("docs/x.md"), "regola sovrascrive predefinita");
        eq(List.of("claude", "light"), r.required(Rules.Level.SENSIBILE), "richiesti");
        write(repo, ".vaglio/regole.txt", "src/** = enorme\n");
        try {
            Rules.load(repo);
            check(false, "doveva rifiutare livello sconosciuto");
        } catch (IOException e) {
            check(e.getMessage().contains("riga 1"), e.getMessage());
        }
    }

    // ---- audit ----
    static void t_audit_catena_e_manomissione() throws IOException {
        Path f = Files.createTempDirectory("vaglio-audit").resolve("audit.log");
        Audit.append(f, "a", "e1", "uno|due\nrighe");
        Audit.append(f, "b", "e2", "x");
        Audit.append(f, "c", "e3", "y");
        eq(3, Audit.verify(f), "voci");
        String txt = Files.readString(f);
        Files.writeString(f, txt.replace("|e2|", "|eX|"));
        try {
            Audit.verify(f);
            check(false, "manomissione non rilevata");
        } catch (IOException e) {
            check(e.getMessage().contains("riga 2"), e.getMessage());
        }
        Files.writeString(f, txt.substring(txt.indexOf('\n') + 1));
        try {
            Audit.verify(f);
            check(false, "riga tolta non rilevata");
        } catch (IOException e) {
            check(true, "");
        }
    }

    // ---- firme ----
    static void t_firma_ed25519() throws Exception {
        Path repo = Files.createTempDirectory("vaglio-keys");
        Keys.generate(repo, "alice");
        String sig = Keys.sign("alice", "msg");
        check(Keys.verify(repo, "alice", "msg", sig), "firma valida");
        check(!Keys.verify(repo, "alice", "msg2", sig), "messaggio diverso");
        check(!Keys.verify(repo, "bob", "msg", sig), "chiave assente");
        try {
            Keys.checkName("../x");
            check(false, "nome pericoloso accettato");
        } catch (IllegalArgumentException e) {
            check(true, "");
        }
    }

    // ---- flusso completo su git ----
    static void t_flusso_normale_con_git() throws Exception {
        Path repo = repoWithBranch("src/Util.java");
        eq(0, vaglio(repo, "init"), "init");
        eq(0, vaglio(repo, "key-gen", "revis"), "key-gen");
        eq(0, vaglio(repo, "classify", "--base", "main", "--head", "feat"), stderr);
        check(stdout.contains("livello: normale"), stdout);
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "ialocale", "--title", "util"), stderr);
        eq(1, vaglio(repo, "status", "1"), "senza test ne approvazioni");
        check(stdout.contains("test non superati") && stdout.contains("almeno un revisore"), stdout);
        eq(0, vaglio(repo, "tests", "1", "pass", "--as", "ci"), stderr);
        eq(1, vaglio(repo, "status", "1"), "mancano le approvazioni");
        eq(0, vaglio(repo, "approve", "1", "--as", "revis"), stderr);
        eq(0, vaglio(repo, "status", "1"), "ora integrabile: " + stdout);
        check(vaglio(repo, "list") == 0 && stdout.contains("#1 [P2] normale ialocale: util"), stdout);
        eq(0, vaglio(repo, "close", "1", "--as", "revis"), stderr);
        eq(0, vaglio(repo, "list"), "list");
        eq("", stdout.strip(), "chiusa non in coda");
        eq(0, vaglio(repo, "audit-verify"), stderr);
        check(stdout.contains("4 voci"), stdout);
    }

    static void t_sensibile_richiede_claude_e_autore_non_si_auto_approva() throws Exception {
        Path repo = repoWithBranch("src/crypto/Aes.java");
        vaglio(repo, "init");
        vaglio(repo, "key-gen", "claude");
        vaglio(repo, "key-gen", "altro");
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "altro"), stderr);
        vaglio(repo, "tests", "1", "pass", "--as", "ci");
        eq(0, vaglio(repo, "approve", "1", "--as", "claude"), stderr);
        eq(2, vaglio(repo, "approve", "1", "--as", "altro"), "auto-approvazione");
        check(stderr.contains("propria"), stderr);
        eq(0, vaglio(repo, "status", "1"), stdout);
        vaglio(repo, "reject", "1", "--as", "claude");
        eq(1, vaglio(repo, "status", "1"), "ultima decisione vince");
        check(stdout.contains("modifiche richieste da claude"), stdout);
    }

    static void t_banale_basta_il_test_e_nuovo_commit_invalida() throws Exception {
        Path repo = repoWithBranch("docs/a.md");
        vaglio(repo, "init");
        vaglio(repo, "submit", "--head", "feat", "--author", "ia");
        eq(1, vaglio(repo, "status", "1"), "senza test");
        vaglio(repo, "tests", "1", "pass", "--as", "ci");
        eq(0, vaglio(repo, "status", "1"), "banale con test: " + stdout);
        write(repo, "src/New.java", "y\n");
        git(repo, "add", "-A");
        git(repo, "commit", "-q", "-m", "altro");
        eq(1, vaglio(repo, "status", "1"), "testa cambiata");
        check(stdout.contains("cambiata"), stdout);
    }

    static void t_firma_manomessa_non_conta() throws Exception {
        Path repo = repoWithBranch("src/A.java");
        vaglio(repo, "init");
        vaglio(repo, "key-gen", "rev");
        vaglio(repo, "submit", "--head", "feat", "--author", "ia");
        vaglio(repo, "tests", "1", "pass", "--as", "ci");
        vaglio(repo, "approve", "1", "--as", "rev");
        Path f = repo.resolve(".vaglio/changes/1.properties");
        String t = Files.readString(f);
        Files.writeString(f, t.replace("rev|approve|", "rev|reject|").replaceAll("level=\\w+", "level=normale"));
        // la decisione e cambiata ma la firma no: viene scartata, quindi manca l'approvazione
        eq(1, vaglio(repo, "status", "1"), stdout);
        check(stdout.contains("almeno un revisore"), stdout);
    }

    static void t_cli_help_e_errori() throws Exception {
        Path repo = Files.createTempDirectory("vaglio-cli");
        eq(0, vaglio(repo, "--help"), "help");
        check(stdout.contains("Uso: vaglio") && stdout.contains("approve"), stdout);
        eq(2, vaglio(repo, "boh"), "comando sconosciuto");
        eq(2, vaglio(repo, "status", "99"), "id inesistente");
        eq(2, vaglio(repo, "submit", "--head", "nonesiste", "--author", "x"), "ramo inesistente");
    }
}
