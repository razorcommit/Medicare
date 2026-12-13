package com.medicare.web.model;

/** Hasil pencarian "cek antrean saya". */
public class AntreanSaya {

    private final boolean ditemukan;
    private final String nomor;
    private final String poli;
    private final String poliLabel;
    private final String keterangan;

    public AntreanSaya(boolean ditemukan, String nomor, String poli,
                       String poliLabel, String keterangan) {
        this.ditemukan = ditemukan;
        this.nomor = nomor;
        this.poli = poli;
        this.poliLabel = poliLabel;
        this.keterangan = keterangan;
    }

    public static AntreanSaya tidakDitemukan() {
        return new AntreanSaya(false, null, null, null, null);
    }

    public boolean isDitemukan() { return ditemukan; }
    public String getNomor() { return nomor; }
    public String getPoli() { return poli; }
    public String getPoliLabel() { return poliLabel; }
    public String getKeterangan() { return keterangan; }
}
