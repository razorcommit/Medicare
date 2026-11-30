package com.medicare.service;

import com.medicare.model.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Logika bisnis pemeriksaan oleh dokter: antrean, memanggil pasien, dan menyimpan hasil pemeriksaan. */
public class PemeriksaanService {
    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final DokterService dokterService;

    PemeriksaanService(KonteksKlinik konteks, DokterService dokterService) {
        this.konteks = konteks;
        this.data = konteks.data;
        this.dokterService = dokterService;
    }

    /** Antrean pemeriksaan yang boleh dilihat dokter: hanya poli yang menjadi tugasnya hari ini. */
    public List<Kunjungan> getAntreanDokter(Dokter dokter) {
        Set<Poli> polis = dokterService.getPoliBertugas(dokter, LocalDate.now());
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN && polis.contains(k.getPoli())) r.add(k);
        }
        return r;
    }

    public void panggilPasien(Kunjungan k, Dokter dokter) {
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN)
            throw new IllegalStateException("Pasien tidak sedang menunggu pemeriksaan.");
        if (!dokterService.getPoliBertugas(dokter, LocalDate.now()).contains(k.getPoli()))
            throw new IllegalStateException("Anda tidak bertugas di " + k.getPoli() + " hari ini.");
        Dokter lain = k.getDokterPemeriksa();
        if (lain != null && lain != dokter)
            throw new IllegalStateException("Pasien ini sudah dipanggil oleh " + lain.getNama() + ".");
        k.panggilOleh(dokter);
        konteks.simpan();
    }

    public void simpanPemeriksaan(Kunjungan k, Pemeriksaan p, Dokter dokter) {
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN)
            throw new IllegalStateException("Pasien tidak sedang menunggu pemeriksaan.");
        if (!k.isDipanggil() || k.getDokterPemeriksa() != dokter)
            throw new IllegalStateException("Panggil pasien terlebih dahulu.");
        k.setPemeriksaan(p);
        k.setStatus(Kunjungan.Status.MENUNGGU_APOTEK);
        konteks.simpan();
    }
}
