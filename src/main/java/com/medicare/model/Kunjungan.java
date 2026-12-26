package com.medicare.model;

import java.time.LocalDateTime;

/** Satu kunjungan pasien dari pendaftaran sampai pembayaran (menggantikan Antrean). */
public class Kunjungan implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    public enum Status {
        MENUNGGU_PEMERIKSAAN("Menunggu Pemeriksaan"),
        MENUNGGU_APOTEK("Menunggu Apotek"),
        MENUNGGU_PEMBAYARAN("Menunggu Pembayaran"),
        SELESAI("Selesai"),
        BATAL("Batal");

        private final String label;
        Status(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final String nomorAntrean;
    private final Pasien pasien;
    private final Dokter dokter;
    private final Poli poli;
    private Dokter dokterPemeriksa; // dokter yang memanggil/memeriksa (bisa pengganti)
    private LocalDateTime waktuDaftar = LocalDateTime.now();
    private Status status = Status.MENUNGGU_PEMERIKSAAN;
    private boolean dipanggil;
    private Pemeriksaan pemeriksaan;
    private String diserahkanOleh;
    private Pembayaran pembayaran;

    public Kunjungan(String nomorAntrean, Pasien pasien, Dokter dokter, Poli poli) {
        this.nomorAntrean = nomorAntrean;
        this.pasien = pasien;
        this.dokter = dokter;
        this.poli = poli;
    }

    public String getNomorAntrean() { return nomorAntrean; }
    public Pasien getPasien() { return pasien; }
    public Dokter getDokter() { return dokter; }
    /** Poli tempat pasien mendaftar (bisa berbeda dari poli asal dokter bila dilayani dokter pengganti). */
    public Poli getPoli() { return poli; }
    public Dokter getDokterPemeriksa() { return dokterPemeriksa; }

    /** Dokter yang benar-benar melayani: pemeriksa jika sudah dipanggil, jika belum dokter saat mendaftar. */
    public Dokter getDokterPelayan() { return dokterPemeriksa != null ? dokterPemeriksa : dokter; }

    public void panggilOleh(Dokter d) { this.dokterPemeriksa = d; this.dipanggil = true; }
    public void batalPanggil() { this.dokterPemeriksa = null; this.dipanggil = false; }
    public LocalDateTime getWaktuDaftar() { return waktuDaftar; }
    public void setWaktuDaftar(LocalDateTime waktuDaftar) { this.waktuDaftar = waktuDaftar; }
    public void setDokterPemeriksa(Dokter dokterPemeriksa) { this.dokterPemeriksa = dokterPemeriksa; }
    public void setDipanggil(boolean dipanggil) { this.dipanggil = dipanggil; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public boolean isDipanggil() { return dipanggil; }
    public Pemeriksaan getPemeriksaan() { return pemeriksaan; }
    public void setPemeriksaan(Pemeriksaan pemeriksaan) { this.pemeriksaan = pemeriksaan; }
    public String getDiserahkanOleh() { return diserahkanOleh; }
    public void setDiserahkanOleh(String diserahkanOleh) { this.diserahkanOleh = diserahkanOleh; }
    public Pembayaran getPembayaran() { return pembayaran; }
    public void setPembayaran(Pembayaran pembayaran) { this.pembayaran = pembayaran; }

    /** Biaya layanan yang harus dibayar pasien (polymorphism: BPJS vs Reguler). */
    public double getBiayaLayanan() { return pasien.hitungBiaya(getPoli().getTarif()); }

    /** Biaya obat yang harus dibayar pasien. */
    public double getBiayaObat() {
        return pemeriksaan == null ? 0 : pasien.hitungBiaya(pemeriksaan.getResep().getTotalHarga());
    }

    /** Total obat pada resep dengan harga asli (sebelum potongan BPJS). */
    public double getTotalObatAsli() {
        return pemeriksaan == null ? 0 : pemeriksaan.getResep().getTotalHarga();
    }

    /** Layanan + obat dengan harga asli, sebelum potongan. */
    public double getSubtotalAsli() { return getPoli().getTarif() + getTotalObatAsli(); }

    /** Potongan yang diterima pasien (BPJS); 0 untuk pasien reguler. */
    public double getPotongan() { return getSubtotalAsli() - getTotalTagihan(); }

    public double getTotalTagihan() { return getBiayaLayanan() + getBiayaObat(); }
}
