package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.TransaksiDAO;
import com.medicare.model.*;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Logika bisnis kasir: pembayaran, struk, pembatalan transaksi, riwayat, dan laporan. */
public class KasirService {
    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final TransaksiDAO transaksiDAO = new TransaksiDAO();

    KasirService(KonteksKlinik konteks) {
        this.konteks = konteks;
        this.data = konteks.data;
    }

    public Pembayaran bayar(Kunjungan k, MetodeBayar metode, double jumlah) {
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMBAYARAN)
            throw new IllegalStateException("Kunjungan tidak sedang menunggu pembayaran.");
        double tagihan = k.getTotalTagihan();
        if (jumlah < tagihan)
            throw new IllegalArgumentException("Pembayaran kurang " + rupiah(tagihan - jumlah) + ".");
        data.counterTransaksi++;
        Pembayaran p = new Pembayaran(String.format("TRX-%04d", data.counterTransaksi), metode, tagihan, jumlah);
        k.setPembayaran(p);
        k.setStatus(Kunjungan.Status.SELESAI);

        // Simpan transaksi dan update status secara atomik via TransaksiDAO (commit() & rollback())
        if (konteks.menggunakanDatabase()) {
            try {
                transaksiDAO.simpanTransaksiBayarAtomik(k, p, data.counterTransaksi);
            } catch (DataAksesException e) {
                k.setPembayaran(null);
                k.setStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN);
                data.counterTransaksi--;
                throw new IllegalStateException("Gagal memproses transaksi kasir di database (rollback): " + e.getMessage(), e);
            }
        }
        konteks.simpan();
        return p;
    }

    public String buatStruk(Kunjungan k) {
        Pembayaran b = k.getPembayaran();
        StringBuilder sb = new StringBuilder();
        sb.append("========= MEDICORE =========\n");
        sb.append("Bukti Transaksi ").append(b.getKodeTransaksi()).append("\n");
        sb.append(b.getWaktu().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"))).append("\n");
        sb.append("----------------------------\n");
        sb.append("Pasien : ").append(k.getPasien().getNama()).append(" (").append(k.getPasien().getNoRekamMedis()).append(")\n");
        sb.append("Jenis  : ").append(k.getPasien().getJenisPasien()).append("\n");
        sb.append("Poli   : ").append(k.getPoli()).append(" / ").append(k.getDokterPelayan().getNama()).append("\n");
        sb.append("----------------------------\n");
        sb.append(String.format("Layanan : %s%n", rupiah(k.getPoli().getTarif())));
        for (ItemResep i : k.getPemeriksaan().getResep().getItems()) {
            sb.append(String.format("%s x%d : %s%n", i.getObat().getNama(), i.getJumlah(), rupiah(i.getSubtotal())));
        }
        sb.append(String.format("Subtotal: %s%n", rupiah(k.getSubtotalAsli())));
        if (k.getPasien() instanceof PasienBPJS)
            sb.append(String.format("Potongan BPJS (%.0f%%): -%s%n", PasienBPJS.PERSEN_DITANGGUNG, rupiah(k.getPotongan())));
        sb.append("----------------------------\n");
        sb.append("TOTAL   : ").append(rupiah(b.getTagihan())).append("\n");
        sb.append("Metode  : ").append(b.getMetode()).append("\n");
        sb.append("Dibayar : ").append(rupiah(b.getDibayar())).append("\n");
        sb.append("Kembali : ").append(rupiah(b.getKembalian())).append("\n");
        return sb.toString();
    }

    /** Rupiah tanpa angka sen, mengikuti tampilan rancangan: Rp 2.500. */
    public static String rupiah(double v) {
        return "Rp " + NumberFormat.getNumberInstance(new Locale("id", "ID")).format(Math.round(v));
    }

    /** Membatalkan transaksi kasir (Void / Return) dan mengembalikan stok obat ke apotek secara atomik. */
    public void batalkanTransaksi(String kodeTransaksi) {
        if (kodeTransaksi == null || kodeTransaksi.trim().isEmpty()) {
            throw new IllegalArgumentException("Kode transaksi tidak valid.");
        }

        // 1. Eksekusi pembatalan atomik dan pengembalian stok di database SQLite via TransaksiDAO
        if (konteks.menggunakanDatabase()) {
            try {
                transaksiDAO.batalkanTransaksiAtomik(kodeTransaksi.trim());
            } catch (DataAksesException e) {
                throw new IllegalStateException("Gagal membatalkan transaksi di database: " + e.getMessage(), e);
            }
        }

        // 2. Sinkronkan status di objek memori
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getPembayaran() != null && k.getPembayaran().getKodeTransaksi().equalsIgnoreCase(kodeTransaksi.trim())) {
                k.getPembayaran().setStatus("BATAL");
                k.setStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN);
                // Kembalikan stok di memori
                if (k.getPemeriksaan() != null && k.getPemeriksaan().getResep() != null) {
                    for (ItemResep item : k.getPemeriksaan().getResep().getItems()) {
                        item.getObat().tambahStok(item.getJumlah());
                    }
                }
                break;
            }
        }
        konteks.simpan();
    }

    public List<Kunjungan> getRiwayatTransaksi() {
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) if (k.getPembayaran() != null) r.add(k);
        return r;
    }

    /** Pencarian data riwayat transaksi untuk Live Search: SQL LIKE via DAO bila database aktif, selain itu di memori. */
    public List<Kunjungan> cariRiwayat(String kata) {
        if (kata == null || kata.trim().isEmpty()) {
            return getRiwayatTransaksi();
        }
        if (konteks.menggunakanDatabase()) {
            try {
                return transaksiDAO.cariRiwayatDenganLike(kata.trim());
            } catch (DataAksesException e) {
                System.err.println("Gagal query LIKE riwayat di DAO: " + e.getMessage());
            }
        }
        String q = kata.toLowerCase();
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getPembayaran() == null) continue;
            Pembayaran p = k.getPembayaran();
            Pasien pas = k.getPasien();
            if (p.getKodeTransaksi().toLowerCase().contains(q)
                    || pas.getNama().toLowerCase().contains(q)
                    || pas.getNoRekamMedis().toLowerCase().contains(q)
                    || k.getNomorAntrean().toLowerCase().contains(q)) r.add(k);
        }
        return r;
    }

    /** Ringkasan statistik (COUNT & SUM) untuk Summary Bar tabel transaksi. */
    public StatistikTransaksi getStatistikTransaksi() {
        if (konteks.menggunakanDatabase()) {
            return transaksiDAO.getRingkasanStatistik();
        }
        // Fallback perhitungan di memori
        int totalTrx = 0;
        double totalOmzet = 0;
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getPembayaran() != null && !k.getPembayaran().isBatal()) {
                totalTrx++;
                totalOmzet += k.getPembayaran().getTagihan();
            }
        }
        return new StatistikTransaksi(totalTrx, totalOmzet);
    }

    /** Laporan laba rugi klinik (untuk admin). */
    public LabaRugiData getLaporanLabaRugi() {
        if (konteks.menggunakanDatabase()) {
            return transaksiDAO.hitungLabaRugi();
        }
        // Fallback perhitungan di memori
        int totalTrx = 0;
        double totalOmzet = 0;
        double totalLayanan = 0;
        double totalObat = 0;
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getPembayaran() != null && !k.getPembayaran().isBatal()) {
                totalTrx++;
                double tagihan = k.getPembayaran().getTagihan();
                totalOmzet += tagihan;
                double tarifLayanan = k.getPoli().getTarif();
                double porsiLayanan = Math.min(tagihan, tarifLayanan);
                double porsiObat = Math.max(0, tagihan - porsiLayanan);
                totalLayanan += porsiLayanan;
                totalObat += porsiObat;
            }
        }
        double hppObat = totalObat * 0.70;
        double labaKotor = totalOmzet - hppObat;
        return new LabaRugiData(totalTrx, totalOmzet, totalLayanan, totalObat, hppObat, labaKotor, labaKotor);
    }
}
