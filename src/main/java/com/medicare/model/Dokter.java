package com.medicare.model;

public class Dokter extends Orang {
    private static final long serialVersionUID = 1L;
    private Poli poli;
    private String jadwal;

    public Dokter(String nama, String nik, String noHp, Poli poli, String jadwal) {
        super(nama, nik, noHp);
        this.poli = poli;
        this.jadwal = jadwal;
    }

    public Poli getPoli() { return poli; }
    public void setPoli(Poli poli) { this.poli = poli; }
    public String getJadwal() { return jadwal; }
    public void setJadwal(String jadwal) { this.jadwal = jadwal; }

    @Override
    public String toString() { return getNama() + " - " + jadwal; }
}
