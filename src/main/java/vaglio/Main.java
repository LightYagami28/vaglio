// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Riga di comando di Vaglio. Codici d'uscita: 0 ok, 1 non integrabile/esito negativo, 2 errore d'uso o di sistema. */
public final class Main {
    static final String VERSION = "0.1.0";

    private static final String HELP = """
            Vaglio %s - revisione del codice (funziona su repository git)

            Uso: vaglio [--repo DIR] <comando> [opzioni]

            Comandi:
              init                         crea .vaglio/ con regole di esempio
              key-gen NOME                 crea la coppia di chiavi Ed25519 di un revisore
              classify --base B --head H   mostra livello (banale/normale/sensibile) e file
              submit --head H [--base main] [--author NOME] [--title T] [--priority 1-3]
                                           mette una modifica in coda
              list [--tutte]               coda ordinata per priorita
              show ID                      dettagli di una modifica
              approve ID --as NOME         approvazione firmata (alla testa attuale)
              reject ID --as NOME          richiesta di modifiche firmata
              tests ID pass|fail [--as NOME]  registra l'esito dei test per la testa attuale
              status ID                    esce 0 solo se la modifica e integrabile
              close ID [--as NOME]         toglie la modifica dalla coda
              audit-verify                 controlla la catena del registro d'audit
              audit-tail [N]               mostra le ultime N voci (default 10)
              help | --help                questo testo

            Ambiente: VAGLIO_USER (autore/attore predefinito), VAGLIO_HOME (cartella chiavi private).
            """.formatted(VERSION);

    private Main() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] argv, PrintStream out, PrintStream err) {
        try {
            List<String> pos = new ArrayList<>();
            Map<String, String> opt = new HashMap<>();
            for (int i = 0; i < argv.length; i++) {
                if (argv[i].startsWith("--") && argv[i].length() > 2) {
                    String k = argv[i].substring(2);
                    boolean flag = k.equals("tutte") || k.equals("help");
                    if (flag) opt.put(k, "1");
                    else if (i + 1 < argv.length) opt.put(k, argv[++i]);
                    else throw new IllegalArgumentException("manca il valore di --" + k);
                } else {
                    pos.add(argv[i]);
                }
            }
            if (pos.isEmpty() || opt.containsKey("help") || pos.get(0).equals("help")) {
                out.print(HELP);
                return pos.isEmpty() && !opt.containsKey("help") ? 2 : 0;
            }
            Path repo = Path.of(opt.getOrDefault("repo", ".")).toAbsolutePath().normalize();
            Review rv = new Review(repo);
            String cmd = pos.get(0);
            String who = opt.getOrDefault("as", opt.getOrDefault("author", System.getenv("VAGLIO_USER")));
            switch (cmd) {
                case "init" -> {
                    Path d = repo.resolve(".vaglio");
                    Files.createDirectories(d.resolve("changes"));
                    Path r = d.resolve("regole.txt");
                    if (!Files.exists(r)) {
                        Files.writeString(r, """
                                # glob = livello (la prima che combacia vince; poi valgono le regole predefinite)
                                # **/*.md = banale
                                # src/net/** = sensibile
                                # richiedi.sensibile = claude,light
                                # richiedi.normale = *
                                """);
                    }
                    out.println("Creato " + d);
                }
                case "key-gen" -> {
                    Keys.generate(repo, arg(pos, 1, "NOME"));
                    out.println("Chiave creata. Pubblica: .vaglio/keys/" + pos.get(1) + ".pub (da versionare); privata in " + Keys.privateDir());
                }
                case "classify" -> {
                    List<String> files = Git.changedFiles(repo, Git.rev(repo, need(opt, "base")), Git.rev(repo, need(opt, "head")));
                    Rules rules = Rules.load(repo);
                    out.println("livello: " + rules.classifyAll(files).label());
                    for (String f : files) out.println("  " + rules.classify(f).label() + "  " + f);
                }
                case "submit" -> {
                    String head = need(opt, "head");
                    int id = rv.submit(actor(who), opt.getOrDefault("base", "main"), head,
                            opt.getOrDefault("title", head), Integer.parseInt(opt.getOrDefault("priority", "2")));
                    out.println("Modifica #" + id + " in coda");
                }
                case "list" -> rv.list(opt.containsKey("tutte")).forEach(out::println);
                case "show" -> {
                    int id = id(pos);
                    Properties p = rv.load(id);
                    out.println("#" + id + " " + p.getProperty("title"));
                    for (String k : List.of("author", "base", "head", "headSha", "priority", "level", "tests", "closed")) {
                        out.println("  " + k + ": " + p.getProperty(k));
                    }
                    out.println("  file:");
                    for (String f : p.getProperty("files").split("\n")) if (!f.isEmpty()) out.println("    " + f);
                    Review.Status s = rv.status(id);
                    out.println("  integrabile: " + (s.ok() ? "si" : "no"));
                    s.reasons().forEach(r -> out.println("    - " + r));
                }
                case "approve", "reject" -> {
                    int id = id(pos);
                    rv.decide(id, need(opt, "as"), cmd.equals("approve"));
                    out.println("Registrata (firmata) la decisione su #" + id);
                }
                case "tests" -> {
                    String res = arg(pos, 2, "pass|fail");
                    if (!res.equals("pass") && !res.equals("fail")) throw new IllegalArgumentException("esito: pass o fail");
                    rv.testResult(id(pos), res.equals("pass"), actor(who));
                    out.println("Test registrati: " + res);
                }
                case "status" -> {
                    Review.Status s = rv.status(id(pos));
                    out.println(s.ok() ? "integrabile" : "NON integrabile");
                    s.reasons().forEach(r -> out.println("  - " + r));
                    return s.ok() ? 0 : 1;
                }
                case "close" -> {
                    rv.close(id(pos), actor(who));
                    out.println("Chiusa");
                }
                case "audit-verify" -> out.println("Registro integro: " + Audit.verify(rv.auditFile()) + " voci");
                case "audit-tail" -> {
                    int n = 10;
                    if (pos.size() > 1) {
                        try {
                            n = Integer.parseInt(pos.get(1));
                        } catch (NumberFormatException e) {
                            throw new IllegalArgumentException("numero di voci non valido: " + pos.get(1));
                        }
                    }
                    Audit.tail(rv.auditFile(), n).forEach(out::println);
                }
                default -> throw new IllegalArgumentException("comando sconosciuto: " + cmd + " (vedi --help)");
            }
            return 0;
        } catch (IllegalArgumentException e) {
            err.println("Errore: " + e.getMessage());
        } catch (java.io.IOException | java.security.GeneralSecurityException e) {
            err.println("Errore: " + e.getMessage());
        }
        return 2;
    }

    private static String arg(List<String> pos, int i, String name) {
        if (pos.size() <= i) throw new IllegalArgumentException("manca " + name);
        return pos.get(i);
    }

    private static int id(List<String> pos) {
        String s = arg(pos, 1, "ID").replace("#", "");
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID non valido: " + s);
        }
    }

    private static String need(Map<String, String> opt, String k) {
        String v = opt.get(k);
        if (v == null) throw new IllegalArgumentException("manca --" + k);
        return v;
    }

    private static String actor(String who) {
        if (who == null) throw new IllegalArgumentException("indica --author/--as oppure VAGLIO_USER");
        return who;
    }
}
