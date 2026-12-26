package com.medicare.service;

import com.medicare.model.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * White-Box Testing untuk logika bisnis KasirService (melalui pintu depan KlinikService).
 * Setiap pengujian memakai database SQLite baru di folder sementara, jadi medicare.db proyek tidak tersentuh.
 */
class KasirServiceTest {

    private static Path folderUji;
    private static KlinikService layanan;
    private static int nomorUrut;

    @BeforeAll
    static void siapkanDatabaseUji() throws IOException {
        folderUji = Files.createTempDirectory("medicare-uji-kasir-");
        System.setProperty("medicore.db", folderUji.resolve("medicare-uji.db").toString());
        System.setProperty("medicore.data", folderUji.resolve("medicare-uji.dat").toString());
        layanan = new KlinikService();
    }

    @AfterAll
    static void hapusDatabaseUji() {
        if (folderUji == null) return;
        try (Stream<Path> jalan = Files.walk(folderUji)) {
            jalan.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }

    // ---------- Pembantu ----------

    private static void masukSebagai(String username, String password) {
        User u = layanan.login(username, password);
        assertNotNull(u, "Login " + username + " harus berhasil pada data awal.");
    }

    private static Dokter dokterPertama(Poli poli) {
        return layanan.getDaftarDokter().stream()
                .filter(d -> d.getPoli() == poli)
                .findFirst().orElseThrow();
    }

    private static Kunjungan cariKunjungan(String nomorAntrean) {
        return layanan.getDaftarKunjungan().stream()
                .filter(k -> k.getNomorAntrean().equals(nomorAntrean))
                .findFirst().orElseThrow();
    }

    private static Obat obat(String kode) {
        return layanan.getDaftarObat().stream()
                .filter(o -> o.getKode().equals(kode))
                .findFirst().orElseThrow();
    }

    private static int stok(String kode) {
        return obat(kode).getStok();
    }

    private static boolean adaRiwayatRetur(String kodeObat, String kodeTransaksi) {
        for (RiwayatStok r : layanan.getRiwayatStok(obat(kodeObat))) {
            if (r.getJenis() == RiwayatStok.Jenis.RETUR && r.getKeterangan() != null
                    && r.getKeterangan().contains(kodeTransaksi)) return true;
        }
        return false;
    }

    /**
     * Menyiapkan satu kunjungan lengkap sampai MENUNGGU_PEMBAYARAN:
     * daftar (admin) -> panggil & periksa dengan resep 2 obat (dokter) -> serahkan obat (apoteker).
     * Resep: Paracetamol 500 mg (OB001) x2 dan Amoxicillin 500 mg (OB002) x1.
     */
    private static Kunjungan buatKunjunganSiapBayar() {
        String nik = String.format("3374%012d", ++nomorUrut);
        masukSebagai("admin", "admin123");
        Dokter dokter = dokterPertama(Poli.UMUM);
        Kunjungan k = layanan.daftarPasien("Pasien Uji " + nomorUrut, nik, "081234567890",
                "Jl. Pengujian No. " + nomorUrut, "Demam", false, null, Poli.UMUM, dokter);

        masukSebagai("sari", "dokter123");
        Dokter sari = dokterPertama(Poli.UMUM);
        layanan.panggilPasien(k, sari);
        Resep resep = new Resep();
        resep.tambah(new ItemResep(obat("OB001"), 2, "3x1 sesudah makan"));
        resep.tambah(new ItemResep(obat("OB002"), 1, "3x1 sesudah makan"));
        layanan.simpanPemeriksaan(k, "165", "60", "120/80", "-", "-", "Kontrol", "Demam", resep, sari);

        masukSebagai("apoteker", "apoteker123");
        layanan.serahkanObat(k, "Apoteker Uji");
        assertEquals(Kunjungan.Status.MENUNGGU_PEMBAYARAN, k.getStatus(),
                "Prasyarat: kunjungan harus sampai di kasir.");
        masukSebagai("kasir", "kasir123");
        return k;
    }

    // ---------- White-Box ----------

    @Test
    @DisplayName("WB-01: Cabang bayar < tagihan, nominal tidak valid, dan metode kosong ditolak tanpa mengubah data")
    void wb01_pembayaranKurangDanNominalTidakValidDitolak() {
        // ARRANGE
        Kunjungan k = buatKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        int stokAwal = stok("OB001");

        // Pembacaan nominal: "Rp 15.000" -> 15000, huruf -> 0, minus TIDAK boleh berubah jadi positif.
        assertEquals(15000.0, KlinikService.bacaUang("Rp 15.000"), 0.001);
        assertEquals(0.0, KlinikService.bacaUang("abc"), 0.001);
        assertEquals(-15000.0, KlinikService.bacaUang("-Rp 15.000"), 0.001);

        // ACT & ASSERT: branch TRUE dari if (jumlah < tagihan)
        IllegalArgumentException kurang = assertThrows(IllegalArgumentException.class,
                () -> layanan.bayar(k, MetodeBayar.CASH, tagihan - 1));
        assertTrue(kurang.getMessage().contains("Pembayaran kurang"), "Pesan: " + kurang.getMessage());

        // Nominal negatif (hasil pembacaan "-15.000") juga harus jatuh ke penolakan yang sama.
        IllegalArgumentException negatif = assertThrows(IllegalArgumentException.class,
                () -> layanan.bayar(k, MetodeBayar.CASH, -15000));
        assertTrue(negatif.getMessage().contains("Pembayaran kurang"), "Pesan: " + negatif.getMessage());

        // Nominal NaN tidak boleh lolos perbandingan.
        IllegalArgumentException nan = assertThrows(IllegalArgumentException.class,
                () -> layanan.bayar(k, MetodeBayar.CASH, Double.NaN));
        assertTrue(nan.getMessage().contains("Nominal"), "Pesan: " + nan.getMessage());

        // Metode null tidak boleh membuat pembayaran setengah jadi.
        IllegalArgumentException tanpaMetode = assertThrows(IllegalArgumentException.class,
                () -> layanan.bayar(k, null, tagihan));
        assertTrue(tanpaMetode.getMessage().contains("Metode"), "Pesan: " + tanpaMetode.getMessage());

        // Data memori tidak berubah.
        assertNull(k.getPembayaran());
        assertEquals(Kunjungan.Status.MENUNGGU_PEMBAYARAN, k.getStatus());
        assertEquals(stokAwal, stok("OB001"));

        // Data database juga tidak berubah setelah dimuat ulang.
        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        assertNull(db.getPembayaran());
        assertEquals(Kunjungan.Status.MENUNGGU_PEMBAYARAN, db.getStatus());
        assertEquals(stokAwal, stok("OB001"));
    }

    @Test
    @DisplayName("WB-02: Cabang bayar >= tagihan lolos, status SELESAI, kembalian benar, stok tetap")
    void wb02_pembayaranCukupBerhasil() {
        // ARRANGE
        Kunjungan k = buatKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        int stokParacetamol = stok("OB001");
        int stokAmoxicillin = stok("OB002");

        // ACT: branch FALSE dari if (jumlah < tagihan), uang lebih Rp 5.000.
        Pembayaran p = layanan.bayar(k, MetodeBayar.CASH, tagihan + 5000);

        // ASSERT: objek pembayaran & kunjungan
        assertNotNull(p);
        assertEquals("SUKSES", p.getStatus());
        assertFalse(p.isBatal());
        assertEquals(tagihan, p.getTagihan(), 0.001);
        assertEquals(tagihan + 5000, p.getDibayar(), 0.001);
        assertEquals(5000.0, p.getKembalian(), 0.001);
        assertEquals(Kunjungan.Status.SELESAI, k.getStatus());

        // Pembayaran tidak mengubah stok (stok sudah dikurangi saat apoteker menyerahkan obat).
        assertEquals(stokParacetamol, stok("OB001"));
        assertEquals(stokAmoxicillin, stok("OB002"));

        // ASSERT: hasil tersimpan di database
        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        assertEquals(Kunjungan.Status.SELESAI, db.getStatus());
        assertNotNull(db.getPembayaran());
        assertEquals(p.getKodeTransaksi(), db.getPembayaran().getKodeTransaksi());
        assertFalse(db.getPembayaran().isBatal());
        assertEquals(5000.0, db.getPembayaran().getKembalian(), 0.001);
        assertEquals(stokParacetamol, stok("OB001"));
        assertEquals(stokAmoxicillin, stok("OB002"));
    }

    @Test
    @DisplayName("WB-03: Void RETUR_OBAT menjalankan perulangan restock semua item, kunjungan BATAL final")
    void wb03_voidReturMengembalikanStokSemuaItem() {
        // ARRANGE: kunjungan dengan 2 item resep (perulangan 2 iterasi).
        Kunjungan k = buatKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        int stokParacetamolSetelahSerah = stok("OB001");
        int stokAmoxicillinSetelahSerah = stok("OB002");
        Pembayaran p = layanan.bayar(k, MetodeBayar.CASH, tagihan);
        String kode = p.getKodeTransaksi();

        // ACT
        layanan.batalkanTransaksi(kode, KasirService.ModeBatal.RETUR_OBAT);

        // ASSERT: status & stok memori
        assertTrue(k.getPembayaran().isBatal());
        assertEquals(Kunjungan.Status.BATAL, k.getStatus());
        assertEquals(stokParacetamolSetelahSerah + 2, stok("OB001"));
        assertEquals(stokAmoxicillinSetelahSerah + 1, stok("OB002"));
        assertTrue(adaRiwayatRetur("OB001", kode));
        assertTrue(adaRiwayatRetur("OB002", kode));

        // ASSERT: pembatalan ganda ditolak (exception path)
        IllegalStateException ganda = assertThrows(IllegalStateException.class,
                () -> layanan.batalkanTransaksi(kode, KasirService.ModeBatal.RETUR_OBAT));
        assertTrue(ganda.getMessage().contains("sudah berstatus BATAL"), "Pesan: " + ganda.getMessage());

        // ASSERT: kunjungan BATAL tidak bisa dibayar lagi
        assertThrows(IllegalStateException.class, () -> layanan.bayar(k, MetodeBayar.CASH, tagihan));

        // ASSERT: hasil di database bertahan setelah muat ulang
        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        assertEquals(Kunjungan.Status.BATAL, db.getStatus());
        assertTrue(db.getPembayaran().isBatal());
        assertEquals(stokParacetamolSetelahSerah + 2, stok("OB001"));
        assertEquals(stokAmoxicillinSetelahSerah + 1, stok("OB002"));
    }

    @Test
    @DisplayName("WB-04: Void KOREKSI_PEMBAYARAN tidak mengubah stok dan pasien bisa membayar ulang")
    void wb04_koreksiPembayaranTidakMengubahStokDanBisaBayarUlang() {
        // ARRANGE
        Kunjungan k = buatKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        int stokParacetamol = stok("OB001");
        int stokAmoxicillin = stok("OB002");
        Pembayaran pLama = layanan.bayar(k, MetodeBayar.CASH, tagihan);
        String kodeLama = pLama.getKodeTransaksi();

        // ACT: void mode koreksi
        layanan.batalkanTransaksi(kodeLama, KasirService.ModeBatal.KOREKSI_PEMBAYARAN);

        // ASSERT: pembayaran lama BATAL, kunjungan kembali ke kasir, stok TIDAK berubah
        assertTrue(k.getPembayaran().isBatal());
        assertEquals(Kunjungan.Status.MENUNGGU_PEMBAYARAN, k.getStatus());
        assertEquals(stokParacetamol, stok("OB001"));
        assertEquals(stokAmoxicillin, stok("OB002"));
        assertFalse(adaRiwayatRetur("OB001", kodeLama));
        assertFalse(adaRiwayatRetur("OB002", kodeLama));

        // ASSERT: kondisi tersimpan di database
        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        assertTrue(db.getPembayaran().isBatal());
        assertEquals(Kunjungan.Status.MENUNGGU_PEMBAYARAN, db.getStatus());
        assertEquals(stokParacetamol, stok("OB001"));
        assertEquals(stokAmoxicillin, stok("OB002"));

        // ACT: pasien membayar ulang dengan metode berbeda
        masukSebagai("kasir", "kasir123");
        Pembayaran pBaru = layanan.bayar(db, MetodeBayar.TRANSFER, tagihan);

        // ASSERT: transaksi baru sukses, stok tetap, kode transaksi baru
        assertNotEquals(kodeLama, pBaru.getKodeTransaksi());
        assertFalse(pBaru.isBatal());
        assertEquals("SUKSES", pBaru.getStatus());
        assertEquals(MetodeBayar.TRANSFER, pBaru.getMetode());
        assertEquals(Kunjungan.Status.SELESAI, db.getStatus());
        assertEquals(stokParacetamol, stok("OB001"));
        assertEquals(stokAmoxicillin, stok("OB002"));

        layanan.muatUlang();
        Kunjungan db2 = cariKunjungan(nomor);
        assertEquals(Kunjungan.Status.SELESAI, db2.getStatus());
        assertFalse(db2.getPembayaran().isBatal());
        assertEquals(MetodeBayar.TRANSFER, db2.getPembayaran().getMetode());
        assertEquals(stokParacetamol, stok("OB001"));
        assertEquals(stokAmoxicillin, stok("OB002"));
    }

    @Test
    @DisplayName("WB-05: Validasi periode dan ekspor CSV/PDF menolak periode kosong serta menghasilkan berkas valid")
    void wb05_validasiPeriodeDanEksporLaporan() throws IOException {
        masukSebagai("kasir", "kasir123");
        LocalDate hari = LocalDate.now();

        // Branch validasi periode
        IllegalArgumentException terbalik = assertThrows(IllegalArgumentException.class,
                () -> layanan.validasiPeriode(hari, hari.minusDays(1)));
        assertTrue(terbalik.getMessage().contains("tidak boleh setelah"), "Pesan: " + terbalik.getMessage());
        assertThrows(IllegalArgumentException.class, () -> layanan.validasiPeriode(null, hari));
        assertThrows(IllegalArgumentException.class, () -> layanan.validasiPeriode(hari, null));

        // Periode kosong: ekspor harus ditolak dan tidak membuat berkas kosong.
        LocalDate kosong = LocalDate.of(2000, 1, 1);
        assertTrue(layanan.getRiwayatPeriode(kosong, kosong).isEmpty());
        File csvKosong = folderUji.resolve("kosong.csv").toFile();
        File pdfKosong = folderUji.resolve("kosong.pdf").toFile();
        IllegalArgumentException exCsv = assertThrows(IllegalArgumentException.class,
                () -> layanan.eksporLaporanCsv(kosong, kosong, csvKosong));
        assertTrue(exCsv.getMessage().contains("Tidak ada data"), "Pesan: " + exCsv.getMessage());
        assertFalse(csvKosong.exists(), "CSV kosong tidak boleh dibuat.");
        IllegalArgumentException exPdf = assertThrows(IllegalArgumentException.class,
                () -> layanan.eksporLaporanPdf(kosong, kosong, pdfKosong));
        assertTrue(exPdf.getMessage().contains("Tidak ada data"), "Pesan: " + exPdf.getMessage());
        assertFalse(pdfKosong.exists(), "PDF kosong tidak boleh dibuat.");

        // Periode berisi data: siapkan satu transaksi sukses lalu ekspor CSV dan PDF.
        Kunjungan k = buatKunjunganSiapBayar();
        layanan.bayar(k, MetodeBayar.CASH, k.getTotalTagihan());
        List<Kunjungan> isi = layanan.getRiwayatPeriode(hari, hari);
        assertFalse(isi.isEmpty());
        StatistikTransaksi ringkasan = layanan.getRingkasanPeriode(hari, hari);
        assertTrue(ringkasan.getTotalTransaksi() >= 1);
        assertTrue(ringkasan.getTotalOmzet() >= k.getTotalTagihan());

        File csvIsi = folderUji.resolve("laporan-uji.csv").toFile();
        File pdfIsi = folderUji.resolve("laporan-uji.pdf").toFile();
        layanan.eksporLaporanCsv(hari, hari, csvIsi);
        layanan.eksporLaporanPdf(hari, hari, pdfIsi);

        assertTrue(csvIsi.isFile() && csvIsi.length() > 0);
        String teksCsv = Files.readString(csvIsi.toPath(), StandardCharsets.UTF_8);
        assertTrue(teksCsv.contains("Kode Transaksi,Waktu,No. Antrean"));
        assertTrue(teksCsv.contains(k.getNomorAntrean()));
        assertTrue(csvIsi.delete());

        assertTrue(pdfIsi.isFile() && pdfIsi.length() > 100);
        byte[] awalPdf = Files.readAllBytes(pdfIsi.toPath());
        assertEquals("%PDF", new String(awalPdf, 0, 4, StandardCharsets.ISO_8859_1));
        assertTrue(pdfIsi.delete());
    }
}
