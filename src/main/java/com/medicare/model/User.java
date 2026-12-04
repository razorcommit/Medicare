package com.medicare.model;

import java.io.Serializable;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Akun login. Untuk role DOKTER, akun terhubung ke objek Dokter.
 * Password tidak disimpan sebagai teks biasa, melainkan hash PBKDF2 + salt,
 * karena data akun sekarang ikut tersimpan ke file.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final int ITERASI = 120_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String username;
    private String salt;
    private String hash;
    private String namaTampil;
    private final Role role;
    private final Dokter dokter; // null kecuali role DOKTER
    private String nik; // untuk verifikasi lupa password akun non-dokter (dokter memakai NIK pada objek Dokter)

    public User(String username, String password, String namaTampil, Role role, Dokter dokter) {
        this.username = username;
        this.namaTampil = namaTampil;
        this.role = role;
        this.dokter = dokter;
        setPassword(password);
    }

    /** Konstruktor untuk memuat data dari database dengan salt dan hash yang sudah ada. */
    public User(String username, String salt, String hash, String namaTampil, Role role, Dokter dokter, String nik) {
        this.username = username;
        this.salt = salt;
        this.hash = hash;
        this.namaTampil = namaTampil;
        this.role = role;
        this.dokter = dokter;
        this.nik = nik;
    }

    public final void setPassword(String password) {
        byte[] s = new byte[16];
        RANDOM.nextBytes(s);
        this.salt = Base64.getEncoder().encodeToString(s);
        this.hash = hitung(password, s);
    }

    public boolean cocok(String user, String pass) {
        if (!username.equals(user) || pass == null) return false;
        byte[] s = Base64.getDecoder().decode(salt);
        return MessageDigest.isEqual(hash.getBytes(), hitung(pass, s).getBytes());
    }

    private static String hitung(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERASI, 256);
            byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(h);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Gagal memproses password.", e);
        }
    }

    public void setNik(String nik) { this.nik = nik; }

    /** True bila akun ini punya NIK terdaftar untuk verifikasi lupa password. */
    public boolean punyaNik() { return nikTerdaftar() != null && !nikTerdaftar().isEmpty(); }

    private String nikTerdaftar() {
        return role == Role.DOKTER && dokter != null ? dokter.getNik() : nik;
    }

    /** Memeriksa NIK yang dimasukkan terhadap NIK terdaftar (perbandingan waktu-konstan). */
    public boolean cocokNik(String masukan) {
        String asli = nikTerdaftar();
        if (asli == null || asli.isEmpty() || masukan == null) return false;
        return MessageDigest.isEqual(asli.getBytes(), masukan.trim().getBytes());
    }

    public String getUsername() { return username; }
    public String getNamaTampil() { return namaTampil; }
    public void setNamaTampil(String namaTampil) { this.namaTampil = namaTampil; }
    public Role getRole() { return role; }
    public Dokter getDokter() { return dokter; }
    public String getSalt() { return salt; }
    public String getHash() { return hash; }
    public String getNik() { return nik; }
}
