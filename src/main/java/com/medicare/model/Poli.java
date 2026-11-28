package com.medicare.model;

/** Pilihan poli sesuai flowchart, lengkap dengan tarif layanan per poli. */
public enum Poli {
    ANAK("Poli Anak", 60000),
    IBU_HAMIL("Poli Ibu Hamil", 75000),
    THT("Poli THT", 70000),
    GIGI("Poli Gigi", 80000),
    UMUM("Poli Umum", 50000);

    private final String label;
    private final double tarif;

    Poli(String label, double tarif) { this.label = label; this.tarif = tarif; }

    public String getLabel() { return label; }
    public double getTarif() { return tarif; }

    @Override public String toString() { return label; }
}
