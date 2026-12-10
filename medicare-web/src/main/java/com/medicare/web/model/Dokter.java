package com.medicare.web.model;

/** Data dokter yang dibutuhkan web (dibaca dari tabel dokter). */
public record Dokter(String nama, String nik, Poli poli, String jadwal) {

    // Getter gaya JavaBean supaya mudah dipakai Thymeleaf dan JSON.
    public String getNama() { return nama; }
    public String getNik() { return nik; }
    public Poli getPoli() { return poli; }
    public String getJadwal() { return jadwal; }
}
