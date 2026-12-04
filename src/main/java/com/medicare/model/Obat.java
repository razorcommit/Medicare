package com.medicare.model;

public class Obat implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    /** Batas minimal bawaan bila obat belum punya nilai khusus. */
    public static final int BATAS_MENIPIS = 20;

    private final String kode;
    private String nama;
    private String satuan;
    private double harga;
    private int stok;
    private int batasMinimal;

    public Obat(String kode, String nama, String satuan, double harga, int stok) {
        this(kode, nama, satuan, harga, stok, BATAS_MENIPIS);
    }

    public Obat(String kode, String nama, String satuan, double harga, int stok, int batasMinimal) {
        this.kode = kode;
        this.nama = nama;
        this.satuan = satuan;
        this.harga = harga;
        this.stok = stok;
        this.batasMinimal = batasMinimal > 0 ? batasMinimal : BATAS_MENIPIS;
    }

    public String getKode() { return kode; }
    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = nama; }
    public String getSatuan() { return satuan; }
    public void setSatuan(String satuan) { this.satuan = satuan; }
    public double getHarga() { return harga; }
    public void setHarga(double harga) { this.harga = harga; }
    public int getStok() { return stok; }
    /** Data lama (sebelum ada batas minimal) dibaca sebagai 0; anggap memakai batas bawaan. */
    public int getBatasMinimal() { return batasMinimal > 0 ? batasMinimal : BATAS_MENIPIS; }
    public void setBatasMinimal(int batasMinimal) {
        this.batasMinimal = batasMinimal > 0 ? batasMinimal : BATAS_MENIPIS;
    }

    public boolean isHabis() { return stok <= 0; }
    public boolean isMenipis() { return stok <= getBatasMinimal(); }

    /** Status stok untuk tampilan: Habis / Menipis / Cukup. */
    public String getStatusStok() { return isHabis() ? "Habis" : isMenipis() ? "Menipis" : "Cukup"; }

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
