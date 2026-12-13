package com.medicare.web.model;

import java.time.LocalDateTime;

/** Hasil pendaftaran yang langsung diberikan ke pasien. */
public class HasilPendaftaran {

    private final String kodeTiket;
    private final String noRekamMedis;
    private final String nomorAntrean;
    private final String nama;
    private final String poliLabel;
    private final String dokterNama;
    private final LocalDateTime waktuDaftar;
    private final String jenisPasien;

    public HasilPendaftaran(String kodeTiket, String noRekamMedis, String nomorAntrean,
                            String nama, String poliLabel, String dokterNama,
                            LocalDateTime waktuDaftar, String jenisPasien) {
        this.kodeTiket = kodeTiket;
        this.noRekamMedis = noRekamMedis;
        this.nomorAntrean = nomorAntrean;
        this.nama = nama;
        this.poliLabel = poliLabel;
        this.dokterNama = dokterNama;
        this.waktuDaftar = waktuDaftar;
        this.jenisPasien = jenisPasien;
    }

    public String getKodeTiket() { return kodeTiket; }
    public String getNoRekamMedis() { return noRekamMedis; }
    public String getNomorAntrean() { return nomorAntrean; }
    public String getNama() { return nama; }
    public String getPoliLabel() { return poliLabel; }
    public String getDokterNama() { return dokterNama; }
    public LocalDateTime getWaktuDaftar() { return waktuDaftar; }
    public String getJenisPasien() { return jenisPasien; }
}
