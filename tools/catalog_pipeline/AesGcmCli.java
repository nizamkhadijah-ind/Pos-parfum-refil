import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Helper CLI murni JDK untuk enkripsi & dekripsi AES-256-GCM aset katalog pusat T15.
 * Format kompatibel 100% dengan javax.crypto.Cipher("AES/GCM/NoPadding") di Android.
 */
public final class AesGcmCli {
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private AesGcmCli() {}

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: AesGcmCli <genkey|encrypt|decrypt> ...");
            System.exit(2);
        }
        String cmd = args[0];
        switch (cmd) {
            case "genkey" -> {
                byte[] key = new byte[KEY_BYTES];
                new SecureRandom().nextBytes(key);
                System.out.println(Base64.getEncoder().encodeToString(key));
            }
            case "encrypt" -> {
                if (args.length != 5) {
                    System.err.println("Usage: AesGcmCli encrypt <inFile> <outFile> <keyB64> <aadUtf8>");
                    System.exit(2);
                }
                Path inFile = Path.of(args[1]);
                Path outFile = Path.of(args[2]);
                byte[] keyBytes = Base64.getDecoder().decode(args[3]);
                if (keyBytes.length != KEY_BYTES) {
                    throw new IllegalArgumentException("Key must be exactly 32 bytes (256 bits).");
                }
                byte[] aad = args[4].getBytes(StandardCharsets.UTF_8);
                byte[] plaintext = Files.readAllBytes(inFile);
                byte[] iv = new byte[IV_BYTES];
                new SecureRandom().nextBytes(iv);

                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_BITS, iv));
                cipher.updateAAD(aad);
                byte[] ciphertext = cipher.doFinal(plaintext);

                if (outFile.getParent() != null) {
                    Files.createDirectories(outFile.getParent());
                }
                Files.write(outFile, ciphertext);
                System.out.println(Base64.getEncoder().encodeToString(iv));
            }
            case "decrypt" -> {
                if (args.length != 6) {
                    System.err.println("Usage: AesGcmCli decrypt <inFile> <outFile> <keyB64> <ivB64> <aadUtf8>");
                    System.exit(2);
                }
                Path inFile = Path.of(args[1]);
                Path outFile = Path.of(args[2]);
                byte[] keyBytes = Base64.getDecoder().decode(args[3]);
                byte[] iv = Base64.getDecoder().decode(args[4]);
                byte[] aad = args[5].getBytes(StandardCharsets.UTF_8);
                if (keyBytes.length != KEY_BYTES) {
                    throw new IllegalArgumentException("Key must be exactly 32 bytes (256 bits).");
                }
                if (iv.length != IV_BYTES) {
                    throw new IllegalArgumentException("IV must be exactly 12 bytes.");
                }
                byte[] ciphertext = Files.readAllBytes(inFile);

                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_BITS, iv));
                cipher.updateAAD(aad);
                byte[] plaintext = cipher.doFinal(ciphertext);

                if (outFile.getParent() != null) {
                    Files.createDirectories(outFile.getParent());
                }
                Files.write(outFile, plaintext);
                System.out.println("OK");
            }
            default -> {
                System.err.println("Unknown command: " + cmd);
                System.exit(2);
            }
        }
    }
}
