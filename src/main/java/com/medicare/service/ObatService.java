package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.ObatDAO;
import com.medicare.db.RiwayatStokDAO;
import com.medicare.db.TransaksiDAO;
import com.medicare.model.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Logika bisnis persediaan obat dan apotek: tambah obat, tambah stok, hapus obat, riwayat stok, dan penyerahan obat.
 * Aturan: tidak ada javax.swing dan tidak ada java.sql di sini; SQL seluruhnya ada di DAO.
 */
public class ObatService {
    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final ObatDAO obatDAO = new ObatDAO();
    private final RiwayatStokDAO riwayatStokDAO = new RiwayatStokDAO();
    private final TransaksiDAO transaksiDAO = new TransaksiDAO();

    ObatService(KonteksKlinik konteks) {
        this.konteks = konteks;
        this.data = konteks.data;
    }

    // ---------- Ambil data ----------
    public List<Obat> getDaftarObat() { return Collections.unmodifiableList(data.daftarObat); }

    /** Obat yang stoknya sudah menyentuh batas minimalnya, yang paling sedikit lebih dulu. */
    public List<Obat> getObatMenipis() {
        List<Obat> r = new ArrayList<>();
        for (Obat o : data.daftarObat) if (o.isMenipis()) r.add(o);
        r.sort(Comparator.comparingInt(Obat::getStok).thenComparing(Obat::getNama));
        return r;
    }

    /** Riwayat perubahan stok satu obat (stok awal, tambah, keluar, retur), yang terbaru lebih dulu. */
    public List<RiwayatStok> getRiwayatStok(Obat obat) {
        try {
            return riwayatStokDAO.getByObat(obat.getKode());
        } catch (DataAksesException e) {
            throw new IllegalStateException("Riwayat stok gagal dibaca dari database.", e);
        }
    }

    /** Merapikan nama obat: spasi di tepi dibuang dan spasi ganda dijadikan satu. */
    public static String rapikanNama(String nama) {
        return nama == null ? "" : nama.trim().replaceAll("\\s+", " ");
    }

