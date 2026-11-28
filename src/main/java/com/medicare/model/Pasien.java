package com.medicare.model;

/** Abstract class pasien. Subclass menentukan cara hitung biaya (polymorphism). */
public abstract class Pasien extends Orang {
    private static final long serialVersionUID = 1L;
    private final String noRekamMedis;
    private String alamat;
    private String keluhan;

    public Pasien(String noRekamMedis, String nama, String nik, String noHp,
                  String alamat, String keluhan) {
        super(nama, nik, noHp);
        this.noRekamMedis = noRekamMedis;
        this.alamat = alamat;
        this.keluhan = keluhan;
    }

    public String getNoRekamMedis() { return noRekamMedis; }
    public String getAlamat() { return alamat; }
    public void setAlamat(String alamat) { this.alamat = alamat; }
    public String getKeluhan() { return keluhan; }
    public void setKeluhan(String keluhan) { this.keluhan = keluhan; }

    /** Hitung biaya yang harus dibayar pasien dari total biaya (layanan atau obat). */
    public abstract double hitungBiaya(double total);

    /** Bagian dari total yang tidak dibayar pasien (potongan/ditanggung pihak lain). */
    public double potongan(double total) { return total - hitungBiaya(total); }

    public abstract String getJenisPasien();
}
