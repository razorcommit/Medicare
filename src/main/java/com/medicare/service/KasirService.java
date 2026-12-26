package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.TransaksiDAO;
import com.medicare.model.*;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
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
        if (k == null) throw new IllegalArgumentException("Kunjungan tidak ditemukan.");
        if (metode == null) throw new IllegalArgumentException("Metode pembayaran wajib dipilih.");
        if (Double.isNaN(jumlah) || Double.isInfinite(jumlah))
            throw new IllegalArgumentException("Nominal pembayaran tidak valid.");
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
        konteks.simpanBerkas();
        return p;
    }

    /** Membaca nominal pembayaran dari isian teks (mis. "Rp 100.000" -> 100000). */
    public static double bacaUang(String teks) {
        return Uang.baca(teks);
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

    public enum ModeBatal {
        RETUR_OBAT("Retur obat / pasien batal"),
        KOREKSI_PEMBAYARAN("Koreksi pembayaran");
        private final String label;
        ModeBatal(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Membatalkan transaksi sebagai pembatalan final (retur obat) agar kompatibel dengan pemanggil lama. */
    public void batalkanTransaksi(String kodeTransaksi) {
        batalkanTransaksi(kodeTransaksi, ModeBatal.RETUR_OBAT);
    }

    /**
     * Membatalkan transaksi kasir:
     * - RETUR_OBAT: status kunjungan menjadi BATAL dan stok obat dikembalikan ke apotek.
     * - KOREKSI_PEMBAYARAN: status kunjungan kembali MENUNGGU_PEMBAYARAN (pasien membayar ulang), stok tidak diubah.
     */
    public void batalkanTransaksi(String kodeTransaksi, ModeBatal mode) {
        if (kodeTransaksi == null || kodeTransaksi.trim().isEmpty()) {
            throw new IllegalArgumentException("Kode transaksi tidak valid.");
        }
        if (mode == null) throw new IllegalArgumentException("Jenis pembatalan tidak valid.");
        String kode = kodeTransaksi.trim();

        // Aturan bisnis: transaksi yang sudah BATAL tidak boleh dibatalkan dua kali.
        for (Kunjungan k : data.daftarKunjungan) {
            Pembayaran b = k.getPembayaran();
            if (b != null && b.getKodeTransaksi().equalsIgnoreCase(kode) && b.isBatal()) {
                throw new IllegalStateException("Transaksi " + b.getKodeTransaksi()
                        + " sudah berstatus BATAL sebelumnya.");
            }
        }

        boolean kembalikanStok = mode == ModeBatal.RETUR_OBAT;
        Kunjungan.Status statusBaru = kembalikanStok
                ? Kunjungan.Status.BATAL : Kunjungan.Status.MENUNGGU_PEMBAYARAN;

        // 1. Eksekusi pembatalan atomik di database SQLite via TransaksiDAO
        if (konteks.menggunakanDatabase()) {
            try {
                transaksiDAO.batalkanTransaksiAtomik(kode, kembalikanStok, statusBaru);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Gagal membatalkan transaksi di database: " + e.getMessage(), e);
            }
        }

        // 2. Sinkronkan status di objek memori
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getPembayaran() != null && k.getPembayaran().getKodeTransaksi().equalsIgnoreCase(kode)) {
                k.getPembayaran().setStatus("BATAL");
                k.setStatus(statusBaru);
                // Stok hanya dikembalikan bila obat fisik dikembalikan ke apotek (retur).
                if (kembalikanStok && k.getPemeriksaan() != null && k.getPemeriksaan().getResep() != null) {
                    for (ItemResep item : k.getPemeriksaan().getResep().getItems()) {
                        item.getObat().tambahStok(item.getJumlah());
                    }
                }
                break;
            }
        }
        konteks.simpanBerkas();
    }

    public List<Kunjungan> getRiwayatTransaksi() {
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) if (k.getPembayaran() != null) r.add(k);
        return r;
    }

    /** Pencarian data riwayat transaksi untuk Live Search: SQL LIKE via DAO bila database aktif, selain itu di memori. */
    public List<Kunjungan> cariRiwayat(String kata) {
        if (konteks.menggunakanDatabase()) {
            try {
                // Query INNER JOIN, juga saat kolom cari kosong. Hasilnya dicocokkan dengan
                // objek di memori agar data resep (untuk cetak ulang struk) tetap lengkap.
                List<Kunjungan> hasil = new ArrayList<>();
                for (Kunjungan baris : transaksiDAO.cariRiwayatDenganLike(kata == null ? "" : kata.trim())) {
                    for (Kunjungan k : data.daftarKunjungan) {
                        if (k.getPembayaran() != null && k.getNomorAntrean().equals(baris.getNomorAntrean())) {
                            hasil.add(k);
                            break;
                        }
                    }
                }
                return hasil;
            } catch (DataAksesException e) {
                System.err.println("Gagal query LIKE riwayat di DAO: " + e.getMessage());
            }
        }
        if (kata == null || kata.trim().isEmpty()) {
            return getRiwayatTransaksi();
        }
        String q = kata.trim().toLowerCase();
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

    public StatistikKlinik getStatistikKlinik() {
        if (konteks.menggunakanDatabase()) return transaksiDAO.getStatistikKlinik();
        int bpjs = 0;
        int reguler = 0;
        double pendapatanReguler = 0;
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getPasien() instanceof PasienBPJS) bpjs++;
            else {
                reguler++;
                if (k.getPembayaran() != null && !k.getPembayaran().isBatal())
                    pendapatanReguler += k.getPembayaran().getTagihan();
            }
        }
        return new StatistikKlinik(bpjs, reguler, pendapatanReguler);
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

    // ---------- Laporan per periode (filter tanggal, ekspor CSV & PDF) ----------

    private static final DateTimeFormatter FORMAT_TANGGAL = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMAT_WAKTU = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    /** Memastikan periode lengkap dan urutannya benar. Melempar IllegalArgumentException bila tidak valid. */
    public void validasiPeriode(LocalDate mulai, LocalDate akhir) {
        if (mulai == null || akhir == null)
            throw new IllegalArgumentException("Tanggal mulai dan tanggal akhir wajib diisi (format dd/mm/yyyy).");
        if (mulai.isAfter(akhir))
            throw new IllegalArgumentException("Tanggal mulai tidak boleh setelah tanggal akhir.");
    }

    /** Transaksi pada periode tertentu (inklusif), terbaru lebih dulu. DAO bila database aktif, selain itu di memori. */
    public List<Kunjungan> getRiwayatPeriode(LocalDate mulai, LocalDate akhir) {
        validasiPeriode(mulai, akhir);
        if (konteks.menggunakanDatabase()) {
            try {
                return transaksiDAO.getByPeriode(mulai, akhir);
            } catch (DataAksesException e) {
                System.err.println("Gagal query periode di DAO: " + e.getMessage());
            }
        }
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : getRiwayatTransaksi()) {
            LocalDate t = k.getPembayaran().getWaktu().toLocalDate();
            if (!t.isBefore(mulai) && !t.isAfter(akhir)) r.add(k);
        }
        r.sort(Comparator.comparing((Kunjungan k) -> k.getPembayaran().getWaktu()).reversed());
        return r;
    }

    /** Jumlah transaksi dan total omzet pada periode (transaksi BATAL tidak dihitung). */
    public StatistikTransaksi getRingkasanPeriode(LocalDate mulai, LocalDate akhir) {
        validasiPeriode(mulai, akhir);
        if (konteks.menggunakanDatabase()) {
            return transaksiDAO.getRingkasanPeriode(mulai, akhir);
        }
        int total = 0;
        double omzet = 0;
        for (Kunjungan k : getRiwayatPeriode(mulai, akhir)) {
            Pembayaran p = k.getPembayaran();
            if (p.isBatal()) continue;
            total++;
            omzet += p.getTagihan();
        }
        return new StatistikTransaksi(total, omzet);
    }

    /** Ekspor laporan periode ke berkas CSV (UTF-8 dengan BOM agar terbaca benar di Excel). */
    public void eksporLaporanCsv(LocalDate mulai, LocalDate akhir, File berkas) throws IOException {
        validasiPeriode(mulai, akhir);
        List<Kunjungan> data = getRiwayatPeriode(mulai, akhir);
        if (data.isEmpty())
            throw new IllegalArgumentException("Tidak ada data transaksi pada periode ini untuk diekspor.");
        StatistikTransaksi ringkasan = getRingkasanPeriode(mulai, akhir);
        try (PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(berkas), StandardCharsets.UTF_8))) {
            out.print('\uFEFF');
            out.println("Laporan Transaksi Kasir MediCare");
            out.println("Periode," + mulai.format(FORMAT_TANGGAL) + " - " + akhir.format(FORMAT_TANGGAL));
            out.println();
            out.println("Kode Transaksi,Waktu,No. Antrean,Pasien,Poli,Jenis,Metode,Total,Status");
            for (Kunjungan k : data) {
                Pembayaran p = k.getPembayaran();
                out.println(String.join(",",
                        csv(p.getKodeTransaksi()),
                        csv(p.getWaktu().format(FORMAT_WAKTU)),
                        csv(k.getNomorAntrean()),
                        csv(k.getPasien().getNama()),
                        csv(String.valueOf(k.getPoli())),
                        csv(String.valueOf(k.getPasien().getJenisPasien())),
                        csv(String.valueOf(p.getMetode())),
                        csv(String.valueOf(Math.round(p.getTagihan()))),
                        csv(p.isBatal() ? "BATAL" : "SUKSES")));
            }
            out.println();
            out.println("Jumlah transaksi (tidak batal)," + ringkasan.getTotalTransaksi());
            out.println("Total omzet," + Math.round(ringkasan.getTotalOmzet()));
            if (out.checkError()) throw new IOException("Gagal menulis berkas CSV.");
        }
    }

    /** Ekspor laporan periode ke berkas PDF memakai OpenPDF. */
    public void eksporLaporanPdf(LocalDate mulai, LocalDate akhir, File berkas) throws IOException {
        validasiPeriode(mulai, akhir);
        List<Kunjungan> data = getRiwayatPeriode(mulai, akhir);
        if (data.isEmpty())
            throw new IllegalArgumentException("Tidak ada data transaksi pada periode ini untuk diekspor.");
        StatistikTransaksi ringkasan = getRingkasanPeriode(mulai, akhir);

        Font fJudul = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font fBiasa = FontFactory.getFont(FontFactory.HELVETICA, 9);
        Font fTebal = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);

        Document dok = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);
        // Catatan: dok.close() menulis seluruh isi PDF, jadi harus dipanggil SEBELUM stream ditutup.
        try (FileOutputStream fos = new FileOutputStream(berkas)) {
            PdfWriter.getInstance(dok, fos);
            dok.open();
            dok.add(new Paragraph("Laporan Transaksi Kasir MediCare", fJudul));
            dok.add(new Paragraph("Periode: " + mulai.format(FORMAT_TANGGAL) + " - " + akhir.format(FORMAT_TANGGAL), fBiasa));
            Paragraph rekap = new Paragraph("Jumlah transaksi (tidak batal): " + ringkasan.getTotalTransaksi()
                    + "    Total omzet: " + rupiah(ringkasan.getTotalOmzet()), fTebal);
            rekap.setSpacingAfter(10);
            dok.add(rekap);

            PdfPTable tabel = new PdfPTable(new float[]{1.2f, 1.5f, 1.2f, 2.4f, 1.6f, 1.1f, 1.3f, 1.5f, 1f});
            tabel.setWidthPercentage(100);
            tabel.setHeaderRows(1);
            for (String h : new String[]{"Kode", "Waktu", "No. Antrean", "Pasien", "Poli", "Jenis", "Metode", "Total", "Status"}) {
                PdfPCell c = new PdfPCell(new Phrase(h, fTebal));
                c.setBackgroundColor(new java.awt.Color(0xE7, 0xEF, 0xFC));
                c.setPadding(4);
                tabel.addCell(c);
            }
            for (Kunjungan k : data) {
                Pembayaran p = k.getPembayaran();
                sel(tabel, p.getKodeTransaksi(), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, p.getWaktu().format(FORMAT_WAKTU), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, k.getNomorAntrean(), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, k.getPasien().getNama(), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, String.valueOf(k.getPoli()), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, String.valueOf(k.getPasien().getJenisPasien()), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, String.valueOf(p.getMetode()), fBiasa, Element.ALIGN_LEFT);
                sel(tabel, rupiah(p.getTagihan()), fBiasa, Element.ALIGN_RIGHT);
                sel(tabel, p.isBatal() ? "BATAL" : "SUKSES", fBiasa, Element.ALIGN_LEFT);
            }
            if (data.isEmpty()) {
                PdfPCell kosong = new PdfPCell(new Phrase("Tidak ada transaksi pada periode ini.", fBiasa));
                kosong.setColspan(9);
                kosong.setPadding(8);
                tabel.addCell(kosong);
            }
            dok.add(tabel);
            dok.close();
        } catch (DocumentException e) {
            throw new IOException("Gagal membuat PDF: " + e.getMessage(), e);
        } finally {
            if (dok.isOpen()) {
                dok.close();
            }
        }
    }

    private static void sel(PdfPTable tabel, String teks, Font font, int rata) {
        PdfPCell c = new PdfPCell(new Phrase(teks == null ? "" : teks, font));
        c.setHorizontalAlignment(rata);
        c.setPadding(4);
        tabel.addCell(c);
    }

    /** Membungkus nilai CSV dengan tanda kutip bila memuat koma, kutip, atau baris baru. */
    private static String csv(String nilai) {
        if (nilai == null) return "";
        if (nilai.contains(",") || nilai.contains("\"") || nilai.contains("\n") || nilai.contains("\r"))
            return "\"" + nilai.replace("\"", "\"\"") + "\"";
        return nilai;
    }
}
