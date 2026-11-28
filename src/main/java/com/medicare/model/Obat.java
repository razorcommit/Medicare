package com.medicare.model;

public class Obat implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    /** Stok pada angka ini atau di bawahnya dianggap menipis dan memicu peringatan ke apoteker. */
    public static final int BATAS_MENIPIS = 20;

    private final String kode;
    private final String nama;
    private final String satuan;
    private final double harga;
    private int stok;

    public Obat(String kode, String nama, String satuan, double harga, int stok) {
        this.kode = kode;
        this.nama = nama;
        this.satuan = satuan;
        this.harga = harga;
        this.stok = stok;
    }

    public String getKode() { return kode; }
    public String getNama() { return nama; }
    public String getSatuan() { return satuan; }
    public double getHarga() { return harga; }
    public int getStok() { return stok; }

    public boolean isHabis() { return stok <= 0; }
    public boolean isMenipis() { return stok <= BATAS_MENIPIS; }

    /** Status stok untuk tampilan: Habis / Menipis / Aman. */
    public String getStatusStok() { return isHabis() ? "Habis" : isMenipis() ? "Menipis" : "Aman"; }

    public boolean cukup(int jumlah) { return stok >= jumlah; }

    public void tambahStok(int jumlah) {
        if (jumlah <= 0) throw new IllegalArgumentException("Jumlah harus lebih dari 0.");
        stok += jumlah;
    }

    public void kurangiStok(int jumlah) {
        if (!cukup(jumlah)) throw new IllegalStateException("Stok " + nama + " tidak cukup.");
        stok -= jumlah;
    }

    @Override
    public String toString() { return nama + " (stok " + stok + " " + satuan + ")"; }
}
