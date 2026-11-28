package com.medicare.model;

import java.time.LocalDateTime;

public class Pembayaran implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final String kodeTransaksi;
    private final MetodeBayar metode;
    private final double tagihan;
    private final double dibayar;
    private final LocalDateTime waktu;
    private String status = "SUKSES"; // SUKSES atau BATAL

    public Pembayaran(String kodeTransaksi, MetodeBayar metode, double tagihan, double dibayar) {
        this(kodeTransaksi, metode, tagihan, dibayar, LocalDateTime.now(), "SUKSES");
    }

    public Pembayaran(String kodeTransaksi, MetodeBayar metode, double tagihan, double dibayar, LocalDateTime waktu) {
        this(kodeTransaksi, metode, tagihan, dibayar, waktu, "SUKSES");
    }

    public Pembayaran(String kodeTransaksi, MetodeBayar metode, double tagihan, double dibayar, LocalDateTime waktu, String status) {
        this.kodeTransaksi = kodeTransaksi;
        this.metode = metode;
        this.tagihan = tagihan;
        this.dibayar = dibayar;
        this.waktu = waktu != null ? waktu : LocalDateTime.now();
        this.status = status != null ? status : "SUKSES";
    }

    public String getKodeTransaksi() { return kodeTransaksi; }
    public MetodeBayar getMetode() { return metode; }
    public double getTagihan() { return tagihan; }
    public double getDibayar() { return dibayar; }
    public double getKembalian() { return Math.max(0, dibayar - tagihan); }
    public LocalDateTime getWaktu() { return waktu; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isBatal() { return "BATAL".equalsIgnoreCase(status); }
}
