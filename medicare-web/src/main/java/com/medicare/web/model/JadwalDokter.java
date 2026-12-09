package com.medicare.web.model;

/** Satu baris tabel jadwal dokter untuk halaman /jadwal. */
public class JadwalDokter {

    private final String nama;
    private final String nik;
    private final String poli;
    private final String poliLabel;
    private final String hari;
    private final String jam;
    private final String status;

    public JadwalDokter(String nama, String nik, String poli, String poliLabel,
                        String hari, String jam, String status) {
        this.nama = nama;
        this.nik = nik;
        this.poli = poli;
        this.poliLabel = poliLabel;
        this.hari = hari;
        this.jam = jam;
        this.status = status;
    }

    public String getNama() { return nama; }
    public String getNik() { return nik; }
    public String getPoli() { return poli; }
    public String getPoliLabel() { return poliLabel; }
    public String getHari() { return hari; }
    public String getJam() { return jam; }
    public String getStatus() { return status; }

    public boolean isPraktek() { return "Praktek".equals(status); }
}
