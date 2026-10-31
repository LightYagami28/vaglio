// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package vaglio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Pattern;

/** Firme Ed25519 (JCA). Chiave privata in VAGLIO_HOME (o ~/.vaglio/keys), pubblica nel repo in .vaglio/keys. */
final class Keys {
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9_-]{0,31}");

    private Keys() {}

    static Path privateDir() {
        String h = System.getProperty("vaglio.home", System.getenv("VAGLIO_HOME"));
        Path base = h != null && !h.isBlank() ? Path.of(h) : Path.of(System.getProperty("user.home"), ".vaglio");
        return base.resolve("keys");
    }

    static void checkName(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("nome non valido (a-z, 0-9, _ -, max 32): " + name);
        }
    }

    static void generate(Path repo, String name) throws IOException, GeneralSecurityException {
        checkName(name);
        Path pub = repo.resolve(".vaglio").resolve("keys").resolve(name + ".pub");
        Path priv = privateDir().resolve(name + ".key");
        if (Files.exists(pub) || Files.exists(priv)) throw new IOException("chiave già esistente: " + name);
        KeyPair kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Files.createDirectories(pub.getParent());
        Files.createDirectories(priv.getParent());
        Files.writeString(pub, Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()) + "\n");
        Files.writeString(priv, Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded()) + "\n");
        try {
            Files.setPosixFilePermissions(priv, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException e) {
            // Windows: i permessi seguono la cartella utente
        }
    }

    static String sign(String name, String message) throws IOException, GeneralSecurityException {
        checkName(name);
        byte[] der = Base64.getDecoder().decode(Files.readString(privateDir().resolve(name + ".key")).strip());
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(der)));
        s.update(message.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(s.sign());
    }

    /** False se la chiave pubblica manca o la firma non torna. */
    static boolean verify(Path repo, String name, String message, String sig) {
        try {
            checkName(name);
            byte[] der = Base64.getDecoder().decode(Files.readString(
                    repo.resolve(".vaglio").resolve("keys").resolve(name + ".pub")).strip());
            Signature s = Signature.getInstance("Ed25519");
            s.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der)));
            s.update(message.getBytes(StandardCharsets.UTF_8));
            return s.verify(Base64.getDecoder().decode(sig));
        } catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }
}
