package pclock;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Stores the enrolled fingerprint capture encrypted at rest under
 * %APPDATA%/PcFingerprintLock/enrolled.dat
 *
 * The encryption key is derived from a passphrase you set once (kept only
 * in memory / re-entered on service start) rather than hardcoded, so the
 * enrolled biometric blob isn't sitting in plaintext on disk.
 */
public class TemplateStore {

    private final Path storeFile;

    public TemplateStore() {
        String appData = System.getenv("APPDATA");
        Path dir = Paths.get(appData != null ? appData : System.getProperty("user.home"), "PcFingerprintLock");
        try { Files.createDirectories(dir); } catch (IOException e) { throw new RuntimeException(e); }
        this.storeFile = dir.resolve("enrolled.dat");
    }

    public boolean hasEnrollment() {
        return Files.exists(storeFile);
    }

    public void save(String pidXml, char[] passphrase) throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt), new IvParameterSpec(iv));
        byte[] ciphertext = cipher.doFinal(pidXml.getBytes(StandardCharsets.UTF_8));

        // file layout: salt(16) | iv(16) | ciphertext
        try (var out = Files.newOutputStream(storeFile, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
            out.write(salt);
            out.write(iv);
            out.write(ciphertext);
        }
    }

    public String load(char[] passphrase) throws Exception {
        byte[] all = Files.readAllBytes(storeFile);
        byte[] salt = new byte[16];
        byte[] iv = new byte[16];
        System.arraycopy(all, 0, salt, 0, 16);
        System.arraycopy(all, 16, iv, 0, 16);
        byte[] ciphertext = new byte[all.length - 32];
        System.arraycopy(all, 32, ciphertext, 0, ciphertext.length);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), new IvParameterSpec(iv));
        byte[] plain = cipher.doFinal(ciphertext);
        return new String(plain, StandardCharsets.UTF_8);
    }

    private static SecretKeySpec deriveKey(char[] passphrase, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, 65536, 256);
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] keyBytes = factory.generateSecret(spec).getEncoded();
        return new SecretKeySpec(keyBytes, "AES");
    }
}
