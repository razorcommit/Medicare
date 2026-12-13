package com.medicare.web.model;

/**
 * Daftar poli, harus sama persis dengan enum Poli di aplikasi desktop
 * (nama enum disimpan sebagai teks di kolom kunjungan.poli).
 */
public enum Poli {
    ANAK("Poli Anak", 60000),
    IBU_HAMIL("Poli Ibu Hamil", 75000),
    THT("Poli THT", 70000),
    GIGI("Poli Gigi", 80000),
    UMUM("Poli Umum", 50000);

    private final String label;
    private final double tarif;

    Poli(String label, double tarif) {
        this.label = label;
        this.tarif = tarif;
    }

    public String getLabel() {
        return label;
    }

    public double getTarif() {
        return tarif;
    }

    /** Huruf awal untuk nomor antrean, sama dengan desktop: A-001, I-001, T-001, G-001, U-001. */
    public String getKodeAntrean() {
        return name().substring(0, 1);
    }
}
