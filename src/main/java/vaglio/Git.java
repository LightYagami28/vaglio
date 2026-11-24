// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Ponte verso git: usa solo il binario git installato. */
final class Git {
    private Git() {}

    static String run(Path dir, String... args) throws IOException {
        List<String> cmd = new ArrayList<>();
        cmd.add("git");
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).start();
        p.getOutputStream().close();
        byte[][] err = new byte[1][];
        Thread t = new Thread(() -> {
            try {
                err[0] = p.getErrorStream().readAllBytes();
            } catch (IOException e) {
                err[0] = new byte[0];
            }
        });
        t.setDaemon(true);
        t.start();
        byte[] out = p.getInputStream().readAllBytes();
        try {
            t.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
        try {
            if (p.waitFor() != 0) {
                String msg = err[0] == null ? "" : new String(err[0], StandardCharsets.UTF_8).trim();
                throw new IOException("git " + String.join(" ", args) + ": " + msg);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
        return new String(out, StandardCharsets.UTF_8);
    }

    static String rev(Path dir, String ref) throws IOException {
        return run(dir, "rev-parse", "--verify", "--end-of-options", ref + "^{commit}").trim();
    }

    /** File toccati da base...head (rinomine viste come cancella+aggiungi). */
    static List<String> changedFiles(Path dir, String base, String head) throws IOException {
        String out = run(dir, "diff", "--name-only", "--no-renames", "-z", base + "..." + head, "--");
        List<String> files = new ArrayList<>();
        for (String f : out.split("\0")) {
            if (!f.isEmpty()) files.add(f);
        }
        return files;
    }
}
