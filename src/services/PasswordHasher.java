package services;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class PasswordHasher {
    private static final String FORMAT = "pbkdf2-sha256";
    private static final int MIN_ITERATIONS = 600_000;
    private static final int MAX_ITERATIONS = 5_000_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;

    private final SecureRandom random = new SecureRandom();
    private final int iterations;

    public PasswordHasher() {
        this(configuredIterations());
    }

    private static int configuredIterations() {
        String value = System.getenv("STUDYCALENDAR_PBKDF2_ITERATIONS");
        if (value == null) return MIN_ITERATIONS;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("STUDYCALENDAR_PBKDF2_ITERATIONS must be an integer");
        }
    }

    public PasswordHasher(int iterations) {
        if (!supported(iterations)) {
            throw new IllegalArgumentException("Unsupported PBKDF2 iteration count");
        }
        this.iterations = iterations;
    }

    public String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] hash = derive(password, salt, iterations);
        Base64.Encoder encoder = Base64.getEncoder();
        return FORMAT + "$" + iterations + "$" + encoder.encodeToString(salt)
                + "$" + encoder.encodeToString(hash);
    }

    public boolean verify(String password, String stored) {
        if (stored == null || stored.length() > 128) return false;
        String[] fields = stored.split("\\$", -1);
        if (fields.length != 4 || !FORMAT.equals(fields[0])) return false;

        int count;
        byte[] salt;
        byte[] expected;
        try {
            count = Integer.parseInt(fields[1]);
            salt = Base64.getDecoder().decode(fields[2]);
            expected = Base64.getDecoder().decode(fields[3]);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!supported(count) || salt.length != SALT_BYTES || expected.length != HASH_BYTES) {
            return false;
        }
        return MessageDigest.isEqual(expected, derive(password, salt, count));
    }

    private static boolean supported(int count) {
        return count >= MIN_ITERATIONS && count <= MAX_ITERATIONS;
    }

    private static byte[] derive(String password, byte[] salt, int count) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, count, HASH_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }
}
