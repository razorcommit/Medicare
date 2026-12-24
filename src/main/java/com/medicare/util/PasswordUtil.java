package com.medicare.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Utilitas hash password PBKDF2 + salt. Password asli tidak pernah disimpan. */
public final class PasswordUtil {
    private static final int ITERASI = 120_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {}

    public static String buatSalt() {
        byte[] s = new byte[16];
        RANDOM.nextBytes(s);
        return Base64.getEncoder().encodeToString(s);
    }

    public static String hash(String password, String saltBase64) {
        try {
            byte[] salt = Base64.getDecoder().decode(saltBase64);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERASI, 256);
            byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(h);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Gagal memproses password.", e);
        }
    }

    public static boolean cocok(String password, String saltBase64, String hashTersimpan) {
        if (password == null || saltBase64 == null || hashTersimpan == null) return false;
        return MessageDigest.isEqual(hash(password, saltBase64).getBytes(), hashTersimpan.getBytes());
    }
}
