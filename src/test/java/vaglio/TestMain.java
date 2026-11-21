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

    static void t_audit_tail() throws Exception {
        Path f = Files.createTempDirectory("vaglio-tail").resolve("audit.log");
        eq(0, Audit.tail(f, 3).size(), "registro assente");
        for (int i = 1; i <= 4; i++) Audit.append(f, "u", "e" + i, "d" + i);
        List<String> ultime = Audit.tail(f, 2);
        eq(2, ultime.size(), "due voci");
        check(ultime.get(0).contains("|e3|") && ultime.get(1).contains("|e4|"), "ordine: " + ultime);
        eq(4, Audit.tail(f, 99).size(), "piu' voci del presente");
        eq(0, Audit.tail(f, 0).size(), "zero voci");
        try {
            Audit.tail(f, -1);
            check(false, "numero negativo accettato");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("negativo"), e.getMessage());
        }
        Path repo = Files.createTempDirectory("vaglio-tail-cli");
        eq(0, vaglio(repo, "init"), "init");
        Audit.append(repo.resolve(".vaglio/audit.log"), "u", "evento", "dettaglio");
        eq(0, vaglio(repo, "audit-tail", "1"), "cli audit-tail");
        check(stdout.contains("|evento|"), stdout);
        eq(2, vaglio(repo, "audit-tail", "x"), "numero non valido");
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

    // ---- casi limite della riga di comando ----
    static void t_cli_argomenti_e_flag() throws Exception {
        Path repo = Files.createTempDirectory("vaglio-args");
        eq(2, vaglio(repo), "senza comando solo l'aiuto con codice 2");
        eq(0, Main.run(new String[] {"help"}, new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream())), "help come comando");
        eq(0, Main.run(new String[] {"init", "--help"}, new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream())), "--help");
        eq(2, Main.run(new String[] {"--repo"}, new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream())), "valore mancante");
        eq(2, vaglio(repo, "--", "x"), "doppio trattino come posizionale");
        eq(0, vaglio(repo, "list"), "list senza cartella delle modifiche");
        eq("", stdout.strip(), "coda vuota");
        eq(0, vaglio(repo, "init"), "init");
        write(repo, ".vaglio/regole.txt", "# gia presente\n");
        eq(0, vaglio(repo, "init"), "init ripetuto non sovrascrive");
        eq("# gia presente\n", Files.readString(repo.resolve(".vaglio/regole.txt")).replace("\r\n", "\n"), "regole conservate");
        eq(2, vaglio(repo, "key-gen"), "manca NOME");
        eq(2, vaglio(repo, "classify", "--head", "x"), "manca --base");
        eq(2, vaglio(repo, "approve", "1"), "manca --as");
        eq(2, vaglio(repo, "show", "x"), "ID non numerico");
        eq(2, vaglio(repo, "show"), "manca ID");
        eq(2, vaglio(repo, "tests", "1"), "manca l'esito");
        eq(2, vaglio(repo, "tests", "1", "forse", "--as", "ci"), "esito non valido");
        eq(2, vaglio(repo, "submit", "--base", "main"), "manca --head");
        eq(0, vaglio(repo, "audit-verify"), "registro assente = 0 voci");
        check(stdout.contains("0 voci"), stdout);
    }

    static void t_cli_attore_mancante_e_priorita() throws Exception {
        Path repo = repoWithBranch("src/A.java");
        eq(0, vaglio(repo, "init"), "init");
        if (System.getenv("VAGLIO_USER") == null) {
            eq(2, vaglio(repo, "submit", "--head", "feat"), "nessun autore");
            check(stderr.contains("VAGLIO_USER"), stderr);
            eq(2, vaglio(repo, "close", "1"), "nessun attore per close");
        }
        eq(2, vaglio(repo, "submit", "--head", "feat", "--author", "ia", "--priority", "0"), "priorita sotto scala");
        eq(2, vaglio(repo, "submit", "--head", "feat", "--author", "ia", "--priority", "9"), "priorita fuori scala");
        eq(2, vaglio(repo, "submit", "--head", "feat", "--author", "ia", "--priority", "alta"), "priorita non numerica");
        eq(2, vaglio(repo, "submit", "--head", "feat", "--author", "MAIUSC"), "nome non valido");
        eq(0, vaglio(repo, "submit", "--head", "feat", "--base", "main", "--author", "ia", "--title", "t", "--priority", "1"), stderr);
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "ia", "--priority", "3"), stderr);
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "ia"), stderr);
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "ia", "--priority", "2"), stderr);
        eq(0, vaglio(repo, "list"), "list");
        check(stdout.indexOf("[P1]") < stdout.indexOf("[P2]") && stdout.indexOf("[P2]") < stdout.indexOf("[P3]"), "ordine per priorita: " + stdout);
        eq(0, vaglio(repo, "show", "#1"), stderr);
        check(stdout.contains("#1 t") && stdout.contains("src/A.java") && stdout.contains("integrabile: no"), stdout);
        eq(0, vaglio(repo, "close", "2", "--as", "ia"), stderr);
        eq(0, vaglio(repo, "list"), "list");
        check(!stdout.contains("#2 "), "chiusa nascosta: " + stdout);
        eq(0, vaglio(repo, "list", "--tutte"), "list --tutte");
        check(stdout.contains("#2 ") && stdout.contains("(chiusa)"), "chiusa mostrata: " + stdout);
        eq(2, vaglio(repo, "show", "7"), "inesistente");
    }

    // ---- stato, firme e regole ----
    static void t_stato_test_su_altro_commit_e_approvazioni_non_valide() throws Exception {
        Path repo = repoWithBranch("src/A.java");
        vaglio(repo, "init");
        vaglio(repo, "key-gen", "sta1");
        vaglio(repo, "key-gen", "sta2");
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "ia"), stderr);
        vaglio(repo, "tests", "1", "pass", "--as", "ci");
        Path f = repo.resolve(".vaglio/changes/1.properties");
        // test registrati su un altro commit
        String t = Files.readString(f);
        Files.writeString(f, t.replaceAll("testsSha=\\w+", "testsSha=" + "0".repeat(40)));
        eq(1, vaglio(repo, "status", "1"), "test su altro commit");
        check(stdout.contains("commit diverso"), stdout);
        vaglio(repo, "tests", "1", "pass", "--as", "ci");
        // approvazioni: mal formata, su altro commit, dell'autore, con firma sbagliata, e una valida
        vaglio(repo, "approve", "1", "--as", "sta1");
        String p = Files.readString(f);
        String riga = p.lines().filter(l -> l.startsWith("approval.1=")).findFirst().orElseThrow();
        String sha = riga.split("\\|")[2];
        Files.writeString(f, p + "approval.2=mal|formata\n"
                + "approval.3=sta2|approve|" + "1".repeat(40) + "|AAAA\n"
                + "approval.4=ia|approve|" + sha + "|AAAA\n"
                + "approval.5=sta2|approve|" + sha + "|AAAA\n"
                + "approval.10=sta2|approve|" + sha + "|!!!non-base64!!!\n");
        eq(0, vaglio(repo, "status", "1"), "resta valida solo l'approvazione firmata: " + stdout);
        // un revisore che ha approvato e poi respinto: vale l'ultima decisione
        vaglio(repo, "reject", "1", "--as", "sta1");
        eq(1, vaglio(repo, "status", "1"), "respinta");
        eq(2, vaglio(repo, "approve", "1", "--as", "senza-chiave"), "revisore senza chiave privata");
    }

    static void t_regole_richiesti_nominali_e_file_license() throws Exception {
        Path repo = repoWithBranch("src/A.java");
        write(repo, ".vaglio/regole.txt", "\n   \n# commento\nrichiedi.normale = nom1, nom2\nsrc/** = normale\n");
        Rules r = Rules.load(repo);
        eq(List.of("nom1", "nom2"), r.required(Rules.Level.NORMALE), "revisori nominali");
        eq(Rules.Level.BANALE, r.classify("LICENSE"), "licenza");
        vaglio(repo, "init");
        vaglio(repo, "key-gen", "nom1");
        vaglio(repo, "key-gen", "nom2");
        eq(0, vaglio(repo, "submit", "--head", "feat", "--author", "ia"), stderr);
        vaglio(repo, "tests", "1", "pass", "--as", "ci");
        vaglio(repo, "approve", "1", "--as", "nom1");
        eq(1, vaglio(repo, "status", "1"), "manca nom2");
        check(stdout.contains("manca l'approvazione firmata di nom2"), stdout);
        vaglio(repo, "approve", "1", "--as", "nom2");
        eq(0, vaglio(repo, "status", "1"), stdout);
        write(repo, ".vaglio/regole.txt", "senza uguale\n");
        try {
            Rules.load(repo);
            check(false, "riga senza '=' accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("manca '='"), e.getMessage());
        }
    }

    static void t_chiavi_audit_e_git_casi_limite() throws Exception {
        Path repo = Files.createTempDirectory("vaglio-chiavi");
        String prima = System.getProperty("vaglio.home");
        try {
            System.setProperty("vaglio.home", " ");
            check(Keys.privateDir().startsWith(Path.of(System.getProperty("user.home"))), "home vuota -> cartella utente");
            System.clearProperty("vaglio.home");
            check(Keys.privateDir().toString().endsWith("keys"), "senza proprieta ne ambiente");
        } finally {
            System.setProperty("vaglio.home", prima);
        }
        try {
            Keys.checkName(null);
            check(false, "nome nullo accettato");
        } catch (IllegalArgumentException e) {
            check(true, "");
        }
        Keys.generate(repo, "bob");
        try {
            Keys.generate(Files.createTempDirectory("vaglio-altro"), "bob");
            check(false, "chiave privata gia presente accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("già esistente"), e.getMessage());
        }
        Files.delete(Keys.privateDir().resolve("bob.key"));
        try {
            Keys.generate(repo, "bob");
            check(false, "chiave pubblica gia presente accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("già esistente"), e.getMessage());
        }
        Files.delete(repo.resolve(".vaglio/keys/bob.pub"));
        Keys.generate(repo, "bob");
        try {
            Keys.generate(repo, "bob");
            check(false, "chiave duplicata accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("già esistente"), e.getMessage());
        }
        try {
            Keys.sign("senza-chiave", "m");
            check(false, "firma senza chiave");
        } catch (IOException e) {
            check(true, "");
        }
        check(!Keys.verify(repo, "NON VALIDO", "m", "x"), "nome non valido -> false");
        // audit: file assente = 0 voci; riga troncata; riga con troppi campi
        Path a = Files.createTempDirectory("vaglio-audit2").resolve("audit.log");
        eq(0, Audit.verify(a), "assente");
        Audit.append(a, "x", "ev", "d");
        Files.writeString(a, Files.readString(a) + "senza-separatori\n");
        try {
            Audit.verify(a);
            check(false, "riga senza separatori accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("riga 2"), e.getMessage());
        }
        Files.writeString(a, Files.readString(a).replace("senza-separatori\n", "a|b\n"));
        try {
            Audit.verify(a);
            check(false, "riga corta accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("riga 2"), e.getMessage());
        }
        Path a2 = Files.createTempDirectory("vaglio-audit3").resolve("audit.log");
        Audit.append(a2, "x", "ev", "d");
        Files.writeString(a2, Files.readString(a2).replace(Audit.GENESIS, "1" + "0".repeat(63)));
        try {
            Audit.verify(a2);
            check(false, "catena con precedente sbagliato accettata");
        } catch (IOException e) {
            check(e.getMessage().contains("riga 1"), e.getMessage());
        }
        // git: nessuna differenza = elenco vuoto; thread interrotto = IOException con flag ripristinato
        Path g = repoWithBranch("src/A.java");
        eq(List.of(), Git.changedFiles(g, "main", "main"), "nessun file");
        Thread.currentThread().interrupt();
        try {
            Git.run(g, "status");
            check(false, "interruzione ignorata");
        } catch (IOException e) {
            check(Thread.interrupted(), "flag di interruzione ripristinato");
        }
        try {
            Git.run(g, "comando-inesistente");
            check(false, "git fallito accettato");
        } catch (IOException e) {
            check(e.getMessage().contains("git comando-inesistente"), e.getMessage());
        }
    }

    static void t_show_senza_file_integrabile_e_test_falliti() throws Exception {
        Path repo = repoWithBranch("docs/a.md");
        vaglio(repo, "init");
        eq(0, vaglio(repo, "submit", "--head", "main", "--base", "main", "--author", "ia"), stderr);
        eq(0, vaglio(repo, "tests", "1", "fail", "--as", "ci"), stderr);
        eq(1, vaglio(repo, "status", "1"), "test falliti");
        check(stdout.contains("stato: fail"), stdout);
        eq(0, vaglio(repo, "tests", "1", "pass", "--as", "ci"), stderr);
        eq(0, vaglio(repo, "show", "1"), stderr);
        check(stdout.contains("integrabile: si") && !stdout.contains("    -"), stdout);
        if (System.getenv("VAGLIO_USER") == null) eq(2, vaglio(repo, "tests", "1", "pass"), "attore mancante: " + stderr);
    }
}
