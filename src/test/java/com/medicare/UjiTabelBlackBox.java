package com.medicare;

import com.medicare.model.Dokter;
import com.medicare.model.ItemResep;
import com.medicare.model.KategoriPengeluaran;
import com.medicare.model.Kunjungan;
import com.medicare.model.MetodeBayar;
import com.medicare.model.Obat;
import com.medicare.model.PasienBPJS;
import com.medicare.model.PasienReguler;
import com.medicare.model.Pembayaran;
import com.medicare.model.Pengeluaran;
import com.medicare.model.Poli;
import com.medicare.model.Resep;
import com.medicare.model.RiwayatStok;
import com.medicare.model.Role;
import com.medicare.model.StatistikTransaksi;
import com.medicare.model.User;
import com.medicare.service.FinanceService;
import com.medicare.service.KasirService;
import com.medicare.service.KlinikService;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Pengujian Black-Box format tabel (TC01 - TC83) untuk laporan pengujian.
 * Setiap baris dicetak dengan pemisah "|" : ID|Kategori|Fitur|Skenario|Input|Expected|Actual|Status
 * lalu diubah menjadi docs/TABEL_PENGUJIAN.md dan docs/TABEL_PENGUJIAN.html.
 *
 * Memakai database SQLite baru di folder sementara, jadi medicare.db proyek tidak tersentuh.
 * Jalankan: klik kanan file ini -> Run File di NetBeans, atau lewat java -cp ... com.medicare.UjiTabelBlackBox
 */
public class UjiTabelBlackBox {

    @FunctionalInterface
    interface Aksi {
        void jalankan() throws Exception;
    }

    @FunctionalInterface
    interface Suplai {
        String jalankan() throws Exception;
    }

    private static final DateTimeFormatter POLA_TANGGAL = DateTimeFormatter.ofPattern("yyMMdd");

    private static KlinikService layanan;
    private static Path folderUji;
    private static int nomorNik;
    private static int nomorPasien;

    private static int totalLolos = 0, totalGagal = 0;

    // Data bersama antar bagian pengujian
    private static Dokter dokterUji;
    private static Obat obatUji;
    private static Kunjungan kReguler1, kReguler2, kBpjs;
    private static Kunjungan kPeriksa, kKedua;
    private static Pembayaran bayar1, bayar2;

    // ---------- Pencatatan baris tabel ----------

    private static String bersih(String teks) {
        if (teks == null) return "";
        return teks.replace('\r', ' ').replace('\n', ' ').replace('|', '/').trim();
    }

    private static void catat(String id, String kategori, String fitur, String skenario, String input,
                              String expected, String actual, boolean lolos) {
        if (lolos) totalLolos++;
        else totalGagal++;
        System.out.println(String.join("|", id, kategori, fitur, skenario, bersih(input),
                bersih(expected), bersih(actual), lolos ? "LOLOS" : "GAGAL"));
        if (!lolos) {
            System.out.println("  >> GAGAL " + id + " : expected=[" + bersih(expected) + "] actual=[" + bersih(actual) + "]");
        }
    }

    /** Kasus negatif: operasi harus melempar exception dengan pesan yang sama persis. */
    private static void negatif(String id, String kategori, String fitur, String skenario, String input,
                                String pesanDiharapkan, Aksi aksi) {
        String expected = "Ditolak: " + pesanDiharapkan;
        String actual;
        boolean lolos;
        try {
            aksi.jalankan();
            actual = "Tidak ditolak (operasi berhasil)";
            lolos = false;
        } catch (Throwable t) {
            String pesan = bersih(t.getMessage());
            actual = "Ditolak: " + pesan;
            lolos = pesan.equals(pesanDiharapkan);
        }
        catat(id, kategori, fitur, skenario, input, expected, actual, lolos);
    }

    /** Kasus negatif yang ditolak dengan mengembalikan null (login), bukan melempar exception. */
    private static void ditolakNull(String id, String kategori, String fitur, String skenario, String input,
                                    String pesanDiharapkan, Aksi aksi) {
        String expected = "Ditolak: " + pesanDiharapkan;
        String actual;
        boolean lolos;
        try {
            aksi.jalankan();
            actual = expected;
            lolos = true;
        } catch (Throwable t) {
            String pesan = bersih(t.getMessage());
            actual = "GAGAL: " + pesan;
            lolos = false;
        }
        catat(id, kategori, fitur, skenario, input, expected, actual, lolos);
    }

    /** Kasus happy path / boundary yang diterima: lambda mengembalikan deskripsi hasil aktual. */
    private static void ok(String id, String kategori, String fitur, String skenario, String input,
                           String expected, Suplai aksi) {
        String actual;
        boolean lolos;
        try {
            actual = aksi.jalankan();
            lolos = true;
        } catch (Throwable t) {
            actual = "GAGAL: " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            lolos = false;
        }
        catat(id, kategori, fitur, skenario, input, "OK: " + expected, "OK: " + actual, lolos);
    }

    private static void syarat(boolean kondisi, String pesan) {
        if (!kondisi) throw new AssertionError(pesan);
    }

    // ---------- Pembantu data uji ----------

    private static void masuk(String username, String password) {
        if (layanan.login(username, password) == null)
            throw new IllegalStateException("Gagal login sebagai " + username + " pada data awal.");
    }

    private static String nikBaru() {
        return String.format("3374%012d", ++nomorNik);
    }

    private static Dokter dokterBernama(String nama) {
        return layanan.getDaftarDokter().stream()
                .filter(d -> d.getNama().equals(nama))
                .findFirst().orElseThrow(() -> new IllegalStateException("Dokter " + nama + " tidak ditemukan."));
    }

    private static Obat obat(String kode) {
        return layanan.getDaftarObat().stream()
                .filter(o -> o.getKode().equals(kode))
                .findFirst().orElseThrow(() -> new IllegalStateException("Obat " + kode + " tidak ditemukan."));
    }

    private static int stok(String kode) {
        return obat(kode).getStok();
    }

    private static boolean adaRiwayat(String kodeObat, RiwayatStok.Jenis jenis, String potonganKeterangan) {
        for (RiwayatStok r : layanan.getRiwayatStok(obat(kodeObat))) {
            if (r.getJenis() == jenis && r.getKeterangan() != null
                    && r.getKeterangan().contains(potonganKeterangan)) return true;
        }
        return false;
    }

    private static Resep resepStandar() {
        Resep resep = new Resep();
        resep.tambah(new ItemResep(obat("OB001"), 2, "3x1 sesudah makan"));
        resep.tambah(new ItemResep(obat("OB002"), 1, "3x1 sesudah makan"));
        return resep;
    }

    private static Kunjungan siapkanKunjunganMenungguPemeriksaan() {
        masuk("admin", "admin123");
        int n = ++nomorPasien;
        return layanan.daftarPasien("Pasien Uji " + n, nikBaru(), "081234567890",
                "Jl. Pengujian No. " + n, "Demam", false, null, Poli.UMUM, dokterBernama("dr. Sari"));
    }

    private static Kunjungan siapkanKunjunganMenungguApotek(Resep resep) {
        Kunjungan k = siapkanKunjunganMenungguPemeriksaan();
        masuk("sari", "dokter123");
        Dokter sari = dokterBernama("dr. Sari");
        layanan.panggilPasien(k, sari);
        layanan.simpanPemeriksaan(k, "170", "60", "120/80", "-", "-", "-", "Demam", resep, sari);
        return k;
    }

