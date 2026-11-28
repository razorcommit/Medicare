package com.medicare.model;

public class PasienReguler extends Pasien {
    private static final long serialVersionUID = 1L;

    public PasienReguler(String noRekamMedis, String nama, String nik, String noHp,
                         String alamat, String keluhan) {
        super(noRekamMedis, nama, nik, noHp, alamat, keluhan);
    }

    @Override
    public double hitungBiaya(double total) {
        return total; // bayar penuh
    }

    @Override
    public String getJenisPasien() { return "Reguler"; }
}
