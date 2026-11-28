package com.medicare.model;

public class PasienBPJS extends Pasien {
    private static final long serialVersionUID = 1L;
    /** Persen biaya (layanan dan obat) yang ditanggung BPJS. Ubah angka ini bila aturan potongan berbeda. */
    public static final double PERSEN_DITANGGUNG = 100;

    private String noBPJS;

    public PasienBPJS(String noRekamMedis, String nama, String nik, String noHp,
                      String alamat, String keluhan, String noBPJS) {
        super(noRekamMedis, nama, nik, noHp, alamat, keluhan);
        this.noBPJS = noBPJS;
    }

    public String getNoBPJS() { return noBPJS; }
    public void setNoBPJS(String noBPJS) { this.noBPJS = noBPJS; }

    @Override
    public double hitungBiaya(double total) {
        return total * (1 - PERSEN_DITANGGUNG / 100); // harga asli dipotong porsi BPJS
    }

    @Override
    public String getJenisPasien() { return "BPJS"; }
}
