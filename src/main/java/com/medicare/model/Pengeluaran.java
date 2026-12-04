package com.medicare.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

/** Satu catatan pengeluaran klinik (gaji, pembelian obat, operasional, dan lain-lain). */
public class Pengeluaran implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final LocalDate tanggal;
    private final KategoriPengeluaran kategori;
    private final String keterangan;
    private final double jumlah;

    public Pengeluaran(LocalDate tanggal, KategoriPengeluaran kategori, String keterangan, double jumlah) {
        this(UUID.randomUUID().toString(), tanggal, kategori, keterangan, jumlah);
    }

    public Pengeluaran(String id, LocalDate tanggal, KategoriPengeluaran kategori, String keterangan, double jumlah) {
        this.id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
        this.tanggal = tanggal;
        this.kategori = kategori;
        this.keterangan = keterangan == null ? "" : keterangan;
        this.jumlah = jumlah;
    }

    public String getId() { return id; }
    public LocalDate getTanggal() { return tanggal; }
    public KategoriPengeluaran getKategori() { return kategori; }
    public String getKeterangan() { return keterangan; }
    public double getJumlah() { return jumlah; }
}
