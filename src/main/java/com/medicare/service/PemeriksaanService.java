package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.PemeriksaanDAO;
import com.medicare.model.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Logika bisnis pemeriksaan oleh dokter: antrean, memanggil pasien, dan menyimpan hasil pemeriksaan. */
public class PemeriksaanService {
    private static final Pattern POLA_TENSI = Pattern.compile("\\d{2,3}/\\d{2,3}");

    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final DokterService dokterService;
    private final PemeriksaanDAO pemeriksaanDAO = new PemeriksaanDAO();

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
        if (konteks.menggunakanDatabase()) {
            try {
                pemeriksaanDAO.simpanPanggilan(k);
            } catch (DataAksesException e) {
                k.batalPanggil();
                throw new IllegalStateException("Panggilan pasien gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        konteks.simpanBerkas();
    }

    public void simpanPemeriksaan(Kunjungan k, Pemeriksaan p, Dokter dokter) {
        validasiPemeriksaan(p);
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN)
            throw new IllegalStateException("Pasien tidak sedang menunggu pemeriksaan.");
        if (!k.isDipanggil() || k.getDokterPemeriksa() != dokter)
            throw new IllegalStateException("Panggil pasien terlebih dahulu.");

        Kunjungan.Status statusLama = k.getStatus();
        Pemeriksaan pemeriksaanLama = k.getPemeriksaan();
        k.setPemeriksaan(p);
        k.setStatus(Kunjungan.Status.MENUNGGU_APOTEK);
        if (konteks.menggunakanDatabase()) {
            try {
                pemeriksaanDAO.simpanPemeriksaan(k);
            } catch (DataAksesException e) {
                k.setPemeriksaan(pemeriksaanLama);
                k.setStatus(statusLama);
                throw new IllegalStateException("Hasil pemeriksaan gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        konteks.simpanBerkas();
    }

    /**
     * Memvalidasi input mentah form dokter, merakit {@link Pemeriksaan}, lalu menyimpannya.
     * Semua aturan (angka, format tekanan darah, penggabungan riwayat/catatan) ada di sini,
     * bukan di tampilan.
     */
    public void simpanPemeriksaan(Kunjungan k, String tinggi, String berat, String tensi,
                                  String alergi, String riwayat, String catatan, String diagnosis,
                                  Resep resep, Dokter dokter) {
        double tb = bacaAngka(tinggi, "Tinggi badan");
        double bb = bacaAngka(berat, "Berat badan");
        if (tb <= 0 || bb <= 0) throw new IllegalArgumentException("Tinggi dan berat badan harus lebih dari 0.");

        String td = tensi == null ? "" : tensi.trim();
        if (!POLA_TENSI.matcher(td).matches()) throw new IllegalArgumentException("Tekanan darah format 120/80.");

        String riw = riwayat == null ? "" : riwayat.trim();
        String cat = catatan == null ? "" : catatan.trim();
        // Riwayat penyakit dan catatan disimpan di satu kolom riwayat pada Pemeriksaan.
        if (!riw.isEmpty() && !cat.isEmpty()) cat = riw + " | Catatan: " + cat;
        else if (!riw.isEmpty()) cat = riw;

        String alr = alergi == null || alergi.trim().isEmpty() ? "-" : alergi.trim();
        Pemeriksaan p = new Pemeriksaan(tb, bb, td, alr, cat.isEmpty() ? "-" : cat, diagnosis, resep);
        simpanPemeriksaan(k, p, dokter);
    }

    private static void validasiPemeriksaan(Pemeriksaan p) {
        if (p.getDiagnosis() == null || p.getDiagnosis().trim().isEmpty())
            throw new IllegalArgumentException("Diagnosis wajib diisi.");
        if (!Double.isFinite(p.getTinggiBadan()) || !Double.isFinite(p.getBeratBadan())
                || p.getTinggiBadan() <= 0 || p.getBeratBadan() <= 0)
            throw new IllegalArgumentException("Tinggi dan berat badan harus lebih dari 0.");
        if (p.getTekananDarah() == null || !POLA_TENSI.matcher(p.getTekananDarah().trim()).matches())
            throw new IllegalArgumentException("Tekanan darah format 120/80.");
        Resep resep = p.getResep();
        if (resep != null) {
            for (ItemResep item : resep.getItems()) {
                if (item == null || item.getObat() == null)
                    throw new IllegalArgumentException("Item resep tidak lengkap.");
                if (item.getJumlah() <= 0)
                    throw new IllegalArgumentException("Jumlah obat harus lebih dari 0.");
            }
        }
    }

    private static double bacaAngka(String teks, String label) {
        String s = teks == null ? "" : teks.trim().replace(',', '.');
        if (s.isEmpty()) throw new IllegalArgumentException(label + " wajib diisi.");
        try {
            double nilai = Double.parseDouble(s);
            if (!Double.isFinite(nilai))
                throw new IllegalArgumentException(label + " harus berupa angka.");
            return nilai;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " harus berupa angka.");
        }
    }
}
