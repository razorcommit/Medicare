package com.medicare.model;

/**
 * Data laporan laba rugi klinik (Profit & Loss) yang dihitung dari agregasi database.
 */
public class LabaRugiData {
    private final int totalTransaksi;
    private final double totalOmzet;
    private final double pendapatanLayanan;
    private final double pendapatanObat;
    private final double hppObat; // Harga Pokok Penjualan / Modal Obat (misal 70% harga jual)
    private final double labaKotor;
    private final double labaBersih;

    public LabaRugiData(int totalTransaksi, double totalOmzet, double pendapatanLayanan,
                        double pendapatanObat, double hppObat, double labaKotor, double labaBersih) {
        this.totalTransaksi = totalTransaksi;
        this.totalOmzet = totalOmzet;
        this.pendapatanLayanan = pendapatanLayanan;
        this.pendapatanObat = pendapatanObat;
        this.hppObat = hppObat;
        this.labaKotor = labaKotor;
        this.labaBersih = labaBersih;
    }

    public int getTotalTransaksi() { return totalTransaksi; }
    public double getTotalOmzet() { return totalOmzet; }
    public double getPendapatanLayanan() { return pendapatanLayanan; }
    public double getPendapatanObat() { return pendapatanObat; }
    public double getHppObat() { return hppObat; }
    public double getLabaKotor() { return labaKotor; }
    public double getLabaBersih() { return labaBersih; }
}
