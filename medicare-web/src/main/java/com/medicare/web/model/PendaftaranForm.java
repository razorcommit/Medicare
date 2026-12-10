package com.medicare.web.model;

/** Isi formulir pendaftaran mandiri. Nama field sengaja sama dengan nama input di HTML. */
public class PendaftaranForm {

    private String nama = "";
    private String nik = "";
    private String noHp = "";
    private String alamat = "";
    private String keluhan = "";
    private String poli = Poli.UMUM.name();
    private String dokterNik = "";
    private String jenisPasien = "Reguler";
    private String noBpjs = "";

    public boolean isBpjs() {
        return "BPJS".equalsIgnoreCase(jenisPasien);
    }

    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = nama; }

    public String getNik() { return nik; }
    public void setNik(String nik) { this.nik = nik; }

    public String getNoHp() { return noHp; }
    public void setNoHp(String noHp) { this.noHp = noHp; }

    public String getAlamat() { return alamat; }
    public void setAlamat(String alamat) { this.alamat = alamat; }

    public String getKeluhan() { return keluhan; }
    public void setKeluhan(String keluhan) { this.keluhan = keluhan; }

    public String getPoli() { return poli; }
    public void setPoli(String poli) { this.poli = poli; }

    public String getDokterNik() { return dokterNik; }
    public void setDokterNik(String dokterNik) { this.dokterNik = dokterNik; }

    public String getJenisPasien() { return jenisPasien; }
    public void setJenisPasien(String jenisPasien) { this.jenisPasien = jenisPasien; }

    public String getNoBpjs() { return noBpjs; }
    public void setNoBpjs(String noBpjs) { this.noBpjs = noBpjs; }
}
