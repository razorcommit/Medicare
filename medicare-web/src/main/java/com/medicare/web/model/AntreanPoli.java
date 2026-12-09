package com.medicare.web.model;

/** Ringkasan antrean satu poli untuk beranda dan halaman Live Antrean. */
public class AntreanPoli {

    private final String poli;
    private final String poliLabel;
    private final String nomor;
    private final String keterangan;
    private final int menunggu;
    private final boolean dilayani;

    public AntreanPoli(String poli, String poliLabel, String nomor, String keterangan,
                       int menunggu, boolean dilayani) {
        this.poli = poli;
        this.poliLabel = poliLabel;
        this.nomor = nomor;
        this.keterangan = keterangan;
        this.menunggu = menunggu;
        this.dilayani = dilayani;
    }

    public String getPoli() { return poli; }
    public String getPoliLabel() { return poliLabel; }
    public String getNomor() { return nomor; }
    public String getKeterangan() { return keterangan; }
    public int getMenunggu() { return menunggu; }
    public boolean isDilayani() { return dilayani; }
}
