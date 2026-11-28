package com.medicare.model;

/**
 * Menyimpan hasil agregasi SQL (COUNT & SUM) untuk Summary Bar riwayat transaksi.
 */
public class StatistikTransaksi {
    private final int totalTransaksi;
    private final double totalOmzet;

    public StatistikTransaksi(int totalTransaksi, double totalOmzet) {
        this.totalTransaksi = totalTransaksi;
        this.totalOmzet = totalOmzet;
    }

    public int getTotalTransaksi() { return totalTransaksi; }
    public double getTotalOmzet() { return totalOmzet; }
}
