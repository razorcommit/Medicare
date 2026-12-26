package com.medicare.model;

import com.medicare.util.PasswordUtil;

import java.io.Serializable;
import java.security.MessageDigest;

/**
 * Akun login. Untuk role DOKTER, akun terhubung ke objek Dokter.
 * Password tidak disimpan sebagai teks biasa, melainkan hash PBKDF2 + salt
 * (lihat {@link PasswordUtil}), karena data akun sekarang ikut tersimpan ke file.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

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
        this.salt = PasswordUtil.buatSalt();
        this.hash = PasswordUtil.hash(password, this.salt);
    }

    public boolean cocok(String user, String pass) {
        if (!username.equals(user) || pass == null) return false;
        return PasswordUtil.cocok(pass, salt, hash);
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
