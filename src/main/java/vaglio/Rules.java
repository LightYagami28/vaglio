// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Classificazione semantica per percorso e tipo file.
 * File {@code .vaglio/regole.txt}: righe {@code glob = livello} (la prima che combacia vince)
 * e {@code richiedi.livello = a,b} (tutti i revisori elencati; {@code *} = uno qualsiasi).
 */
final class Rules {
    enum Level {
        BANALE, NORMALE, SENSIBILE;

        static Level parse(String s) {
            return valueOf(s.trim().toUpperCase(Locale.ROOT));
        }

        String label() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private record Rule(PathMatcher matcher, Level level) {}

    private static final List<String> DOC_EXT = List.of(".md", ".txt", ".rst", ".adoc");
    // shortcut: euristica a sottostringhe, falsi positivi verso "sensibile" (lato sicuro); upgrade: analisi semantica del diff
    private static final List<String> SENSITIVE = List.of("secur", "sicurez", "crypt", "cript", "auth", "permis",
            "permess", "migrat", "network", "/rete/", "secret", "segret", ".sql", ".pem", ".key", ".github/workflows");

    private final List<Rule> rules = new ArrayList<>();
    private final Map<Level, List<String>> required = new HashMap<>();

    Rules() {
        required.put(Level.BANALE, List.of());
        required.put(Level.NORMALE, List.of("*"));
        required.put(Level.SENSIBILE, List.of("claude"));
    }

    static Rules load(Path repo) throws IOException {
        Rules r = new Rules();
        Path f = repo.resolve(".vaglio").resolve("regole.txt");
        if (!Files.exists(f)) return r;
        int n = 0;
        for (String raw : Files.readAllLines(f, StandardCharsets.UTF_8)) {
            n++;
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int eq = line.lastIndexOf('=');
            if (eq < 0) throw new IOException("regole.txt riga " + n + ": manca '='");
            String key = line.substring(0, eq).strip();
            String val = line.substring(eq + 1).strip();
            try {
                if (key.startsWith("richiedi.")) {
                    r.required.put(Level.parse(key.substring(9)), List.of(val.split("\\s*,\\s*")));
                } else {
                    r.rules.add(new Rule(FileSystems.getDefault().getPathMatcher("glob:" + key), Level.parse(val)));
                }
            } catch (IllegalArgumentException e) {
                throw new IOException("regole.txt riga " + n + ": " + e.getMessage());
            }
        }
        return r;
    }

    Level classify(String path) {
        Path p = Path.of(path);
        for (Rule r : rules) {
            if (r.matcher.matches(p)) return r.level;
        }
        String low = path.toLowerCase(Locale.ROOT);
        for (String ext : DOC_EXT) {
            if (low.endsWith(ext)) return Level.BANALE;
        }
        if (low.startsWith("docs/") || low.equals("license")) return Level.BANALE;
        String slashed = "/" + low;
        for (String s : SENSITIVE) {
            if (slashed.contains(s)) return Level.SENSIBILE;
        }
        return Level.NORMALE;
    }

    /** Il livello della modifica è il massimo tra i file; nessun file = banale. */
    Level classifyAll(List<String> files) {
        Level max = Level.BANALE;
        for (String f : files) {
            Level l = classify(f);
            if (l.compareTo(max) > 0) max = l;
        }
        return max;
    }

    List<String> required(Level l) {
        return required.get(l);
    }
}
