package com.medicare.model;

import java.io.Serializable;
import java.time.LocalDate;

/** Dokter A berhalangan pada suatu tanggal, praktiknya digantikan dokter B. */
public class PenggantianDokter implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Dokter dokterAsal;
    private final Dokter dokterPengganti;
    private final LocalDate tanggal;
    private final String alasan;

    public PenggantianDokter(Dokter dokterAsal, Dokter dokterPengganti, LocalDate tanggal, String alasan) {
        this.dokterAsal = dokterAsal;
        this.dokterPengganti = dokterPengganti;
        this.tanggal = tanggal;
        this.alasan = alasan == null ? "" : alasan;
    }

    public Dokter getDokterAsal() { return dokterAsal; }
    public Dokter getDokterPengganti() { return dokterPengganti; }
    public LocalDate getTanggal() { return tanggal; }
    public String getAlasan() { return alasan; }
}
