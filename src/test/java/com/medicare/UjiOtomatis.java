package com.medicare;

import com.medicare.dao.PenggunaDAO;
import com.medicare.db.KoneksiDB;
import com.medicare.model.*;
import com.medicare.service.AuthService;
import com.medicare.service.KlinikService;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;

/**
 * Pengujian otomatis MEDICORE (tanpa JUnit, cukup JDK).
 * Jalankan dengan skrip uji.sh / uji.bat di akar proyek; database uji
 * terpisah lewat -Dmedicore.db dan -Dmedicore.data.
 * Keluar dengan kode 0 bila semua lolos, 1 bila ada yang gagal.
 */
public class UjiOtomatis {
    private static int lolos = 0, gagal = 0;

    private static void cek(String nama, boolean kondisi) {
        if (kondisi) { lolos++; System.out.println("[LOLOS] " + nama); }
        else { gagal++; System.out.println("[GAGAL] " + nama); }
    }

    public static void main(String[] args) throws Exception {
        System.exit(jalankan() == 0 ? 0 : 1);
    }

    /** Menjalankan seluruh pemeriksaan; mengembalikan jumlah yang gagal. */
    public static int jalankan() throws Exception {
        lolos = 0; gagal = 0;
        KoneksiDB.inisialisasi();
        AuthService auth = new AuthService();

        // --- Login pengguna (tabel pengguna, akun bawaan ter-hash) ---
        Pengguna admin = auth.loginPengguna("admin", "admin123");
        cek("login admin berhasil dan berperan admin", admin != null && admin.isAdmin());
        Pengguna kasir = auth.loginPengguna("kasir", "kasir123");
        cek("login kasir berhasil dan berperan kasir", kasir != null && kasir.isKasir());
        cek("password salah ditolak", auth.loginPengguna("admin", "salah123") == null);
        cek("username tidak ada ditolak", auth.loginPengguna("tidakada", "admin123") == null);
        cek("password tersimpan ter-hash, bukan teks biasa",
                admin != null && !admin.getPasswordHash().contains("admin123")
                        && admin.getSalt() != null && !admin.getSalt().isBlank());

        // --- Kelola pengguna (aksi tombol admin) ---
        PenggunaDAO dao = new PenggunaDAO();
        dao.tambah("ujiuser", "uji12345", "Pengguna Uji", "kasir");
        cek("tambah pengguna lalu bisa login",
                auth.loginPengguna("ujiuser", "uji12345") != null);
        int idUji = dao.daftarSemua().stream()
                .filter(p -> p.getUsername().equals("ujiuser")).findFirst().orElseThrow().getId();
        dao.hapus(idUji);
        cek("hapus pengguna lalu tidak bisa login",
                auth.loginPengguna("ujiuser", "uji12345") == null);

        KlinikService service = new KlinikService();

        // --- Akun demo tampilan login asli tetap bisa masuk ---
        cek("login demo sari/dokter123", service.login("sari", "dokter123") != null);
        cek("login demo apoteker/apoteker123", service.login("apoteker", "apoteker123") != null);
        cek("login demo finance/finance123", service.login("finance", "finance123") != null);

        // --- CRUD obat ---
        Obat obat = service.tambahObatBaru("Obat Uji Otomatis", "tablet", 10000, 20, 5);
        cek("CRUD tambah obat", obat != null && obat.getStok() == 20);
        service.ubahObat(obat, "Obat Uji Otomatis", "tablet", 12000, 5);
        cek("CRUD ubah obat (harga)", obat.getHarga() == 12000);
        Obat obatHapus = service.tambahObatBaru("Obat Uji Dihapus", "tablet", 5000, 3, 1);
        service.hapusObat(obatHapus);
        cek("CRUD hapus obat", service.getDaftarObat().stream()
                .noneMatch(o -> o.getNama().equals("Obat Uji Dihapus")));

        // --- Alur kunjungan sampai transaksi ---
        Dokter dokter = null; Poli poli = null;
        for (Dokter d : service.getDaftarDokter()) {
            for (Poli p : Poli.values()) {
                if (service.getPoliBertugas(d, LocalDate.now()).contains(p)) {
                    dokter = d; poli = p; break;
                }
            }
            if (dokter != null) break;
        }
        cek("ada dokter bertugas hari ini", dokter != null);
        Kunjungan k = service.daftarPasien("Pasien Uji Otomatis", "3201234567890001",
                "081234567890", "Jl. Uji No. 1", "Demam", false, null, poli, dokter);
        cek("daftar pasien", k != null);
        service.panggilPasien(k, dokter);
        Resep resep = new Resep();
        resep.tambah(new ItemResep(obat, 2, "2x1 sesudah makan"));
        service.simpanPemeriksaan(k, new Pemeriksaan(170, 65, "120/80", "-", "-", "Demam", resep), dokter);
        int stokSebelumSerah = obat.getStok();
        service.serahkanObat(k, "Apoteker Uji");
        cek("serah obat mengurangi stok", obat.getStok() == stokSebelumSerah - 2);
        Pembayaran bayar = service.bayar(k, MetodeBayar.CASH, k.getTotalTagihan());
        cek("transaksi bayar berhasil", bayar != null && bayar.getKodeTransaksi() != null
                && k.getStatus() == Kunjungan.Status.SELESAI);

        // --- Ekspor laporan CSV dan PDF ---
        File csv = File.createTempFile("laporan-uji", ".csv");
        service.eksporLaporanCsv(LocalDate.now().minusDays(1), LocalDate.now(), csv);
        cek("ekspor CSV berisi transaksi", Files.readString(csv.toPath())
                .contains(bayar.getKodeTransaksi()));
        File pdf = File.createTempFile("laporan-uji", ".pdf");
        service.eksporLaporanPdf(LocalDate.now().minusDays(1), LocalDate.now(), pdf);
        byte[] isiPdf = Files.readAllBytes(pdf.toPath());
        cek("ekspor PDF valid", isiPdf.length > 500
                && new String(isiPdf, 0, 4).equals("%PDF"));

        // --- Void transaksi mengembalikan stok ---
        int stokSebelumVoid = obat.getStok();
        service.batalkanTransaksi(bayar.getKodeTransaksi());
        cek("void transaksi: status batal dan stok kembali",
                bayar.isBatal() && obat.getStok() == stokSebelumVoid + 2);

        System.out.println();
        System.out.println("HASIL UJI: " + lolos + " lolos, " + gagal + " gagal");
        return gagal;
    }
}
