package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.DokterDAO;
import com.medicare.db.KunjunganDAO;
import com.medicare.db.PasienDAO;
import com.medicare.db.TransaksiDAO;
import com.medicare.model.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Logika bisnis pendaftaran pasien: validasi, pembuatan nomor RM / antrean, lalu simpan lewat DAO.
 * Aturan: tidak ada javax.swing dan tidak ada java.sql di sini; SQL seluruhnya ada di DAO.
 */
public class PendaftaranService {

    /** Hasil pendaftaran lewat DAO: kunjungan baru beserta nomor urut yang dipakai. */
    private static final class Hasil {
        final Kunjungan kunjungan;
        final int nomorRM;
        final int nomorAntrean;

        Hasil(Kunjungan kunjungan, int nomorRM, int nomorAntrean) {
            this.kunjungan = kunjungan;
            this.nomorRM = nomorRM;
            this.nomorAntrean = nomorAntrean;
        }
    }

    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final PasienDAO pasienDAO = new PasienDAO();
    private final KunjunganDAO kunjunganDAO = new KunjunganDAO();
    private final DokterDAO dokterDAO = new DokterDAO();
    private final TransaksiDAO transaksiDAO = new TransaksiDAO();
    private final BiPredicate<Poli, Dokter> bertugasHariIni;

    /** @param bertugasHariIni aturan "apakah dokter ini bertugas di poli ini hari ini" (memperhitungkan dokter pengganti). */
    PendaftaranService(KonteksKlinik konteks, BiPredicate<Poli, Dokter> bertugasHariIni) {
        this.konteks = konteks;
        this.data = konteks.data;
        this.bertugasHariIni = bertugasHariIni;
    }

    // ---------- Ambil data ----------
    /** Penanda perubahan data kunjungan di database; null bila database tidak aktif atau gagal dibaca. */
    public String penandaPerubahan() {
        if (!konteks.menggunakanDatabase()) return null;
        try {
            return kunjunganDAO.penandaPerubahan();
        } catch (DataAksesException e) {
            return null;
        }
    }

    public List<Kunjungan> getDaftarKunjungan() { return Collections.unmodifiableList(data.daftarKunjungan); }

