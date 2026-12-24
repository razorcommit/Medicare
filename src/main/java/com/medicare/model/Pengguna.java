package com.medicare.model;

/** Model akun pengguna yang login ke aplikasi (tabel pengguna). */
public class Pengguna {
    private int id;
    private String username;
    private String passwordHash;
    private String salt;
    private String nama;
    private String peran; // "admin" atau "kasir"

    public Pengguna() {}

    public Pengguna(int id, String username, String passwordHash, String salt, String nama, String peran) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.nama = nama;
        this.peran = peran;
    }

    public boolean isAdmin() { return "admin".equalsIgnoreCase(peran); }
    public boolean isKasir() { return "kasir".equalsIgnoreCase(peran); }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getSalt() { return salt; }
    public void setSalt(String salt) { this.salt = salt; }
    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = nama; }
    public String getPeran() { return peran; }
    public void setPeran(String peran) { this.peran = peran; }
}