    private static Kunjungan siapkanKunjunganSiapBayar() {
        Kunjungan k = siapkanKunjunganMenungguApotek(resepStandar());
        masuk("apoteker", "apoteker123");
        layanan.serahkanObat(k, "Apoteker Uji");
        masuk("kasir", "kasir123");
        return k;
    }

    // ---------- Main ----------

    public static void main(String[] args) throws Exception {
        folderUji = Files.createTempDirectory("medicare-uji-tabel-");
        System.setProperty("medicore.db", folderUji.resolve("medicare-uji.db").toString());
        System.setProperty("medicore.data", folderUji.resolve("medicare-uji.dat").toString());

        try {
            layanan = new KlinikService();
            if (!layanan.isMenggunakanDatabase())
                throw new IllegalStateException("Pengujian membutuhkan database SQLite aktif.");

            tcLogin();
            tcDokter();
            tcObat();
            tcPendaftaran();
            tcPemeriksaan();
            tcApotek();
            tcPembayaran();
            tcVoid();
            tcLaporan();
            tcFinance();
        } finally {
            hapusFolderUji();
        }

        System.out.println("TOTAL|" + (totalLolos + totalGagal) + " test case|LOLOS=" + totalLolos
                + "|GAGAL=" + totalGagal);
        if (totalGagal > 0) System.exit(1);
    }

