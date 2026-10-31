// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Registro append-only con catena di hash: riga {@code seq|ora|attore|evento|dettaglio|hashPrec|hash}.
 * Modificare o togliere una riga rompe la catena (verify). Limite: chi può riscrivere tutto il file
 * ricalcola la catena; per l'ancoraggio esterno vedi SPEC.md.
 */
final class Audit {
    static final String GENESIS = "0".repeat(64);

    private Audit() {}

    static synchronized void append(Path file, String actor, String event, String detail) throws IOException {
        Files.createDirectories(file.getParent());
        try (FileChannel ch = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.READ,
                StandardOpenOption.WRITE)) {
            ch.lock(); // rilasciato alla chiusura del canale
            ByteBuffer buf = ByteBuffer.allocate((int) ch.size());
            while (buf.hasRemaining() && ch.read(buf) > 0) { /* legge tutto */ }
            String all = new String(buf.array(), StandardCharsets.UTF_8);
            String[] lines = all.isEmpty() ? new String[0] : all.split("\n");
            String prev = GENESIS;
            if (lines.length > 0) {
                String[] f = lines[lines.length - 1].split("\\|", -1);
                prev = f[f.length - 1];
            }
            String body = (lines.length + 1) + "|" + Instant.now() + "|" + clean(actor) + "|" + clean(event) + "|"
                    + clean(detail) + "|" + prev;
            String line = body + "|" + hash(prev + body) + "\n";
            ch.position(ch.size());
            ch.write(ByteBuffer.wrap(line.getBytes(StandardCharsets.UTF_8)));
        }
    }

    /** Numero di voci se la catena è integra, altrimenti IOException. */
    static int verify(Path file) throws IOException {
        if (!Files.exists(file)) return 0;
        String prev = GENESIS;
        int n = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            n++;
            int cut = line.lastIndexOf('|');
            String[] f = line.split("\\|", -1);
            if (cut < 0 || f.length != 7 || !f[0].equals(String.valueOf(n)) || !f[5].equals(prev)
                    || !f[6].equals(hash(prev + line.substring(0, cut)))) {
                throw new IOException("registro d'audit corrotto alla riga " + n);
            }
            prev = f[6];
        }
        return n;
    }

    private static String clean(String s) {
        return s.replaceAll("[|\\r\\n]", " ");
    }

    private static String hash(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
