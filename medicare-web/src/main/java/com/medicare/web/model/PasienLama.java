package com.medicare.web.model;

/** Data pasien yang sudah pernah berobat, untuk mengisi otomatis form pendaftaran. */
public class PasienLama {

    private final String noRekamMedis;
    private final String nama;
    private final String nik;
    private final String noHp;
    private final String alamat;
    private final String jenisPasien;
    private final String noBpjs;

    public PasienLama(String noRekamMedis, String nama, String nik, String noHp,
                      String alamat, String jenisPasien, String noBpjs) {
        this.noRekamMedis = noRekamMedis;
        this.nama = nama;
        this.nik = nik;
        this.noHp = noHp;
        this.alamat = alamat;
        this.jenisPasien = jenisPasien;
        this.noBpjs = noBpjs;
    }

    public String getNoRekamMedis() { return noRekamMedis; }
    public String getNama() { return nama; }
    public String getNik() { return nik; }
    public String getNoHp() { return noHp; }
    public String getAlamat() { return alamat; }
    public String getJenisPasien() { return jenisPasien; }
    public String getNoBpjs() { return noBpjs; }
}
