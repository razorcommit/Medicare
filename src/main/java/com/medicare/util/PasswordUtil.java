package com.medicare.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Utilitas hashing password: PBKDF2-HMAC-SHA256 + salt acak.
 * Password asli tidak pernah disimpan; verifikasi memakai perbandingan waktu-konstan.
 * Parameter (16 byte salt, 120.000 iterasi, 256 bit) dipertahankan agar akun lama tetap bisa login.
 */
public final class PasswordUtil {
    private static final String ALGORITMA = "PBKDF2WithHmacSHA256";
    private static final int ITERASI = 120_000;
    private static final int PANJANG_SALT_BYTE = 16;
    private static final int PANJANG_HASH_BIT = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {}

    /** Membuat salt acak baru dalam format Base64. */
    public static String buatSalt() {
        byte[] salt = new byte[PANJANG_SALT_BYTE];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** Meng-hitung hash password memakai salt Base64 yang diberikan. */
    public static String hash(String password, String saltBase64) {
        if (password == null || saltBase64 == null) {
            throw new IllegalArgumentException("Password dan salt wajib diisi.");
        }
        byte[] salt;
        try {
            salt = Base64.getDecoder().decode(saltBase64);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Format salt tidak valid.", e);
        }
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERASI, PANJANG_HASH_BIT);
        try {
            byte[] hasil = SecretKeyFactory.getInstance(ALGORITMA).generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hasil);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Gagal memproses password.", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Memeriksa apakah password cocok dengan hash dan salt tersimpan (tahan timing attack). */
    public static boolean cocok(String password, String saltBase64, String hashBase64) {
        if (password == null || saltBase64 == null || hashBase64 == null) return false;
        try {
            String hitung = hash(password, saltBase64);
            return MessageDigest.isEqual(hitung.getBytes(StandardCharsets.UTF_8),
                    hashBase64.getBytes(StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
