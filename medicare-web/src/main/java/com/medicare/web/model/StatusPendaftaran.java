package com.medicare.web.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Satu baris pendaftaran web untuk halaman sukses, cek status, dan admin. */
public class StatusPendaftaran {

    private static final DateTimeFormatter FORMAT_WAKTU =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", new Locale("id", "ID"));

    private final String kodeTiket;
    private final String nama;
    private final String nik;
    private final String poli;
    private final String poliLabel;
    private final String dokterNama;
    private final String noRekamMedis;
    private final String nomorAntrean;
    private final LocalDateTime waktuDaftar;
    private final String jenisPasien;
    private final String status;
    private final String statusLabel;

    public StatusPendaftaran(String kodeTiket, String nama, String nik, String poli,
                             String poliLabel, String dokterNama, String noRekamMedis,
                             String nomorAntrean, LocalDateTime waktuDaftar, String jenisPasien,
                             String status, String statusLabel) {
        this.kodeTiket = kodeTiket;
        this.nama = nama;
        this.nik = nik;
        this.poli = poli;
        this.poliLabel = poliLabel;
        this.dokterNama = dokterNama;
        this.noRekamMedis = noRekamMedis;
        this.nomorAntrean = nomorAntrean;
        this.waktuDaftar = waktuDaftar;
        this.jenisPasien = jenisPasien;
        this.status = status;
        this.statusLabel = statusLabel;
    }

    public String getKodeTiket() { return kodeTiket; }
    public String getNama() { return nama; }
    public String getNik() { return nik; }
    public String getPoli() { return poli; }
    public String getPoliLabel() { return poliLabel; }
    public String getDokterNama() { return dokterNama; }
    public String getNoRekamMedis() { return noRekamMedis; }
    public String getNomorAntrean() { return nomorAntrean; }
    public LocalDateTime getWaktuDaftar() { return waktuDaftar; }
    public String getJenisPasien() { return jenisPasien; }
    public String getStatus() { return status; }
    public String getStatusLabel() { return statusLabel; }

    public String getWaktuLabel() {
        return waktuDaftar == null ? "-" : FORMAT_WAKTU.format(waktuDaftar);
    }

    public boolean isSelesai() {
        return "SELESAI".equals(status);
    }
}
