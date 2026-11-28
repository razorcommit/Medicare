package com.medicare.model;

public class Dokter extends Orang {
    private static final long serialVersionUID = 1L;
    private final Poli poli;
    private final String jadwal;

    public Dokter(String nama, String nik, String noHp, Poli poli, String jadwal) {
        super(nama, nik, noHp);
        this.poli = poli;
        this.jadwal = jadwal;
    }

    public Poli getPoli() { return poli; }
    public String getJadwal() { return jadwal; }

    @Override
    public String toString() { return getNama() + " - " + jadwal; }
}
