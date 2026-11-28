package com.medicare.model;

/** Hasil pemeriksaan dokter: pemeriksaan fisik, diagnosis, dan resep. */
public class Pemeriksaan implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final double tinggiBadan; // cm
    private final double beratBadan;  // kg
    private final String tekananDarah;
    private final String alergi;
    private final String riwayatPenyakit;
    private final String diagnosis;
    private final Resep resep;

    public Pemeriksaan(double tinggiBadan, double beratBadan, String tekananDarah, String alergi,
                       String riwayatPenyakit, String diagnosis, Resep resep) {
        this.tinggiBadan = tinggiBadan;
        this.beratBadan = beratBadan;
        this.tekananDarah = tekananDarah;
        this.alergi = alergi;
        this.riwayatPenyakit = riwayatPenyakit;
        this.diagnosis = diagnosis;
        this.resep = resep;
    }

    public double getTinggiBadan() { return tinggiBadan; }
    public double getBeratBadan() { return beratBadan; }
    public String getTekananDarah() { return tekananDarah; }
    public String getAlergi() { return alergi; }
    public String getRiwayatPenyakit() { return riwayatPenyakit; }
    public String getDiagnosis() { return diagnosis; }
    public Resep getResep() { return resep; }
}