    public List<Kunjungan> getKunjunganByStatus(Kunjungan.Status status) {
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) if (k.getStatus() == status) r.add(k);
        return r;
    }

    /** Pencarian kunjungan/pasien untuk Live Search: SQL LIKE via DAO bila database aktif, selain itu di memori. */
    public List<Kunjungan> cari(String kata) {
        if (kata == null || kata.trim().isEmpty()) return getDaftarKunjungan();
        if (konteks.menggunakanDatabase()) {
            try {
                return transaksiDAO.cariKunjunganDenganLike(kata.trim());
            } catch (DataAksesException e) {
                System.err.println("Gagal query LIKE di DAO, fallback ke memori: " + e.getMessage());
            }
        }
        String q = kata.toLowerCase();
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) {
            Pasien p = k.getPasien();
            if (p.getNama().toLowerCase().contains(q)
                    || p.getNoRekamMedis().toLowerCase().contains(q)
                    || k.getNomorAntrean().toLowerCase().contains(q)) r.add(k);
        }
        return r;
    }

    // ---------- Pendaftaran ----------
    /**
     * Mendaftarkan pasien baru. Bila database aktif, data langsung disimpan lewat DAO; bila tidak,
     * pendaftaran dilakukan di memori dan file lokal. Data di memori selalu disamakan agar tampilan ikut berubah.
     * @throws IllegalArgumentException bila melanggar aturan pendaftaran
     * @throws IllegalStateException bila penyimpanan ke database gagal (pesan sudah ramah pengguna)
     */
    public Kunjungan daftarPasien(String nama, String nik, String noHp, String alamat, String keluhan,
                                  boolean bpjs, String noBPJS, Poli poli, Dokter dokter) {
        Kunjungan k;
        if (konteks.menggunakanDatabase()) {
            Hasil h = daftarKeDatabase(nama, nik, noHp, alamat, keluhan, bpjs, noBPJS, poli, dokter);
            k = h.kunjungan;
            data.counterRM = Math.max(data.counterRM, h.nomorRM);
            data.counterAntrean.merge(poli, h.nomorAntrean, Math::max);
        } else {
            validasi(nama, nik, noHp, alamat, keluhan, bpjs, noBPJS, poli, dokter);
            data.counterRM++;
            String noRM = String.format("RM-%04d", data.counterRM);
            LocalDate hari = LocalDate.now();
            int no = nomorBerikutnyaDiMemori(poli, hari);
            data.counterAntrean.put(poli, no);
            k = new Kunjungan(kodeAntrean(poli, hari, no), buatPasien(noRM, nama, nik, noHp, alamat, keluhan, bpjs, noBPJS), dokter, poli);
        }
        data.daftarPasien.add(k.getPasien());
        data.daftarKunjungan.add(k);
        konteks.simpanBerkas();
        return k;
    }

    /** Memeriksa seluruh aturan pendaftaran tanpa menyentuh database. */
    void validasi(String nama, String nik, String noHp, String alamat, String keluhan,
                  boolean bpjs, String noBpjs, Poli poli, Dokter dokter) {
        if (kosong(nama) || kosong(nik) || kosong(keluhan) || kosong(alamat))
            throw new IllegalArgumentException("Nama, alamat, NIK, dan keluhan wajib diisi.");
        if (!nik.trim().matches("\\d{16}"))
            throw new IllegalArgumentException("NIK harus 16 digit angka.");
        if (!kosong(noHp) && !noHp.trim().matches("\\d{8,15}"))
            throw new IllegalArgumentException("No. HP harus 8-15 digit angka.");
        if (bpjs && (noBpjs == null || !noBpjs.trim().matches("\\d{13}")))
            throw new IllegalArgumentException("Nomor BPJS harus 13 digit angka.");
        if (poli == null) throw new IllegalArgumentException("Poli belum dipilih.");
        if (dokter == null) throw new IllegalArgumentException("Dokter belum dipilih.");
        if (!bertugasHariIni.test(poli, dokter))
            throw new IllegalArgumentException(dokter.getNama() + " tidak bertugas di " + poli + " hari ini.");
    }

    private Hasil daftarKeDatabase(String nama, String nik, String noHp, String alamat, String keluhan,
                                   boolean bpjs, String noBpjs, Poli poli, Dokter dokter) {
        validasi(nama, nik, noHp, alamat, keluhan, bpjs, noBpjs, poli, dokter);
        try {
            if (!dokterDAO.ada(dokter.getNik()))
                throw new IllegalArgumentException(dokter.getNama() + " tidak ditemukan di database.");

            int nomorRM = pasienDAO.ambilNomorRMBerikutnya();
            Pasien pasien = buatPasien(String.format("RM-%04d", nomorRM), nama, nik, noHp, alamat, keluhan, bpjs, noBpjs);

            LocalDate hari = LocalDate.now();
            int nomorAntrean = kunjunganDAO.ambilNomorAntreanBerikutnya(poli, hari);
            Kunjungan kunjungan = new Kunjungan(kodeAntrean(poli, hari, nomorAntrean), pasien, dokter, poli);

            kunjunganDAO.simpanPendaftaran(kunjungan);
            return new Hasil(kunjungan, nomorRM, nomorAntrean);
        } catch (DataAksesException e) {
            throw new IllegalStateException("Pendaftaran gagal disimpan ke database. Silakan coba lagi.", e);
        }
    }

    private static Pasien buatPasien(String noRM, String nama, String nik, String noHp, String alamat,
                                     String keluhan, boolean bpjs, String noBpjs) {
        nama = nama.trim();
        nik = nik.trim();
        noHp = noHp == null ? "" : noHp.trim();
        alamat = alamat.trim();
        keluhan = keluhan.trim();
        return bpjs
                ? new PasienBPJS(noRM, nama, nik, noHp, alamat, keluhan, noBpjs.trim())
                : new PasienReguler(noRM, nama, nik, noHp, alamat, keluhan);
    }

    private static final DateTimeFormatter FORMAT_TANGGAL_ANTREAN = DateTimeFormatter.ofPattern("yyMMdd");

    /** Awalan kode antrean satu poli pada satu hari, mis. "U-261214-". */
    private static String awalanAntrean(Poli poli, LocalDate hari) {
        return poli.name().substring(0, 1) + "-" + hari.format(FORMAT_TANGGAL_ANTREAN) + "-";
    }

    /**
     * Kode antrean: huruf poli, tanggal, nomor urut hari itu (mis. U-261214-001).
     * Nomor mulai dari 001 lagi setiap hari; tanggal membuat kode tetap unik di database.
     * Format ini harus sama dengan yang dipakai modul web.
     */
    private static String kodeAntrean(Poli poli, LocalDate hari, int nomor) {
        return awalanAntrean(poli, hari) + String.format("%03d", nomor);
    }

    /** Hanya dipakai saat database tidak aktif: nomor terbesar hari ini di memori + 1. */
    private int nomorBerikutnyaDiMemori(Poli poli, LocalDate hari) {
        String awalan = awalanAntrean(poli, hari);
        int terbesar = 0;
        for (Kunjungan k : data.daftarKunjungan) {
            String kode = k.getNomorAntrean();
            if (kode == null || !kode.startsWith(awalan)) continue;
            try {
                terbesar = Math.max(terbesar, Integer.parseInt(kode.substring(awalan.length())));
            } catch (NumberFormatException ignored) {
                // kode lama / format lain: abaikan
            }
        }
        return terbesar + 1;
    }

    private static boolean kosong(String s) { return s == null || s.trim().isEmpty(); }
}
