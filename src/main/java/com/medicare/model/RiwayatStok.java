package com.medicare.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Satu catatan perubahan stok obat (stok awal, penambahan, obat keluar, atau retur). */
public class RiwayatStok implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Jenis {
        STOK_AWAL("Stok awal"), TAMBAH("Tambah stok"), KELUAR("Obat keluar"), RETUR("Retur / batal");
        private final String label;
        Jenis(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final String obatKode;
    private final Jenis jenis;
    private final int jumlah;
    private final int stokSesudah;
    private final String keterangan;
    private final LocalDateTime waktu;

    public RiwayatStok(String obatKode, Jenis jenis, int jumlah, int stokSesudah, String keterangan, LocalDateTime waktu) {
        this.obatKode = obatKode;
        this.jenis = jenis;
        this.jumlah = jumlah;
        this.stokSesudah = stokSesudah;
        this.keterangan = keterangan;
        this.waktu = waktu;
    }

    public String getObatKode() { return obatKode; }
    public Jenis getJenis() { return jenis; }
    public int getJumlah() { return jumlah; }
    public int getStokSesudah() { return stokSesudah; }
    public String getKeterangan() { return keterangan; }
    public LocalDateTime getWaktu() { return waktu; }
}