    // ---------- Persediaan ----------
    /** Menambah jenis obat baru dengan batas minimal bawaan; kode dibuat otomatis (OB011, OB012, ...). */
    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal) {
        return tambahObatBaru(nama, satuan, harga, stokAwal, Obat.BATAS_MENIPIS);
    }

    /** Menambah jenis obat baru ke daftar persediaan; kode dibuat otomatis (OB011, OB012, ...). */
    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal, int batasMinimal) {
        nama = rapikanNama(nama);
        satuan = satuan == null ? "" : satuan.trim();
        if (nama.isEmpty()) throw new IllegalArgumentException("Nama obat wajib diisi.");
        if (satuan.isEmpty()) throw new IllegalArgumentException("Satuan wajib diisi (mis. tablet, kapsul, botol).");
        cekAngka(harga, stokAwal);
        cekBatas(batasMinimal);

        Obat baru;
        if (konteks.menggunakanDatabase()) {
            try {
                Obat sama = obatDAO.findByNama(nama);
                if (sama != null) throw sudahAda(sama);
                baru = new Obat(obatDAO.kodeBerikutnya(), nama, satuan, harga, stokAwal, batasMinimal);
                obatDAO.simpanObatBaru(baru);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Obat gagal disimpan ke database. Silakan coba lagi.", e);
            }
        } else {
            for (Obat o : data.daftarObat) if (o.getNama().equalsIgnoreCase(nama)) throw sudahAda(o);
            int maks = 0;
            for (Obat o : data.daftarObat) {
                String k = o.getKode();
                if (k.startsWith("OB") && k.substring(2).matches("\\d+")) maks = Math.max(maks, Integer.parseInt(k.substring(2)));
            }
            baru = new Obat(String.format("OB%03d", maks + 1), nama, satuan, harga, stokAwal, batasMinimal);
        }
        data.daftarObat.add(baru);
        konteks.simpanBerkas();
        return baru;
    }

    /**
     * Menyimpan isian form obat (teks mentah) untuk obat baru maupun yang sudah ada.
     * Pembacaan angka dan seluruh validasi ditangani di Service, bukan di tampilan.
     * Kolom tambah stok yang dikosongkan berarti tidak menambah stok; angka 0 ditolak.
     */
    public Obat simpanDariForm(Obat dipilih, String nama, String satuan, String batasTeks,
                               String tambahTeks, String hargaTeks) {
        int batas = bacaBulat(batasTeks, "Batas minimal harus berupa angka bulat, mis. 20.");
        String teksTambah = tambahTeks == null ? "" : tambahTeks.trim();
        int tambah;
        if (teksTambah.isEmpty()) {
            tambah = 0;
        } else {
            tambah = bacaBulat(teksTambah, "Tambah stok harus berupa angka bulat.");
            if (tambah < 0) throw new IllegalArgumentException("Tambah stok tidak boleh negatif.");
            if (tambah == 0) throw new IllegalArgumentException("Tambah stok harus lebih dari 0.");
        }
        double harga = bacaHarga(hargaTeks);
        if (dipilih == null) return tambahObatBaru(nama, satuan, harga, tambah, batas);
        ubahObat(dipilih, nama, satuan, harga, batas);
        if (tambah > 0) tambahStok(dipilih, tambah);
        return dipilih;
    }

    /** Mengubah nama, satuan, harga, dan batas minimal obat; jumlah stok tidak berubah. */
    public Obat ubahObat(Obat obat, String nama, String satuan, double harga, int batasMinimal) {
        if (obat == null || !data.daftarObat.contains(obat)) throw new IllegalArgumentException("Obat tidak ditemukan.");
        nama = rapikanNama(nama);
        satuan = satuan == null ? "" : satuan.trim();
        if (nama.isEmpty()) throw new IllegalArgumentException("Nama obat wajib diisi.");
        if (satuan.isEmpty()) throw new IllegalArgumentException("Satuan wajib diisi (mis. tablet, kapsul, botol).");
        cekAngka(harga, 0);
        cekBatas(batasMinimal);

        if (konteks.menggunakanDatabase()) {
            try {
                Obat sama = obatDAO.findByNama(nama);
                if (sama != null && !sama.getKode().equals(obat.getKode())) throw sudahAda(sama);
                obatDAO.ubah(obat.getKode(), nama, satuan, harga, batasMinimal);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Perubahan obat gagal disimpan ke database. Silakan coba lagi.", e);
            }
        } else {
            for (Obat o : data.daftarObat)
                if (o != obat && o.getNama().equalsIgnoreCase(nama)) throw sudahAda(o);
        }
        obat.setNama(nama);
        obat.setSatuan(satuan);
        obat.setHarga(harga);
        obat.setBatasMinimal(batasMinimal);
        konteks.simpanBerkas();
        return obat;
    }

    private static IllegalArgumentException sudahAda(Obat o) {
        return new IllegalArgumentException("Obat \"" + o.getNama() + "\" sudah ada (" + o.getKode() + "). Gunakan Tambah Stok.");
    }

    private static void cekAngka(double harga, int stokAwal) {
        if (Double.isNaN(harga) || Double.isInfinite(harga) || harga <= 0)
            throw new IllegalArgumentException("Harga harus lebih dari 0.");
        if (stokAwal < 0) throw new IllegalArgumentException("Stok awal tidak boleh negatif.");
    }

    private static void cekBatas(int batasMinimal) {
        if (batasMinimal < 1) throw new IllegalArgumentException("Batas minimal harus 1 atau lebih.");
    }

    private static int bacaBulat(String teks, String pesan) {
        try {
            return Integer.parseInt(teks == null ? "" : teks.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(pesan);
        }
    }

    /** Membaca harga dari isian seperti "15.000" atau "1500,50"; nilai harus lebih dari 0. */
    private static double bacaHarga(String teks) {
        String mentah = teks == null ? "" : teks.trim();
        if (mentah.indexOf('-') >= 0) throw new IllegalArgumentException("Harga tidak boleh negatif.");
        String s = mentah.replaceAll("[^0-9.,]", "");
        if (s.isEmpty()) throw new IllegalArgumentException("Harga wajib diisi, mis. 1500.");
        if (s.contains(",")) s = s.replace(".", "").replace(",", ".");
        else s = s.replace(".", "");
        try {
            double v = Double.parseDouble(s);
            if (v <= 0) throw new IllegalArgumentException("Harga harus lebih dari 0.");
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Harga harus berupa angka, mis. 1500.");
        }
    }

    /**
     * Menghapus obat dari daftar persediaan. Ditolak bila obat masih ada di resep pasien yang menunggu
     * penyerahan di apotek. Riwayat resep/transaksi lama tetap utuh.
     */
    public void hapusObat(Obat obat) {
        if (obat == null || !data.daftarObat.contains(obat)) throw new IllegalArgumentException("Obat tidak ditemukan.");
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getStatus() != Kunjungan.Status.MENUNGGU_APOTEK || k.getPemeriksaan() == null
                    || k.getPemeriksaan().getResep() == null) continue;
            for (ItemResep i : k.getPemeriksaan().getResep().getItems())
                if (i.getObat() == obat)
                    throw new IllegalArgumentException(obat.getNama() + " tidak bisa dihapus: masih ada di resep pasien "
                            + k.getPasien().getNama() + " (" + k.getNomorAntrean() + ") yang menunggu apotek.");
        }
        if (konteks.menggunakanDatabase()) {
            try {
                obatDAO.hapus(obat.getKode());
            } catch (DataAksesException e) {
                throw new IllegalStateException("Obat gagal dihapus dari database. Silakan coba lagi.", e);
            }
        }
        data.daftarObat.remove(obat);
        konteks.simpanBerkas();
    }

    public void tambahStok(Obat obat, int jumlah) {
        if (obat == null || !data.daftarObat.contains(obat))
            throw new IllegalArgumentException("Obat tidak ditemukan.");
        if (jumlah <= 0) throw new IllegalArgumentException("Jumlah harus lebih dari 0.");
        if (konteks.menggunakanDatabase()) {
            try {
                obatDAO.tambahStok(obat.getKode(), jumlah, "Penambahan stok oleh apotek");
            } catch (DataAksesException e) {
                throw new IllegalStateException("Stok gagal ditambahkan di database. Silakan coba lagi.", e);
            }
        }
        obat.tambahStok(jumlah);
        konteks.simpanBerkas();
    }

    // ---------- Apoteker ----------
    /** Memvalidasi stok, mengurangi stok, mencatat penyerahan, lalu status menjadi MENUNGGU_PEMBAYARAN. */
    public void serahkanObat(Kunjungan k, String namaApoteker) {
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_APOTEK)
            throw new IllegalStateException("Kunjungan tidak sedang menunggu apotek.");
        Resep resep = k.getPemeriksaan().getResep();
        List<ItemResep> kurang = resep.getItemTidakTersedia();
        if (!kurang.isEmpty()) {
            StringBuilder sb = new StringBuilder("Obat tidak tersedia / stok kurang:");
            for (ItemResep i : kurang) {
                sb.append("\n- ").append(i.getObat().getNama()).append(" (butuh ").append(i.getJumlah())
                  .append(", stok ").append(i.getObat().getStok()).append(")");
            }
            throw new IllegalStateException(sb.toString());
        }
        // Simpan pembaruan status dan pengurangan stok obat secara atomik ke database via TransaksiDAO
        if (konteks.menggunakanDatabase()) {
            try {
                transaksiDAO.serahkanObatAtomik(k, namaApoteker);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Gagal memproses penyerahan obat di database (rollback): " + e.getMessage(), e);
            }
        }
        for (ItemResep i : resep.getItems()) i.getObat().kurangiStok(i.getJumlah());
        k.setDiserahkanOleh(namaApoteker);
        k.setStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN);
        konteks.simpanBerkas();
    }
}