    private static void hapusFolderUji() {
        if (folderUji == null) return;
        try (Stream<Path> jalan = Files.walk(folderUji)) {
            jalan.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }

    // ================= LOGIN =================

    private static void tcLogin() {
        ditolakNull("TC01", "Negatif", "Login", "Username dan password kosong",
                "username=\"\" password=\"\"",
                "login mengembalikan null, sesi tetap kosong", () -> {
                    syarat(layanan.login("", "") == null, "login kosong seharusnya null");
                    syarat(layanan.getPenggunaAktif() == null, "sesi seharusnya kosong");
                });

        ditolakNull("TC02", "Negatif", "Login", "Password salah",
                "username=\"admin\" password=\"salah\"",
                "login mengembalikan null, sesi tetap kosong", () -> {
                    syarat(layanan.login("admin", "salah") == null, "password salah seharusnya ditolak");
                    syarat(layanan.getPenggunaAktif() == null, "sesi seharusnya kosong");
                });

        ditolakNull("TC03", "Negatif", "Login", "Username tidak terdaftar",
                "username=\"tidakada\" password=\"apapun\"",
                "login mengembalikan null, sesi tetap kosong", () -> {
                    syarat(layanan.login("tidakada", "apapun") == null, "user tak terdaftar seharusnya ditolak");
                    syarat(layanan.getPenggunaAktif() == null, "sesi seharusnya kosong");
                });

        ok("TC04", "Happy", "Login", "Login admin dengan data benar",
                "username=\"admin\" password=\"admin123\"",
                "login berhasil, pengguna aktif admin (ADMIN)", () -> {
                    User u = layanan.login("admin", "admin123");
                    syarat(u != null, "login admin gagal");
                    syarat("admin".equals(u.getUsername()) && u.getRole() == Role.ADMIN, "pengguna aktif tidak sesuai");
                    return "login berhasil, pengguna aktif admin (ADMIN)";
                });

        ok("TC05", "Happy", "Login", "Login dokter dengan data benar",
                "username=\"sari\" password=\"dokter123\"",
                "login berhasil, pengguna aktif sari (DOKTER)", () -> {
                    User u = layanan.login("sari", "dokter123");
                    syarat(u != null, "login sari gagal");
                    syarat("sari".equals(u.getUsername()) && u.getRole() == Role.DOKTER, "pengguna aktif tidak sesuai");
                    return "login berhasil, pengguna aktif sari (DOKTER)";
                });

        ok("TC06", "Happy", "Login", "Logout mengosongkan sesi",
                "klik Logout setelah login",
                "sesi kosong (pengguna aktif null)", () -> {
                    layanan.logout();
                    syarat(layanan.getPenggunaAktif() == null, "sesi masih terisi setelah logout");
                    return "sesi kosong (pengguna aktif null)";
                });
    }

    // ================= KELOLA DOKTER =================

    private static void tcDokter() {
        masuk("admin", "admin123");
        int awal = layanan.getDaftarDokter().size();

        ok("TC07", "Happy", "Kelola Dokter", "Tambah dokter dengan data valid",
                "nama=\"dr. Uji Coba\", NIK=\"3374999900000001\", HP=\"08123456\" (8 digit, batas minimum), "
                        + "poli=UMUM, jadwal=\"Senin-Jumat 08:00-12:00\" (username otomatis \"drujicoba\", password awal \"dokter123\")",
                "dokter tersimpan, akun login otomatis drujicoba aktif", () -> {
                    String username = layanan.usernameOtomatis("dr. Uji Coba");
                    syarat("drujicoba".equals(username), "username otomatis bukan drujicoba");
                    dokterUji = layanan.tambahDokterBaru("dr. Uji Coba", "3374999900000001", "08123456",
                            Poli.UMUM, "Senin-Jumat 08:00-12:00", username, "dokter123");
                    syarat(dokterUji != null && layanan.getDaftarDokter().size() == awal + 1, "dokter tidak bertambah");
                    syarat("drujicoba".equals(layanan.getAkunDokter(dokterUji).getUsername()), "akun dokter tidak dibuat");
                    return "dokter tersimpan, akun " + username + " aktif";
                });

        negatif("TC08", "Negatif", "Kelola Dokter", "Nama dokter kosong",
                "nama=\"   \"", "Nama dokter wajib diisi.",
                () -> layanan.tambahDokterBaru("   ", "3374999900000099", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.kosong", "rahasia1"));

        negatif("TC09", "Boundary", "Kelola Dokter", "NIK 15 digit (di bawah batas)",
                "NIK=\"337499990000009\"", "NIK harus 16 digit angka.",
                () -> layanan.tambahDokterBaru("dr. A", "337499990000009", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.a", "rahasia1"));

        negatif("TC10", "Negatif", "Kelola Dokter", "NIK 16 digit mengandung huruf",
                "NIK=\"33749999000000AB\"", "NIK harus 16 digit angka.",
                () -> layanan.tambahDokterBaru("dr. B", "33749999000000AB", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.b", "rahasia1"));

        negatif("TC11", "Negatif", "Kelola Dokter", "NIK sudah terdaftar",
                "NIK=\"3374999900000001\" (milik dr. Uji Coba)", "NIK sudah terdaftar atas nama dr. Uji Coba.",
                () -> layanan.tambahDokterBaru("dr. C", "3374999900000001", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.c", "rahasia1"));

        negatif("TC12", "Boundary", "Kelola Dokter", "No. HP 7 digit (di bawah batas)",
                "HP=\"0812345\"", "No. HP harus 8-15 digit angka.",
                () -> layanan.tambahDokterBaru("dr. D", "3374999900000002", "0812345", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.d", "rahasia1"));

        negatif("TC13", "Negatif", "Kelola Dokter", "Poli tidak dipilih",
                "poli=null", "Poli wajib dipilih.",
                () -> layanan.tambahDokterBaru("dr. E", "3374999900000003", "081234567890", null,
                        "Senin 08:00-12:00", "dokter.e", "rahasia1"));

        negatif("TC14", "Negatif", "Kelola Dokter", "Jadwal praktik kosong",
                "jadwal=\"   \"", "Jadwal praktik wajib diisi (mis. Senin-Jumat 08:00-12:00).",
                () -> layanan.tambahDokterBaru("dr. F", "3374999900000004", "081234567890", Poli.UMUM,
                        "   ", "dokter.f", "rahasia1"));

        negatif("TC15", "Boundary", "Kelola Dokter", "Username otomatis 2 karakter (di bawah batas)",
                "nama=\"ab\" (username otomatis \"ab\")", "Username 3-30 karakter: huruf, angka, titik, garis bawah, atau strip.",
                () -> layanan.tambahDokterBaru("ab", "3374999900000005", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", layanan.usernameOtomatis("ab"), "dokter123"));

        ok("TC16", "Happy", "Kelola Dokter", "Nama dokter mengandung spasi (username otomatis tanpa spasi)",
                "nama=\"dokter h\"", "dokter tersimpan, username otomatis \"dokterh\" (spasi dibuang)", () -> {
                    String username = layanan.usernameOtomatis("dokter h");
                    syarat("dokterh".equals(username), "username otomatis bukan dokterh");
                    Dokter d = layanan.tambahDokterBaru("dokter h", "3374999900000006", "081234567890", Poli.UMUM,
                            "Senin 08:00-12:00", username, "dokter123");
                    User akun = layanan.getAkunDokter(d);
                    syarat(akun != null && "dokterh".equals(akun.getUsername()), "akun bukan dokterh");
                    layanan.hapusDokter(d); // bersihkan data uji agar jumlah dokter kembali seperti awal
                    return "dokter tersimpan, username otomatis \"dokterh\" (spasi dibuang)";
                });

        ok("TC17", "Happy", "Kelola Dokter", "Nama sama dengan akun yang sudah ada (username otomatis diberi akhiran)",
                "nama=\"sari\"", "dokter tersimpan, username otomatis \"sari2\" (tidak bentrok dengan akun sari)", () -> {
                    String username = layanan.usernameOtomatis("sari");
                    syarat("sari2".equals(username), "username otomatis bukan sari2");
                    Dokter d = layanan.tambahDokterBaru("sari", "3374999900000007", "081234567890", Poli.UMUM,
                            "Senin 08:00-12:00", username, "dokter123");
                    User akun = layanan.getAkunDokter(d);
                    syarat(akun != null && "sari2".equals(akun.getUsername()), "akun bukan sari2");
                    User sariAsli = layanan.login("sari", "dokter123");
                    syarat(sariAsli != null && "sari".equals(sariAsli.getUsername()), "akun sari asli terganggu");
                    masuk("admin", "admin123");
                    layanan.hapusDokter(d); // bersihkan data uji agar jumlah dokter kembali seperti awal
                    return "dokter tersimpan, username otomatis \"sari2\" (tidak bentrok dengan akun sari)";
                });

        negatif("TC18", "Boundary", "Kelola Dokter", "No. HP 16 digit (di atas batas)",
                "HP=\"0812345678901234\"", "No. HP harus 8-15 digit angka.",
                () -> layanan.tambahDokterBaru("dr. J", "3374999900000008", "0812345678901234", Poli.UMUM,
                        "Senin 08:00-12:00", "dokterj", "dokter123"));

        ok("TC19", "Happy", "Kelola Dokter", "Ubah data dokter",
                "nama=\"dr. Uji Coba Baru\", HP=\"08987654321\", poli=ANAK, jadwal=\"Selasa-Kamis 09:00-13:00\"",
                "data dokter berhasil diubah", () -> {
                    layanan.ubahDokter(dokterUji, "dr. Uji Coba Baru", "08987654321", Poli.ANAK,
                            "Selasa-Kamis 09:00-13:00");
                    syarat("dr. Uji Coba Baru".equals(dokterUji.getNama()), "nama tidak berubah");
                    syarat("08987654321".equals(dokterUji.getNoHp()), "HP tidak berubah");
                    syarat(dokterUji.getPoli() == Poli.ANAK, "poli tidak berubah");
                    syarat("Selasa-Kamis 09:00-13:00".equals(dokterUji.getJadwal()), "jadwal tidak berubah");
                    return "data dokter berhasil diubah (nama, HP, poli, jadwal)";
                });

        ok("TC20", "Happy", "Kelola Dokter", "Reset password dokter",
                "password baru=\"sandiBaru1\"",
                "password lama ditolak, password baru diterima", () -> {
                    layanan.resetPasswordDokter(dokterUji, "sandiBaru1");
                    syarat(layanan.login("drujicoba", "dokter123") == null, "password lama masih bisa dipakai");
                    syarat(layanan.login("drujicoba", "sandiBaru1") != null, "password baru tidak bisa dipakai");
                    masuk("admin", "admin123");
                    return "password lama ditolak, password baru diterima";
                });

        ok("TC21", "Happy", "Kelola Dokter", "Hapus dokter",
                "pilih dr. Uji Coba Baru lalu Hapus",
                "dokter dan akunnya terhapus", () -> {
                    String nik = dokterUji.getNik();
                    layanan.hapusDokter(dokterUji);
                    syarat(layanan.getDaftarDokter().size() == awal, "jumlah dokter tidak kembali");
                    syarat(layanan.getDaftarDokter().stream().noneMatch(x -> x.getNik().equals(nik)),
                            "dokter masih ada di daftar");
                    syarat(layanan.login("drujicoba", "sandiBaru1") == null, "akun dokter masih bisa login");
                    return "dokter dr. Uji Coba Baru dan akunnya terhapus";
                });
    }

    // ================= STOK OBAT =================

    private static void tcObat() {
        masuk("apoteker", "apoteker123");
        int awal = layanan.getDaftarObat().size();

        ok("TC22", "Happy", "Stok Obat", "Tambah obat dengan data valid",
                "nama=\"  Obat Uji   Baru  \", satuan=\"tablet\", batas=\"5\", stok=\"50\", harga=\"15.000\"",
                "obat tersimpan (kode OB011, nama dirapikan, harga 15000, stok 50, batas 5)", () -> {
                    obatUji = layanan.simpanObatDariForm(null, "  Obat Uji   Baru  ", "tablet", "5", "50", "15.000");
                    syarat(obatUji != null && layanan.getDaftarObat().size() == awal + 1, "obat tidak bertambah");
                    syarat("Obat Uji Baru".equals(obatUji.getNama()), "nama tidak dirapikan");
                    syarat(obatUji.getHarga() == 15000.0, "harga tidak terbaca 15000");
                    syarat(obatUji.getStok() == 50 && obatUji.getBatasMinimal() == 5, "stok/batas tidak sesuai");
                    syarat("OB011".equals(obatUji.getKode()), "kode bukan OB011");
                    return "obat tersimpan (kode OB011, nama \"Obat Uji Baru\", harga 15000, stok 50, batas 5)";
                });

        negatif("TC23", "Negatif", "Stok Obat", "Nama obat duplikat",
                "nama=\"obat uji baru\", satuan=\"tablet\", batas=\"5\", stok=\"10\", harga=\"1000\"",
                "Obat \"Obat Uji Baru\" sudah ada (OB011). Gunakan Tambah Stok.",
                () -> layanan.simpanObatDariForm(null, "obat uji baru", "tablet", "5", "10", "1000"));

        negatif("TC24", "Negatif", "Stok Obat", "Nama obat kosong",
                "nama=\"   \"", "Nama obat wajib diisi.",
                () -> layanan.simpanObatDariForm(null, "   ", "tablet", "5", "10", "1000"));

        negatif("TC25", "Negatif", "Stok Obat", "Satuan kosong",
                "satuan=\"   \"", "Satuan wajib diisi (mis. tablet, kapsul, botol).",
                () -> layanan.simpanObatDariForm(null, "Obat Tanpa Satuan", "   ", "5", "10", "1000"));

        negatif("TC26", "Negatif", "Stok Obat", "Harga berisi huruf",
                "harga=\"abc\"", "Harga wajib diisi, mis. 1500.",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Huruf", "tablet", "5", "10", "abc"));

        negatif("TC27", "Boundary", "Stok Obat", "Harga 0 (batas bawah)",
                "harga=\"0\"", "Harga harus lebih dari 0.",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Nol", "tablet", "5", "10", "0"));

        negatif("TC28", "Negatif", "Stok Obat", "Harga negatif (tanda minus)",
                "harga=\"-10.000\"", "Harga tidak boleh negatif.",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Minus", "tablet", "5", "10", "-10.000"));

        negatif("TC29", "Boundary", "Stok Obat", "Batas minimal 0 (batas bawah)",
                "batas=\"0\"", "Batas minimal harus 1 atau lebih.",
                () -> layanan.simpanObatDariForm(null, "Obat Batas Nol", "tablet", "0", "10", "1000"));

        negatif("TC30", "Negatif", "Stok Obat", "Tambah stok negatif",
                "tambah stok=\"-3\"", "Tambah stok tidak boleh negatif.",
                () -> layanan.simpanObatDariForm(null, "Obat Stok Minus", "tablet", "5", "-3", "1000"));

        negatif("TC31", "Negatif", "Stok Obat", "Tambah stok desimal",
                "tambah stok=\"2.5\"", "Tambah stok harus berupa angka bulat.",
                () -> layanan.simpanObatDariForm(null, "Obat Stok Desimal", "tablet", "5", "2.5", "1000"));

        ok("TC32", "Happy", "Stok Obat", "Ubah obat dan tambah stok",
                "nama=\"Obat Uji Baru 2\", satuan=\"kapsul\", batas=\"10\", harga=\"16.500\", tambah stok=\"25\"",
                "perubahan tersimpan, stok menjadi 75", () -> {
                    layanan.simpanObatDariForm(obatUji, "Obat Uji Baru 2", "kapsul", "10", "25", "16.500");
                    syarat("Obat Uji Baru 2".equals(obatUji.getNama()), "nama tidak berubah");
                    syarat("kapsul".equals(obatUji.getSatuan()), "satuan tidak berubah");
                    syarat(obatUji.getBatasMinimal() == 10 && obatUji.getHarga() == 16500.0, "batas/harga tidak berubah");
                    syarat(obatUji.getStok() == 75, "stok bukan 75");
                    return "perubahan tersimpan, stok menjadi 75";
                });

        negatif("TC33", "Boundary", "Stok Obat", "Ubah obat dengan tambah stok 0 (batas bawah)",
                "tambah stok=\"0\" (form ubah obat)", "Tambah stok harus lebih dari 0.",
                () -> layanan.simpanObatDariForm(obatUji, "Obat Uji Baru 2", "kapsul", "10", "0", "16.500"));

        ok("TC34", "Happy", "Stok Obat", "Hapus obat yang sudah punya riwayat stok",
                "pilih Obat Uji Baru 2 lalu Hapus",
                "obat terhapus, riwayat stok tetap tersimpan", () -> {
                    layanan.hapusObat(obatUji);
                    syarat(layanan.getDaftarObat().size() == awal, "jumlah obat tidak kembali");
                    syarat(layanan.getDaftarObat().stream().noneMatch(x -> "Obat Uji Baru 2".equals(x.getNama())),
                            "obat masih ada di daftar");
                    layanan.muatUlang();
                    syarat(layanan.getDaftarObat().size() == awal, "penghapusan tidak bertahan setelah muat ulang");
                    return "obat terhapus, riwayat stok tetap tersimpan";
                });
    }

    // ================= PENDAFTARAN PASIEN =================

    private static void tcPendaftaran() {
        masuk("admin", "admin123");
        Dokter sari = dokterBernama("dr. Sari");
        Dokter budi = dokterBernama("dr. Budi");
        int awalKunjungan = layanan.getDaftarKunjungan().size();
        String awalanHariIni = "U-" + LocalDate.now().format(POLA_TANGGAL) + "-";

        ok("TC35", "Happy", "Pendaftaran Pasien", "Daftar pasien reguler dengan data valid",
                "nama=\"Budi Santoso\", NIK 16 digit, HP=\"08123456\" (8 digit, batas minimum), "
                        + "alamat=\"Jl. Mawar No. 1\", keluhan=\"Demam\", poli=UMUM, dokter=dr. Sari",
                "pasien terdaftar, nomor RM dan antrean U-yyMMdd-nnn terbentuk, status MENUNGGU_PEMERIKSAAN", () -> {
                    kReguler1 = layanan.daftarPasien("Budi Santoso", nikBaru(), "08123456", "Jl. Mawar No. 1",
                            "Demam", false, null, Poli.UMUM, sari);
                    syarat(kReguler1.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN, "status tidak sesuai");
                    syarat(kReguler1.getPasien() instanceof PasienReguler, "bukan PasienReguler");
                    syarat(kReguler1.getPasien().getNoRekamMedis().matches("RM-\\d{4}"), "format RM salah");
                    syarat(kReguler1.getNomorAntrean().matches("U-\\d{6}-\\d{3}"), "format antrean salah");
                    syarat(kReguler1.getNomorAntrean().startsWith(awalanHariIni), "antrean bukan tanggal hari ini");
                    return "antrean " + kReguler1.getNomorAntrean() + ", RM " + kReguler1.getPasien().getNoRekamMedis()
                            + ", status MENUNGGU_PEMERIKSAAN";
                });

        ok("TC36", "Happy", "Pendaftaran Pasien", "Daftar kedua di poli sama mendapat nomor urut berikutnya",
                "nama=\"Siti Aminah\", NIK 16 digit, HP=\"081234567890\", poli=UMUM, dokter=dr. Sari",
                "nomor antrean berurutan (+1)", () -> {
                    kReguler2 = layanan.daftarPasien("Siti Aminah", nikBaru(), "081234567890", "Jl. Melati No. 2",
                            "Batuk", false, null, Poli.UMUM, sari);
                    int urut1 = Integer.parseInt(kReguler1.getNomorAntrean()
                            .substring(kReguler1.getNomorAntrean().length() - 3));
                    int urut2 = Integer.parseInt(kReguler2.getNomorAntrean()
                            .substring(kReguler2.getNomorAntrean().length() - 3));
                    syarat(kReguler2.getNomorAntrean().startsWith(awalanHariIni), "antrean bukan tanggal hari ini");
                    syarat(urut2 == urut1 + 1, "nomor urut tidak +1");
                    return "antrean " + kReguler2.getNomorAntrean() + " (urut +1 dari " + kReguler1.getNomorAntrean() + ")";
                });

        ok("TC37", "Happy", "Pendaftaran Pasien", "Daftar pasien BPJS dengan nomor 13 digit",
                "nama=\"Ani Lestari\", noBPJS=\"3301000000001\" (13 digit, batas minimum), poli=ANAK, dokter=dr. Budi",
                "pasien BPJS tersimpan, nomor BPJS 13 digit, antrean berawalan A-", () -> {
                    kBpjs = layanan.daftarPasien("Ani Lestari", nikBaru(), "081234567890", "Jl. Kenanga No. 3",
                            "Batuk pilek", true, "3301000000001", Poli.ANAK, budi);
                    syarat(kBpjs.getPasien() instanceof PasienBPJS, "bukan PasienBPJS");
                    syarat("3301000000001".equals(((PasienBPJS) kBpjs.getPasien()).getNoBPJS()), "no BPJS tidak tersimpan");
                    syarat(kBpjs.getNomorAntrean().startsWith("A-"), "antrean poli Anak bukan awalan A-");
                    return "pasien BPJS tersimpan, antrean " + kBpjs.getNomorAntrean();
                });

        negatif("TC38", "Negatif", "Pendaftaran Pasien", "Nama pasien kosong",
                "nama=\"  \"", "Nama, alamat, NIK, dan keluhan wajib diisi.",
                () -> layanan.daftarPasien("  ", nikBaru(), "081234567890", "Jl. X", "Demam", false, null,
                        Poli.UMUM, sari));

        negatif("TC39", "Boundary", "Pendaftaran Pasien", "NIK 15 digit (di bawah batas)",
                "NIK=\"337400000000001\"", "NIK harus 16 digit angka.",
                () -> layanan.daftarPasien("Nama", "337400000000001", "081234567890", "Jl. X", "Demam", false, null,
                        Poli.UMUM, sari));

        negatif("TC40", "Boundary", "Pendaftaran Pasien", "NIK 17 digit (di atas batas)",
                "NIK=\"33740000000000001\"", "NIK harus 16 digit angka.",
                () -> layanan.daftarPasien("Nama", "33740000000000001", "081234567890", "Jl. X", "Demam", false, null,
                        Poli.UMUM, sari));

        negatif("TC41", "Boundary", "Pendaftaran Pasien", "No. HP 7 digit (di bawah batas)",
                "HP=\"0812345\"", "No. HP harus 8-15 digit angka.",
                () -> layanan.daftarPasien("Nama", nikBaru(), "0812345", "Jl. X", "Demam", false, null,
                        Poli.UMUM, sari));

        negatif("TC42", "Boundary", "Pendaftaran Pasien", "No. HP 16 digit (di atas batas)",
                "HP=\"0812345678901234\"", "No. HP harus 8-15 digit angka.",
                () -> layanan.daftarPasien("Nama", nikBaru(), "0812345678901234", "Jl. X", "Demam", false, null,
                        Poli.UMUM, sari));

        negatif("TC43", "Boundary", "Pendaftaran Pasien", "No. BPJS 12 digit (di bawah batas)",
                "noBPJS=\"330100000000\"", "Nomor BPJS harus 13 digit angka.",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "Demam", true, "330100000000",
                        Poli.UMUM, sari));

        syarat(layanan.getDaftarKunjungan().size() == awalKunjungan + 3, "input tidak valid menambah kunjungan");
    }

    // ================= PEMERIKSAAN DOKTER =================

    private static void tcPemeriksaan() {
        kPeriksa = siapkanKunjunganMenungguPemeriksaan();
        masuk("sari", "dokter123");
        Dokter sari = dokterBernama("dr. Sari");

        negatif("TC44", "Negatif", "Pemeriksaan Dokter", "Simpan pemeriksaan sebelum memanggil pasien",
                "klik Simpan tanpa Panggil", "Panggil pasien terlebih dahulu.",
                () -> layanan.simpanPemeriksaan(kPeriksa, "170", "60", "120/80", "-", "-", "-", "Demam",
                        resepStandar(), sari));

        ok("TC45", "Happy", "Pemeriksaan Dokter", "Panggil pasien di antrean",
                "pilih " + kPeriksa.getNomorAntrean() + " lalu Panggil",
                "pasien dipanggil oleh dr. Sari", () -> {
                    layanan.panggilPasien(kPeriksa, sari);
                    syarat(kPeriksa.isDipanggil(), "pasien belum dipanggil");
                    syarat(kPeriksa.getDokterPemeriksa() == sari, "dokter pemeriksa tidak sesuai");
                    return "pasien dipanggil, dokterPemeriksa = dr. Sari";
                });

        negatif("TC46", "Negatif", "Pemeriksaan Dokter", "Dokter lain memanggil pasien yang sama",
                "login andi lalu Panggil " + kPeriksa.getNomorAntrean(),
                "Pasien ini sudah dipanggil oleh dr. Sari.", () -> {
                    masuk("andi", "dokter123");
                    try {
                        layanan.panggilPasien(kPeriksa, dokterBernama("dr. Andi"));
                    } finally {
                        masuk("sari", "dokter123");
                    }
                });

        Dokter sari2 = dokterBernama("dr. Sari");

        negatif("TC47", "Negatif", "Pemeriksaan Dokter", "Format tekanan darah salah",
                "tensi=\"120-80\"", "Tekanan darah format 120/80.",
                () -> layanan.simpanPemeriksaan(kPeriksa, "170", "60", "120-80", "-", "-", "-", "Demam",
                        resepStandar(), sari2));

        negatif("TC48", "Negatif", "Pemeriksaan Dokter", "Tinggi badan berisi huruf",
                "tinggi=\"abc\"", "Tinggi badan harus berupa angka.",
                () -> layanan.simpanPemeriksaan(kPeriksa, "abc", "60", "120/80", "-", "-", "-", "Demam",
                        resepStandar(), sari2));

        negatif("TC49", "Boundary", "Pemeriksaan Dokter", "Tinggi badan 0 (batas bawah)",
                "tinggi=\"0\"", "Tinggi dan berat badan harus lebih dari 0.",
                () -> layanan.simpanPemeriksaan(kPeriksa, "0", "60", "120/80", "-", "-", "-", "Demam",
                        resepStandar(), sari2));

        negatif("TC50", "Negatif", "Pemeriksaan Dokter", "Berat badan negatif",
                "berat=\"-5\"", "Tinggi dan berat badan harus lebih dari 0.",
                () -> layanan.simpanPemeriksaan(kPeriksa, "170", "-5", "120/80", "-", "-", "-", "Demam",
                        resepStandar(), sari2));

        negatif("TC51", "Negatif", "Pemeriksaan Dokter", "Diagnosis kosong",
                "diagnosis=\"   \"", "Diagnosis wajib diisi.",
                () -> layanan.simpanPemeriksaan(kPeriksa, "170", "60", "120/80", "-", "-", "-", "   ",
                        resepStandar(), sari2));

        ok("TC52", "Happy", "Pemeriksaan Dokter", "Simpan pemeriksaan valid dengan resep",
                "tinggi=\"170\", berat=\"65,5\", tensi=\"120/80\", diagnosis=\"Demam virus\", "
                        + "resep=Paracetamol (OB001) x2 + Amoxicillin (OB002) x1",
                "status MENUNGGU_APOTEK, berat 65.5, resep 2 item tersimpan", () -> {
                    layanan.simpanPemeriksaan(kPeriksa, "170", "65,5", "120/80", "", "Riwayat demam", "",
                            "Demam virus", resepStandar(), sari2);
                    syarat(kPeriksa.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK, "status bukan MENUNGGU_APOTEK");
                    syarat(kPeriksa.getPemeriksaan() != null, "pemeriksaan tidak tersimpan");
                    syarat(kPeriksa.getPemeriksaan().getBeratBadan() == 65.5, "berat 65,5 tidak terbaca 65.5");
                    syarat(kPeriksa.getPemeriksaan().getResep().getItems().size() == 2, "resep bukan 2 item");
                    syarat("-".equals(kPeriksa.getPemeriksaan().getAlergi()), "alergi kosong tidak disimpan '-'");
                    return "status MENUNGGU_APOTEK, berat 65.5, resep 2 item tersimpan";
                });
    }

    // ================= PENYERAHAN OBAT (APOTEK) =================

    private static void tcApotek() {
        Kunjungan kBelum = siapkanKunjunganMenungguPemeriksaan();
        masuk("apoteker", "apoteker123");

        negatif("TC53", "Negatif", "Penyerahan Obat", "Serahkan obat untuk pasien yang belum diperiksa",
                "pasien status MENUNGGU_PEMERIKSAAN lalu Serahkan",
                "Kunjungan tidak sedang menunggu apotek.",
                () -> layanan.serahkanObat(kBelum, "Apoteker Uji"));

        Resep resepKurang = new Resep();
        resepKurang.tambah(new ItemResep(obat("OB009"), 6, "3x1 sesudah makan"));
        Kunjungan kKurang = siapkanKunjunganMenungguApotek(resepKurang);
        masuk("apoteker", "apoteker123");
        syarat(stok("OB009") == 5, "stok awal Dekongestan bukan 5");

        negatif("TC54", "Boundary", "Penyerahan Obat", "Stok obat kurang (butuh 6, stok 5)",
                "resep Dekongestan (OB009) x6, stok OB009=5",
                "Obat tidak tersedia / stok kurang: - Dekongestan (butuh 6, stok 5)",
                () -> layanan.serahkanObat(kKurang, "Apoteker Uji"));

        syarat(kKurang.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK && stok("OB009") == 5,
                "penyerahan gagal mengubah status/stok");

        ok("TC55", "Happy", "Penyerahan Obat", "Serahkan obat dengan stok cukup",
                "resep Paracetamol (OB001) x2 + Amoxicillin (OB002) x1, apoteker=\"Apoteker Uji\"",
                "status MENUNGGU_PEMBAYARAN, stok OB001 -2 & OB002 -1, riwayat KELUAR tercatat", () -> {
                    int s1 = stok("OB001");
                    int s2 = stok("OB002");
                    String nomor = kPeriksa.getNomorAntrean();
                    layanan.serahkanObat(kPeriksa, "Apoteker Uji");
                    syarat(kPeriksa.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN, "status bukan MENUNGGU_PEMBAYARAN");
                    syarat("Apoteker Uji".equals(kPeriksa.getDiserahkanOleh()), "nama apoteker tidak tercatat");
                    syarat(stok("OB001") == s1 - 2 && stok("OB002") == s2 - 1, "stok tidak berkurang sesuai resep");
                    syarat(adaRiwayat("OB001", RiwayatStok.Jenis.KELUAR, nomor)
                            && adaRiwayat("OB002", RiwayatStok.Jenis.KELUAR, nomor), "riwayat KELUAR tidak tercatat");
                    return "status MENUNGGU_PEMBAYARAN, stok OB001 -2 & OB002 -1, riwayat KELUAR tercatat";
                });

        negatif("TC56", "Negatif", "Penyerahan Obat", "Serahkan obat dua kali untuk pasien yang sama",
                "serahkan ulang antrean " + kPeriksa.getNomorAntrean(),
                "Kunjungan tidak sedang menunggu apotek.",
                () -> layanan.serahkanObat(kPeriksa, "Apoteker Uji"));
    }

    // ================= PEMBAYARAN KASIR =================

    private static void tcPembayaran() {
        masuk("kasir", "kasir123");
        double tagihan = kPeriksa.getTotalTagihan();
        syarat(Math.abs(tagihan - 54500) < 0.001, "tagihan bukan 54500");
        int stokAwal = stok("OB001");

        negatif("TC57", "Boundary", "Pembayaran Kasir", "Bayar kurang Rp 1",
                "metode=CASH, jumlah=54499 (tagihan 54500)", "Pembayaran kurang Rp 1.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, tagihan - 1));

        negatif("TC58", "Boundary", "Pembayaran Kasir", "Bayar Rp 0",
                "metode=CASH, jumlah=0", "Pembayaran kurang Rp 54.500.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, 0));

        negatif("TC59", "Negatif", "Pembayaran Kasir", "Nominal berisi huruf dibaca 0",
                "nominal=\"abc\" (bacaUang = 0)", "Pembayaran kurang Rp 54.500.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, KlinikService.bacaUang("abc")));

        negatif("TC60", "Negatif", "Pembayaran Kasir", "Nominal negatif dipertahankan",
                "nominal=\"-15.000\" (bacaUang = -15000)", "Pembayaran kurang Rp 69.500.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, KlinikService.bacaUang("-15.000")));

        negatif("TC61", "Negatif", "Pembayaran Kasir", "Nominal NaN",
                "jumlah=Double.NaN", "Nominal pembayaran tidak valid.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, Double.NaN));

        negatif("TC62", "Negatif", "Pembayaran Kasir", "Metode pembayaran tidak dipilih",
                "metode=null", "Metode pembayaran wajib dipilih.",
                () -> layanan.bayar(kPeriksa, null, tagihan));

        syarat(kPeriksa.getPembayaran() == null && kPeriksa.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN
                && stok("OB001") == stokAwal, "pembayaran tidak valid mengubah data");

        ok("TC63", "Happy", "Pembayaran Kasir", "Bayar pas sejumlah tagihan (batas bawah)",
                "metode=CASH, jumlah=54500", "pembayaran sukses, kode TRX-xxxx, kembalian Rp 0, status SELESAI", () -> {
                    bayar1 = layanan.bayar(kPeriksa, MetodeBayar.CASH, tagihan);
                    syarat(bayar1 != null && !bayar1.isBatal() && "SUKSES".equals(bayar1.getStatus()), "status bukan SUKSES");
                    syarat(bayar1.getKembalian() == 0.0, "kembalian bukan 0");
                    syarat(bayar1.getKodeTransaksi().matches("TRX-\\d{4}"), "format kode transaksi salah");
                    syarat(kPeriksa.getStatus() == Kunjungan.Status.SELESAI, "status kunjungan bukan SELESAI");
                    syarat(stok("OB001") == stokAwal, "stok berubah saat pembayaran");
                    return "pembayaran sukses (" + bayar1.getKodeTransaksi() + "), kembalian Rp 0, status SELESAI";
                });

        kKedua = siapkanKunjunganSiapBayar();

        ok("TC64", "Happy", "Pembayaran Kasir", "Bayar lebih Rp 5.000 dari tagihan",
                "metode=CASH, jumlah=59500 (tagihan 54500)", "kembalian Rp 5000, status SELESAI", () -> {
                    bayar2 = layanan.bayar(kKedua, MetodeBayar.CASH, kKedua.getTotalTagihan() + 5000);
                    syarat(bayar2.getKembalian() == 5000.0, "kembalian bukan 5000");
                    syarat(kKedua.getStatus() == Kunjungan.Status.SELESAI, "status kunjungan bukan SELESAI");
                    return "kembalian Rp 5000, status SELESAI";
                });

        negatif("TC65", "Negatif", "Pembayaran Kasir", "Bayar ulang transaksi yang sudah SELESAI",
                "bayar lagi antrean " + kPeriksa.getNomorAntrean(),
                "Kunjungan tidak sedang menunggu pembayaran.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, tagihan));
    }

    // ================= VOID / PEMBATALAN TRANSAKSI =================

    private static void tcVoid() {
        String kode1 = bayar1.getKodeTransaksi();
        String kode2 = bayar2.getKodeTransaksi();

        ok("TC66", "Happy", "Void Transaksi", "Void retur obat / pasien batal",
                "pilih " + kode1 + " lalu Batalkan - Retur obat / pasien batal",
                "pembayaran BATAL, kunjungan BATAL, stok OB001 +2 & OB002 +1, riwayat RETUR tercatat", () -> {
                    int s1 = stok("OB001");
                    int s2 = stok("OB002");
                    layanan.batalkanTransaksi(kode1, KasirService.ModeBatal.RETUR_OBAT);
                    syarat(kPeriksa.getPembayaran().isBatal(), "pembayaran belum BATAL");
                    syarat(kPeriksa.getStatus() == Kunjungan.Status.BATAL, "status kunjungan bukan BATAL");
                    syarat(stok("OB001") == s1 + 2 && stok("OB002") == s2 + 1, "stok tidak kembali sesuai resep");
                    syarat(adaRiwayat("OB001", RiwayatStok.Jenis.RETUR, kode1)
                            && adaRiwayat("OB002", RiwayatStok.Jenis.RETUR, kode1), "riwayat RETUR tidak tercatat");
                    return "pembayaran BATAL, kunjungan BATAL, stok OB001 +2 & OB002 +1, riwayat RETUR tercatat";
                });

        negatif("TC67", "Negatif", "Void Transaksi", "Void transaksi yang sudah BATAL",
                "void ulang " + kode1 + " mode retur obat",
                "Transaksi " + kode1 + " sudah berstatus BATAL sebelumnya.",
                () -> layanan.batalkanTransaksi(kode1, KasirService.ModeBatal.RETUR_OBAT));

        negatif("TC68", "Negatif", "Void Transaksi", "Kunjungan BATAL tidak bisa dibayar lagi",
                "bayar antrean " + kPeriksa.getNomorAntrean() + " setelah BATAL",
                "Kunjungan tidak sedang menunggu pembayaran.",
                () -> layanan.bayar(kPeriksa, MetodeBayar.CASH, kPeriksa.getTotalTagihan()));

        ok("TC69", "Happy", "Void Transaksi", "Void koreksi pembayaran",
                "pilih " + kode2 + " lalu Batalkan - Koreksi pembayaran",
                "pembayaran lama BATAL, kunjungan kembali MENUNGGU_PEMBAYARAN, stok tetap", () -> {
                    int s1 = stok("OB001");
                    int s2 = stok("OB002");
                    layanan.batalkanTransaksi(kode2, KasirService.ModeBatal.KOREKSI_PEMBAYARAN);
                    syarat(kKedua.getPembayaran().isBatal(), "pembayaran lama belum BATAL");
                    syarat(kKedua.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN, "status bukan MENUNGGU_PEMBAYARAN");
                    syarat(stok("OB001") == s1 && stok("OB002") == s2, "stok berubah pada koreksi");
                    syarat(!adaRiwayat("OB001", RiwayatStok.Jenis.RETUR, kode2)
                            && !adaRiwayat("OB002", RiwayatStok.Jenis.RETUR, kode2), "riwayat RETUR tidak boleh ada");
                    return "pembayaran lama BATAL, kunjungan kembali MENUNGGU_PEMBAYARAN, stok tetap";
                });

        ok("TC70", "Happy", "Void Transaksi", "Bayar ulang setelah koreksi pembayaran",
                "metode=TRANSFER, jumlah=64500 (tagihan 54500 + 10000)",
                "kode transaksi baru, kembalian Rp 10.000, status SELESAI", () -> {
                    Pembayaran pBaru = layanan.bayar(kKedua, MetodeBayar.TRANSFER, kKedua.getTotalTagihan() + 10000);
                    syarat(!pBaru.getKodeTransaksi().equals(kode2), "kode transaksi tidak baru");
                    syarat(!pBaru.isBatal() && "SUKSES".equals(pBaru.getStatus()), "pembayaran baru bukan SUKSES");
                    syarat(pBaru.getKembalian() == 10000.0, "kembalian bukan 10000");
                    syarat(pBaru.getMetode() == MetodeBayar.TRANSFER, "metode bukan TRANSFER");
                    syarat(kKedua.getStatus() == Kunjungan.Status.SELESAI, "status kunjungan bukan SELESAI");
                    bayar2 = pBaru;
                    return "kode transaksi baru " + pBaru.getKodeTransaksi() + ", kembalian Rp 10.000, status SELESAI";
                });
    }

    // ================= LAPORAN & EKSPOR =================

    private static void tcLaporan() {
        masuk("kasir", "kasir123");
        LocalDate hari = LocalDate.now();
        LocalDate kosong = LocalDate.of(2000, 1, 1);
        String kodeRetur = bayar1.getKodeTransaksi();
        String kodeAktif = bayar2.getKodeTransaksi();

        negatif("TC71", "Negatif", "Laporan & Ekspor", "Periode terbalik (mulai setelah akhir)",
                "mulai=hari ini, akhir=kemarin", "Tanggal mulai tidak boleh setelah tanggal akhir.",
                () -> layanan.validasiPeriode(hari, hari.minusDays(1)));

        File csvKosong = folderUji.resolve("ekspor-kosong.csv").toFile();
        File pdfKosong = folderUji.resolve("ekspor-kosong.pdf").toFile();

        negatif("TC72", "Negatif", "Laporan & Ekspor", "Ekspor CSV pada periode kosong",
                "periode 01/01/2000 s.d. 01/01/2000 lalu Ekspor CSV",
                "Tidak ada data transaksi pada periode ini untuk diekspor.",
                () -> layanan.eksporLaporanCsv(kosong, kosong, csvKosong));

        negatif("TC73", "Negatif", "Laporan & Ekspor", "Ekspor PDF pada periode kosong",
                "periode 01/01/2000 s.d. 01/01/2000 lalu Ekspor PDF",
                "Tidak ada data transaksi pada periode ini untuk diekspor.",
                () -> layanan.eksporLaporanPdf(kosong, kosong, pdfKosong));

        syarat(!csvKosong.exists() && !pdfKosong.exists(), "berkas kosong tetap dibuat");

        ok("TC74", "Happy", "Laporan & Ekspor", "Riwayat dan ringkasan periode hari ini",
                "periode hari ini s.d. hari ini", "riwayat memuat transaksi SUKSES dan BATAL, ringkasan hanya non-BATAL", () -> {
                    List<Kunjungan> isi = layanan.getRiwayatPeriode(hari, hari);
                    StatistikTransaksi ring = layanan.getRingkasanPeriode(hari, hari);
                    long nonBatal = isi.stream().filter(x -> !x.getPembayaran().isBatal()).count();
                    double omzet = isi.stream().filter(x -> !x.getPembayaran().isBatal())
                            .mapToDouble(x -> x.getPembayaran().getTagihan()).sum();
                    syarat(isi.stream().anyMatch(x -> kodeAktif.equals(x.getPembayaran().getKodeTransaksi())
                            && !x.getPembayaran().isBatal()), "transaksi SUKSES tidak ada di riwayat");
                    syarat(isi.stream().anyMatch(x -> kodeRetur.equals(x.getPembayaran().getKodeTransaksi())
                            && x.getPembayaran().isBatal()), "transaksi BATAL tidak ada di riwayat");
                    syarat(ring.getTotalTransaksi() == nonBatal, "ringkasan jumlah tidak sama dengan non-BATAL");
                    syarat(Math.abs(ring.getTotalOmzet() - omzet) < 0.01, "ringkasan omzet tidak sama");
                    return "riwayat " + isi.size() + " transaksi (SUKSES & BATAL); ringkasan "
                            + ring.getTotalTransaksi() + " transaksi non-BATAL, omzet "
                            + KlinikService.rupiah(ring.getTotalOmzet());
                });

        File csv = folderUji.resolve("laporan-uji.csv").toFile();
        File pdf = folderUji.resolve("laporan-uji.pdf").toFile();

        ok("TC75", "Happy", "Laporan & Ekspor", "Ekspor CSV periode berisi data",
                "periode hari ini s.d. hari ini lalu Ekspor CSV",
                "file CSV dibuat, header lengkap, baris SUKSES & BATAL, ringkasan omzet", () -> {
                    layanan.eksporLaporanCsv(hari, hari, csv);
                    String teks = Files.readString(csv.toPath(), StandardCharsets.UTF_8);
                    syarat(csv.isFile() && csv.length() > 0, "file CSV tidak dibuat");
                    syarat(teks.contains("Kode Transaksi,Waktu,No. Antrean,Pasien,Poli,Jenis,Metode,Total,Status"),
                            "header CSV tidak lengkap");
                    syarat(teks.contains(kodeAktif) && teks.contains(kodeRetur), "kode transaksi tidak ada di CSV");
                    syarat(teks.contains(",SUKSES") && teks.contains(",BATAL"), "status SUKSES/BATAL tidak ada di CSV");
                    syarat(teks.contains("Jumlah transaksi (tidak batal),1"), "ringkasan jumlah tidak ada di CSV");
                    syarat(teks.contains("Total omzet,54500"), "ringkasan omzet tidak ada di CSV");
                    return "file " + csv.getName() + " dibuat: header lengkap, baris SUKSES & BATAL, "
                            + "ringkasan 1 transaksi / Rp 54.500";
                });

        ok("TC76", "Happy", "Laporan & Ekspor", "Ekspor PDF periode berisi data",
                "periode hari ini s.d. hari ini lalu Ekspor PDF",
                "file PDF dibuat, berheader %PDF", () -> {
                    layanan.eksporLaporanPdf(hari, hari, pdf);
                    byte[] isiPdf = Files.readAllBytes(pdf.toPath());
                    syarat(pdf.isFile() && isiPdf.length > 100, "file PDF tidak dibuat / terlalu kecil");
                    syarat("%PDF".equals(new String(isiPdf, 0, 4, StandardCharsets.ISO_8859_1)),
                            "header PDF bukan %PDF");
                    return "file " + pdf.getName() + " dibuat (" + isiPdf.length + " byte), berheader %PDF";
                });
    }

    // ================= FINANCE =================

    private static void tcFinance() {
        masuk("finance", "finance123");
        LocalDate hari = LocalDate.now();
        int awal = layanan.getDaftarPengeluaran().size();

        ok("TC77", "Happy", "Finance", "Tambah pengeluaran dengan data valid",
                "tanggal=hari ini, kategori=OPERASIONAL, keterangan=\"  Listrik Januari  \", jumlah=\"25.000\"",
                "pengeluaran tersimpan Rp 25.000, keterangan dirapikan, total hari ini Rp 25.000", () -> {
                    Pengeluaran e = layanan.tambahPengeluaran(hari, KategoriPengeluaran.OPERASIONAL,
                            "  Listrik Januari  ", "25.000");
                    syarat(e != null && layanan.getDaftarPengeluaran().size() == awal + 1, "pengeluaran tidak bertambah");
                    syarat(e.getJumlah() == 25000.0, "nominal bukan 25000");
                    syarat("Listrik Januari".equals(e.getKeterangan()), "keterangan tidak dirapikan");
                    syarat(layanan.getTotalPengeluaran(hari, hari) == 25000.0, "total pengeluaran bukan 25000");
                    return "pengeluaran tersimpan Rp 25.000 (Listrik Januari), total pengeluaran hari ini Rp 25.000";
                });

        negatif("TC78", "Negatif", "Finance", "Nominal pengeluaran negatif",
                "jumlah=\"-50.000\"", "Jumlah pengeluaran harus lebih dari 0.",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.OPERASIONAL, "Koreksi", "-50.000"));

        negatif("TC79", "Negatif", "Finance", "Nominal pengeluaran berisi huruf",
                "jumlah=\"abc\"", "Jumlah pengeluaran harus lebih dari 0.",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", "abc"));

        negatif("TC80", "Boundary", "Finance", "Nominal pengeluaran 0 (batas bawah)",
                "jumlah=\"0\"", "Jumlah pengeluaran harus lebih dari 0.",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", "0"));

        negatif("TC81", "Negatif", "Finance", "Tanggal pengeluaran kosong",
                "tanggal=null", "Tanggal pengeluaran wajib diisi.",
                () -> layanan.tambahPengeluaran((LocalDate) null, KategoriPengeluaran.GAJI, "Gaji", 100000.0));

        negatif("TC82", "Negatif", "Finance", "Kategori pengeluaran kosong",
                "kategori=null", "Kategori pengeluaran wajib dipilih.",
                () -> layanan.tambahPengeluaran(hari, null, "Gaji", 100000.0));

        syarat(layanan.getDaftarPengeluaran().size() == awal + 1, "input tidak valid menambah pengeluaran");

        ok("TC83", "Happy", "Finance", "Laporan laba rugi periode hari ini",
                "periode hari ini s.d. hari ini",
                "pemasukan = pendapatan layanan + obat = omzet non-BATAL, laba bersih = pemasukan - pengeluaran", () -> {
                    double pemasukan = layanan.getTotalPemasukan(hari, hari);
                    double pendLayanan = layanan.getPendapatanLayanan(hari, hari);
                    double pendObat = layanan.getPendapatanObat(hari, hari);
                    double pengeluaran = layanan.getTotalPengeluaran(hari, hari);
                    double laba = FinanceService.labaBersih(pemasukan, pengeluaran, false);
                    syarat(pemasukan > 0, "pemasukan 0");
                    syarat(Math.abs(pemasukan - (pendLayanan + pendObat)) < 0.01,
                            "pemasukan != pendapatan layanan + obat");
                    syarat(pengeluaran == 25000.0, "pengeluaran bukan 25000");
                    syarat(Math.abs(laba - (pemasukan - pengeluaran)) < 0.01, "laba bersih tidak sesuai");
                    return "pemasukan " + KlinikService.rupiah(pemasukan) + " = layanan "
                            + KlinikService.rupiah(pendLayanan) + " + obat " + KlinikService.rupiah(pendObat)
                            + "; laba bersih " + KlinikService.rupiah(laba);
                });
    }
}
