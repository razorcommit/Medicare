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
import com.medicare.model.StatistikTransaksi;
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
 * Pengujian Black-Box (12 skenario) untuk alur utama aplikasi MediCare.
 * Dipanggil lewat lapisan layanan {@link KlinikService} yang sama dengan yang dipakai tampilan,
 * dan memakai database SQLite baru di folder sementara, sehingga {@code medicare.db} proyek tidak tersentuh.
 *
 * Cara menjalankan di NetBeans: klik kanan file ini -> Run File (Shift+F6).
 * Atau dari terminal: mvn test-compile lalu java -cp ... com.medicare.UjiBlackBox
 */
public class UjiBlackBox {

    @FunctionalInterface
    interface Aksi {
        void jalankan() throws Exception;
    }

    private static final DateTimeFormatter POLA_TANGGAL = DateTimeFormatter.ofPattern("yyMMdd");

    private static KlinikService layanan;
    private static Path folderUji;
    private static int nomorNik;
    private static int nomorPasien;

    private static int totalLolos = 0, totalGagal = 0;
    private static int skenarioLolos = 0, skenarioGagal = 0;
    private static int jumlahSkenario = 0;
    private static final StringBuilder ringkasan = new StringBuilder();

    // ---------- Pembantu pelaporan ----------

    private static String pesanSingkat(String pesan) {
        if (pesan == null) return "(tanpa pesan)";
        String satuBaris = pesan.replace('\r', ' ').replace('\n', ' ').trim();
        return satuBaris.length() > 95 ? satuBaris.substring(0, 92) + "..." : satuBaris;
    }

    private static void cek(String nama, boolean kondisi) {
        if (kondisi) {
            skenarioLolos++;
            totalLolos++;
            System.out.println("[LOLOS] " + nama);
        } else {
            skenarioGagal++;
            totalGagal++;
            System.out.println("[GAGAL] " + nama);
        }
    }

    /** Memastikan aksi DITOLAK dengan jenis exception dan potongan pesan yang ramah pengguna. */
    private static void ditolak(String nama, Class<? extends Throwable> tipe, String potonganPesan, Aksi aksi) {
        try {
            aksi.jalankan();
            skenarioGagal++;
            totalGagal++;
            System.out.println("[GAGAL] " + nama + " -> seharusnya ditolak, tetapi berhasil.");
        } catch (Throwable t) {
            boolean jenisCocok = tipe.isInstance(t);
            boolean pesanCocok = potonganPesan == null
                    || (t.getMessage() != null && t.getMessage().contains(potonganPesan));
            if (jenisCocok && pesanCocok) {
                skenarioLolos++;
                totalLolos++;
                System.out.println("[LOLOS] " + nama + " -> " + t.getClass().getSimpleName() + ": "
                        + pesanSingkat(t.getMessage()));
            } else {
                skenarioGagal++;
                totalGagal++;
                System.out.println("[GAGAL] " + nama + " -> ditolak tetapi tidak sesuai. Diharapkan "
                        + tipe.getSimpleName() + " memuat \"" + potonganPesan + "\", aktual: "
                        + t.getClass().getName() + ": " + pesanSingkat(t.getMessage()));
            }
        }
    }

    private static void mulaiSkenario(String nomor, String judul) {
        jumlahSkenario++;
        skenarioLolos = 0;
        skenarioGagal = 0;
        System.out.println();
        System.out.println("=== " + nomor + " - " + judul + " ===");
    }

    private static void selesaiSkenario(String nomor) {
        ringkasan.append(String.format("  %s : lolos=%d, gagal=%d%n", nomor, skenarioLolos, skenarioGagal));
    }

    private static void jalankan(String nomor, String judul, Aksi skenario) {
        mulaiSkenario(nomor, judul);
        try {
            skenario.jalankan();
        } catch (Throwable t) {
            skenarioGagal++;
            totalGagal++;
            System.out.println("[GAGAL] Skenario berhenti karena exception tak terduga: "
                    + t.getClass().getName() + ": " + pesanSingkat(t.getMessage()));
        }
        selesaiSkenario(nomor);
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

    private static Kunjungan cariKunjungan(String nomorAntrean) {
        return layanan.getDaftarKunjungan().stream()
                .filter(k -> k.getNomorAntrean().equals(nomorAntrean))
                .findFirst().orElseThrow(() -> new IllegalStateException("Kunjungan " + nomorAntrean + " hilang."));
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

    /** Alur admin daftar -> dokter periksa & resep -> tersimpan dengan status MENUNGGU_APOTEK. */
    private static Kunjungan siapkanKunjunganMenungguApotek(Resep resep) {
        Kunjungan k = siapkanKunjunganMenungguPemeriksaan();
        masuk("sari", "dokter123");
        Dokter sari = dokterBernama("dr. Sari");
        layanan.panggilPasien(k, sari);
        layanan.simpanPemeriksaan(k, "170", "60", "120/80", "-", "-", "-", "Demam", resep, sari);
        return k;
    }

    /** Alur lengkap sampai pasien berada di antrean pembayaran kasir. */
    private static Kunjungan siapkanKunjunganSiapBayar() {
        Kunjungan k = siapkanKunjunganMenungguApotek(resepStandar());
        masuk("apoteker", "apoteker123");
        layanan.serahkanObat(k, "Apoteker Uji");
        masuk("kasir", "kasir123");
        return k;
    }

    // ---------- Main ----------

    public static void main(String[] args) throws Exception {
        folderUji = Files.createTempDirectory("medicare-uji-blackbox-");
        System.setProperty("medicore.db", folderUji.resolve("medicare-uji.db").toString());
        System.setProperty("medicore.data", folderUji.resolve("medicare-uji.dat").toString());

        try {
            layanan = new KlinikService();
            System.out.println("Database uji : " + layanan.getLokasiData());
            System.out.println("Memakai SQLite: " + layanan.isMenggunakanDatabase());
            if (!layanan.isMenggunakanDatabase())
                throw new IllegalStateException("Pengujian membutuhkan database SQLite aktif.");

            jalankan("BB-01", "Login, sesi, dan logout", UjiBlackBox::bb01);
            jalankan("BB-02", "CRUD Dokter (tambah, ubah, reset password, hapus) + input tidak valid", UjiBlackBox::bb02);
            jalankan("BB-03", "CRUD Obat (tambah, ubah, tambah stok, hapus) + input tidak valid", UjiBlackBox::bb03);
            jalankan("BB-04", "Pendaftaran Pasien (Reguler & BPJS, nomor RM/antrean) + input tidak valid", UjiBlackBox::bb04);
            jalankan("BB-05", "Pemeriksaan Dokter (panggil, validasi, simpan resep)", UjiBlackBox::bb05);
            jalankan("BB-06", "Penyerahan Obat Apoteker (stok cukup & stok kurang)", UjiBlackBox::bb06);
            jalankan("BB-07", "Pembayaran Kasir (bayar kurang, bayar pas, struk)", UjiBlackBox::bb07);
            jalankan("BB-08", "Format nominal & pembayaran tidak valid (minus, NaN, Infinity, metode kosong)", UjiBlackBox::bb08);
            jalankan("BB-09", "Void Retur Obat (stok kembali, BATAL, tidak bisa void dua kali)", UjiBlackBox::bb09);
            jalankan("BB-10", "Void Koreksi Pembayaran (stok tetap, kembali ke kasir, bayar ulang)", UjiBlackBox::bb10);
            jalankan("BB-11", "Laporan per periode & ekspor CSV/PDF", UjiBlackBox::bb11);
            jalankan("BB-12", "Finance: pengeluaran & laporan laba rugi", UjiBlackBox::bb12);
        } finally {
            hapusFolderUji();
        }

        System.out.println();
        System.out.println("========== RINGKASAN BLACK-BOX ==========");
        System.out.print(ringkasan);
        System.out.println("Total: " + jumlahSkenario + " skenario, " + totalLolos + " cek lolos, " + totalGagal + " cek gagal.");
        System.out.println(totalGagal == 0 ? "HASIL: SEMUA LOLOS" : "HASIL: ADA YANG GAGAL");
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

    // ---------- BB-01 ----------

    private static void bb01() {
        masuk("admin", "admin123");
        cek("Login admin berhasil dan sesi aktif", layanan.getPenggunaAktif() != null
                && "admin".equals(layanan.getPenggunaAktif().getUsername()));
        cek("Password salah ditolak", layanan.login("admin", "salah") == null);
        cek("Sesi kosong setelah login gagal", layanan.getPenggunaAktif() == null);
        cek("Username & password kosong ditolak", layanan.login("", "") == null);
        cek("Username & password null ditolak", layanan.login(null, null) == null);
        cek("Password kosong ditolak", layanan.login("admin", "") == null);
        cek("Username tidak terdaftar ditolak", layanan.login("tidakada", "apapun") == null);
        cek("Login kasir berhasil", layanan.login("kasir", "kasir123") != null);
        layanan.logout();
        cek("Logout mengosongkan sesi", layanan.getPenggunaAktif() == null);
    }

    // ---------- BB-02 ----------

    private static void bb02() {
        masuk("admin", "admin123");
        int awal = layanan.getDaftarDokter().size();
        Dokter d = layanan.tambahDokterBaru("dr. Uji Coba", "3374999900000001", "08123456",
                Poli.UMUM, "Senin-Jumat 08:00-12:00", "dokter.uji", "rahasia1");
        cek("Tambah dokter valid (NIK 16 digit, HP 8 digit batas bawah)", d != null
                && layanan.getDaftarDokter().size() == awal + 1);
        cek("Data dokter baru lengkap", "dr. Uji Coba".equals(d.getNama())
                && Poli.UMUM == d.getPoli() && "dokter.uji".equals(layanan.getAkunDokter(d).getUsername()));
        cek("Dokter baru bisa login dengan akunnya", layanan.login("dokter.uji", "rahasia1") != null
                && "dr. Uji Coba".equals(layanan.getAkunDokter(d).getNamaTampil()));

        masuk("admin", "admin123");
        ditolak("Nama dokter kosong ditolak", IllegalArgumentException.class, "Nama dokter wajib diisi",
                () -> layanan.tambahDokterBaru("   ", "3374999900000099", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.kosong", "rahasia1"));
        ditolak("NIK 15 digit ditolak (boundary)", IllegalArgumentException.class, "NIK harus 16 digit",
                () -> layanan.tambahDokterBaru("dr. A", "337499990000009", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.a", "rahasia1"));
        ditolak("NIK 16 digit berhuruf ditolak", IllegalArgumentException.class, "NIK harus 16 digit",
                () -> layanan.tambahDokterBaru("dr. B", "33749999000000AB", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.b", "rahasia1"));
        ditolak("NIK duplikat ditolak", IllegalArgumentException.class, "NIK sudah terdaftar",
                () -> layanan.tambahDokterBaru("dr. C", "3374999900000001", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.c", "rahasia1"));
        ditolak("No HP 7 digit ditolak (boundary)", IllegalArgumentException.class, "No. HP harus 8-15 digit",
                () -> layanan.tambahDokterBaru("dr. D", "3374999900000002", "0812345", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.d", "rahasia1"));
        ditolak("Poli null ditolak", IllegalArgumentException.class, "Poli wajib dipilih",
                () -> layanan.tambahDokterBaru("dr. E", "3374999900000003", "081234567890", null,
                        "Senin 08:00-12:00", "dokter.e", "rahasia1"));
        ditolak("Jadwal kosong ditolak", IllegalArgumentException.class, "Jadwal praktik wajib diisi",
                () -> layanan.tambahDokterBaru("dr. F", "3374999900000004", "081234567890", Poli.UMUM,
                        "  ", "dokter.f", "rahasia1"));
        ditolak("Username 2 karakter ditolak (boundary)", IllegalArgumentException.class, "Username 3-30 karakter",
                () -> layanan.tambahDokterBaru("dr. G", "3374999900000005", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "ab", "rahasia1"));
        ditolak("Username dengan spasi ditolak", IllegalArgumentException.class, "Username 3-30 karakter",
                () -> layanan.tambahDokterBaru("dr. H", "3374999900000006", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter h", "rahasia1"));
        ditolak("Username duplikat ditolak", IllegalArgumentException.class, "sudah dipakai",
                () -> layanan.tambahDokterBaru("dr. I", "3374999900000007", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "sari", "rahasia1"));
        ditolak("Password 5 karakter ditolak (boundary)", IllegalArgumentException.class, "Password minimal 6",
                () -> layanan.tambahDokterBaru("dr. J", "3374999900000008", "081234567890", Poli.UMUM,
                        "Senin 08:00-12:00", "dokter.j", "12345"));
        cek("Input dokter tidak valid tidak menambah data", layanan.getDaftarDokter().size() == awal + 1);

        layanan.ubahDokter(d, "dr. Uji Coba Baru", "08987654321", Poli.ANAK, "Selasa-Kamis 09:00-13:00");
        cek("Ubah data dokter tersimpan", "dr. Uji Coba Baru".equals(d.getNama())
                && "08987654321".equals(d.getNoHp()) && Poli.ANAK == d.getPoli()
                && "Selasa-Kamis 09:00-13:00".equals(d.getJadwal()));
        cek("Nama tampil akun ikut berubah", "dr. Uji Coba Baru".equals(layanan.getAkunDokter(d).getNamaTampil()));
        ditolak("Ubah nama dokter menjadi kosong ditolak", IllegalArgumentException.class, "Nama dokter wajib diisi",
                () -> layanan.ubahDokter(d, " ", "08987654321", Poli.ANAK, "Selasa 09:00-13:00"));
        ditolak("Ubah No HP 7 digit ditolak", IllegalArgumentException.class, "No. HP harus 8-15 digit",
                () -> layanan.ubahDokter(d, "dr. Uji Coba Baru", "0898765", Poli.ANAK, "Selasa 09:00-13:00"));
        ditolak("Ubah poli null ditolak", IllegalArgumentException.class, "Poli wajib dipilih",
                () -> layanan.ubahDokter(d, "dr. Uji Coba Baru", "08987654321", null, "Selasa 09:00-13:00"));
        ditolak("Ubah jadwal kosong ditolak", IllegalArgumentException.class, "Jadwal praktik wajib diisi",
                () -> layanan.ubahDokter(d, "dr. Uji Coba Baru", "08987654321", Poli.ANAK, ""));

        layanan.resetPasswordDokter(d, "sandiBaru1");
        cek("Password lama gagal setelah reset", layanan.login("dokter.uji", "rahasia1") == null);
        cek("Password baru berhasil untuk login", layanan.login("dokter.uji", "sandiBaru1") != null);

        masuk("admin", "admin123");
        String nikUji = d.getNik();
        layanan.hapusDokter(d);
        cek("Hapus dokter menghilangkan dari daftar", layanan.getDaftarDokter().stream()
                .noneMatch(x -> x.getNik().equals(nikUji)));
        cek("Akun dokter ikut terhapus", layanan.login("dokter.uji", "sandiBaru1") == null);
        layanan.muatUlang();
        cek("Penghapusan dokter bertahan setelah muat ulang", layanan.getDaftarDokter().size() == awal
                && layanan.getDaftarDokter().stream().noneMatch(x -> x.getNik().equals(nikUji)));
    }

    // ---------- BB-03 ----------

    private static void bb03() {
        masuk("apoteker", "apoteker123");
        int awal = layanan.getDaftarObat().size();
        Obat o = layanan.simpanObatDariForm(null, "  Obat Uji   Baru  ", "tablet", "5", "50", "15.000");
        cek("Tambah obat dari form berhasil", o != null && layanan.getDaftarObat().contains(o)
                && layanan.getDaftarObat().size() == awal + 1);
        cek("Nama obat dirapikan", "Obat Uji Baru".equals(o.getNama()));
        cek("Harga '15.000' terbaca 15000", o.getHarga() == 15000.0);
        cek("Stok awal 50 dan batas minimal 5", o.getStok() == 50 && o.getBatasMinimal() == 5);
        cek("Kode obat otomatis OB011", "OB011".equals(o.getKode()));

        ditolak("Nama obat duplikat ditolak", IllegalArgumentException.class, "sudah ada",
                () -> layanan.simpanObatDariForm(null, "obat uji baru", "tablet", "5", "10", "1000"));
        ditolak("Nama obat kosong ditolak", IllegalArgumentException.class, "Nama obat wajib diisi",
                () -> layanan.simpanObatDariForm(null, "   ", "tablet", "5", "10", "1000"));
        ditolak("Satuan kosong ditolak", IllegalArgumentException.class, "Satuan wajib diisi",
                () -> layanan.simpanObatDariForm(null, "Obat Tanpa Satuan", " ", "5", "10", "1000"));
        ditolak("Harga 'abc' ditolak", IllegalArgumentException.class, "Harga",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Huruf", "tablet", "5", "10", "abc"));
        ditolak("Harga kosong ditolak", IllegalArgumentException.class, "Harga",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Kosong", "tablet", "5", "10", ""));
        ditolak("Harga '0' ditolak", IllegalArgumentException.class, "Harga harus lebih dari 0",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Nol", "tablet", "5", "10", "0"));
        ditolak("Harga '-10.000' ditolak (tanda minus tidak boleh diabaikan)",
                IllegalArgumentException.class, "Harga tidak boleh negatif",
                () -> layanan.simpanObatDariForm(null, "Obat Harga Minus", "tablet", "5", "10", "-10.000"));
        ditolak("Harga NaN ditolak", IllegalArgumentException.class, "Harga",
                () -> layanan.tambahObatBaru("Obat Harga NaN", "tablet", Double.NaN, 10, 5));
        ditolak("Batas minimal '0' ditolak", IllegalArgumentException.class, "Batas minimal",
                () -> layanan.simpanObatDariForm(null, "Obat Batas Nol", "tablet", "0", "10", "1000"));
        ditolak("Batas minimal 'abc' ditolak", IllegalArgumentException.class, "Batas minimal",
                () -> layanan.simpanObatDariForm(null, "Obat Batas Huruf", "tablet", "abc", "10", "1000"));
        ditolak("Tambah stok '-3' ditolak", IllegalArgumentException.class, "Tambah stok",
                () -> layanan.simpanObatDariForm(null, "Obat Stok Minus", "tablet", "5", "-3", "1000"));
        ditolak("Tambah stok '2.5' ditolak", IllegalArgumentException.class, "Tambah stok",
                () -> layanan.simpanObatDariForm(null, "Obat Stok Desimal", "tablet", "5", "2.5", "1000"));
        ditolak("Stok awal negatif ditolak", IllegalArgumentException.class, "Stok awal tidak boleh negatif",
                () -> layanan.tambahObatBaru("Obat Stok Awal Minus", "tablet", 1000, -1, 5));
        cek("Semua input obat tidak valid tidak menambah data", layanan.getDaftarObat().size() == awal + 1);

        layanan.simpanObatDariForm(o, "Obat Uji Baru 2", "kapsul", "10", "25", "16.500");
        cek("Ubah obat: nama, satuan, batas, harga", "Obat Uji Baru 2".equals(o.getNama())
                && "kapsul".equals(o.getSatuan()) && o.getBatasMinimal() == 10 && o.getHarga() == 16500.0);
        cek("Tambah stok 25 lewat form menjadi 75", o.getStok() == 75);
        ditolak("Tambah stok '0' lewat form ditolak", IllegalArgumentException.class,
                "Tambah stok harus lebih dari 0",
                () -> layanan.simpanObatDariForm(o, "Obat Uji Baru 2", "kapsul", "10", "0", "16.500"));
        layanan.simpanObatDariForm(o, "Obat Uji Baru 2", "kapsul", "10", "", "16.500");
        cek("Tambah stok kosong lewat form boleh (stok tetap 75)", o.getStok() == 75);
        ditolak("Tambah stok 0 ditolak (boundary)", IllegalArgumentException.class, "Jumlah harus lebih dari 0",
                () -> layanan.tambahStok(o, 0));
        ditolak("Tambah stok negatif ditolak", IllegalArgumentException.class, "Jumlah harus lebih dari 0",
                () -> layanan.tambahStok(o, -5));
        cek("Stok tidak berubah setelah tambah stok tidak valid", o.getStok() == 75);

        layanan.hapusObat(o);
        cek("Hapus obat menghilangkan dari daftar", !layanan.getDaftarObat().contains(o)
                && layanan.getDaftarObat().size() == awal);
        layanan.muatUlang();
        cek("Penghapusan obat bertahan setelah muat ulang", layanan.getDaftarObat().size() == awal
                && layanan.getDaftarObat().stream().noneMatch(x -> "Obat Uji Baru 2".equals(x.getNama())));
    }

    // ---------- BB-04 ----------

    private static void bb04() {
        masuk("admin", "admin123");
        Dokter sari = dokterBernama("dr. Sari");
        Dokter budi = dokterBernama("dr. Budi");
        int awalKunjungan = layanan.getDaftarKunjungan().size();
        String awalanHariIni = "U-" + LocalDate.now().format(POLA_TANGGAL) + "-";

        Kunjungan k1 = layanan.daftarPasien("Budi Santoso", nikBaru(), "08123456", "Jl. Mawar No. 1",
                "Demam", false, null, Poli.UMUM, sari);
        cek("Pendaftaran pasien reguler berhasil", k1 != null
                && k1.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN);
        cek("Nomor rekam medis berformat RM-xxxx", k1.getPasien().getNoRekamMedis().matches("RM-\\d{4}"));
        cek("Nomor antrean berpola U-yyMMdd-nnn", k1.getNomorAntrean().matches("U-\\d{6}-\\d{3}")
                && k1.getNomorAntrean().startsWith(awalanHariIni));
        cek("Pasien reguler bertipe Reguler", k1.getPasien() instanceof PasienReguler
                && "Reguler".equals(k1.getPasien().getJenisPasien()));
        cek("No HP 8 digit diterima (boundary)", "08123456".equals(k1.getPasien().getNoHp()));

        int urut1 = Integer.parseInt(k1.getNomorAntrean().substring(k1.getNomorAntrean().length() - 3));
        Kunjungan k2 = layanan.daftarPasien("Siti Aminah", nikBaru(), "081234567890", "Jl. Melati No. 2",
                "Batuk", false, null, Poli.UMUM, sari);
        int urut2 = Integer.parseInt(k2.getNomorAntrean().substring(k2.getNomorAntrean().length() - 3));
        cek("Nomor antrean hari yang sama berurutan (+1)", k2.getNomorAntrean().startsWith(awalanHariIni)
                && urut2 == urut1 + 1);

        String noBpjs = "3301000000001";
        Kunjungan k3 = layanan.daftarPasien("Ani Lestari", nikBaru(), "081234567890", "Jl. Kenanga No. 3",
                "Batuk pilek", true, noBpjs, Poli.ANAK, budi);
        cek("Pendaftaran pasien BPJS berhasil", k3 != null && k3.getPasien() instanceof PasienBPJS
                && "BPJS".equals(k3.getPasien().getJenisPasien()));
        cek("Nomor BPJS 13 digit tersimpan", noBpjs.equals(((PasienBPJS) k3.getPasien()).getNoBPJS()));
        cek("Antrean poli Anak memakai awalan A-", k3.getNomorAntrean().startsWith("A-"));

        ditolak("Nama kosong ditolak", IllegalArgumentException.class, "wajib diisi",
                () -> layanan.daftarPasien("  ", nikBaru(), "081234567890", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("Alamat kosong ditolak", IllegalArgumentException.class, "wajib diisi",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", " ", "Demam", false, null, Poli.UMUM, sari));
        ditolak("Keluhan kosong ditolak", IllegalArgumentException.class, "wajib diisi",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "", false, null, Poli.UMUM, sari));
        ditolak("NIK 15 digit ditolak (boundary)", IllegalArgumentException.class, "NIK harus 16 digit",
                () -> layanan.daftarPasien("Nama", "337400000000001", "081234567890", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("NIK 17 digit ditolak (boundary)", IllegalArgumentException.class, "NIK harus 16 digit",
                () -> layanan.daftarPasien("Nama", "33740000000000001", "081234567890", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("NIK berhuruf ditolak", IllegalArgumentException.class, "NIK harus 16 digit",
                () -> layanan.daftarPasien("Nama", "33740000000000AB", "081234567890", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("No HP 7 digit ditolak (boundary)", IllegalArgumentException.class, "No. HP harus 8-15 digit",
                () -> layanan.daftarPasien("Nama", nikBaru(), "0812345", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("No HP 16 digit ditolak (boundary)", IllegalArgumentException.class, "No. HP harus 8-15 digit",
                () -> layanan.daftarPasien("Nama", nikBaru(), "0812345678901234", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("No HP berhuruf ditolak", IllegalArgumentException.class, "No. HP harus 8-15 digit",
                () -> layanan.daftarPasien("Nama", nikBaru(), "0812abc67890", "Jl. X", "Demam", false, null, Poli.UMUM, sari));
        ditolak("No BPJS 12 digit ditolak (boundary)", IllegalArgumentException.class, "Nomor BPJS harus 13 digit",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "Demam", true, "330100000000", Poli.UMUM, sari));
        ditolak("No BPJS kosong ditolak", IllegalArgumentException.class, "Nomor BPJS harus 13 digit",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "Demam", true, "  ", Poli.UMUM, sari));
        ditolak("Poli null ditolak", IllegalArgumentException.class, "Poli belum dipilih",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "Demam", false, null, null, sari));
        ditolak("Dokter null ditolak", IllegalArgumentException.class, "Dokter belum dipilih",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "Demam", false, null, Poli.UMUM, null));
        ditolak("Dokter dari poli berbeda ditolak", IllegalArgumentException.class, "tidak bertugas",
                () -> layanan.daftarPasien("Nama", nikBaru(), "081234567890", "Jl. X", "Demam", false, null, Poli.UMUM, budi));
        cek("Semua input pendaftaran tidak valid tidak menambah data",
                layanan.getDaftarKunjungan().size() == awalKunjungan + 3
                        && layanan.getDaftarKunjungan().stream().noneMatch(x -> "Nama".equals(x.getPasien().getNama())));
    }

    // ---------- BB-05 ----------

    private static void bb05() {
        Kunjungan k = siapkanKunjunganMenungguPemeriksaan();
        String nomor = k.getNomorAntrean();
        masuk("sari", "dokter123");
        Dokter sari = dokterBernama("dr. Sari");
        ditolak("Simpan pemeriksaan sebelum memanggil pasien ditolak", IllegalStateException.class,
                "Panggil pasien terlebih dahulu",
                () -> layanan.simpanPemeriksaan(k, "170", "60", "120/80", "-", "-", "-", "Demam", resepStandar(), sari));
        layanan.panggilPasien(k, sari);
        cek("Panggil pasien berhasil", k.isDipanggil() && k.getDokterPemeriksa() == sari);

        masuk("andi", "dokter123");
        Dokter andi = dokterBernama("dr. Andi");
        ditolak("Dokter lain tidak bisa memanggil pasien yang sama", IllegalStateException.class,
                "sudah dipanggil", () -> layanan.panggilPasien(k, andi));

        masuk("sari", "dokter123");
        Dokter sari2 = dokterBernama("dr. Sari");
        ditolak("Tekanan darah '120-80' ditolak", IllegalArgumentException.class, "Tekanan darah format 120/80",
                () -> layanan.simpanPemeriksaan(k, "170", "60", "120-80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tekanan darah '120/80/90' ditolak", IllegalArgumentException.class, "Tekanan darah format 120/80",
                () -> layanan.simpanPemeriksaan(k, "170", "60", "120/80/90", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tekanan darah kosong ditolak", IllegalArgumentException.class, "Tekanan darah format 120/80",
                () -> layanan.simpanPemeriksaan(k, "170", "60", "  ", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tinggi badan kosong ditolak", IllegalArgumentException.class, "Tinggi badan wajib diisi",
                () -> layanan.simpanPemeriksaan(k, "", "60", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tinggi badan 'abc' ditolak", IllegalArgumentException.class, "Tinggi badan harus berupa angka",
                () -> layanan.simpanPemeriksaan(k, "abc", "60", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tinggi badan '0' ditolak (boundary)", IllegalArgumentException.class,
                "Tinggi dan berat badan harus lebih dari 0",
                () -> layanan.simpanPemeriksaan(k, "0", "60", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tinggi badan 'NaN' ditolak (salah format)", IllegalArgumentException.class, "Tinggi badan",
                () -> layanan.simpanPemeriksaan(k, "NaN", "60", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Tinggi badan 'Infinity' ditolak (salah format)", IllegalArgumentException.class, "Tinggi badan",
                () -> layanan.simpanPemeriksaan(k, "Infinity", "60", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Berat badan '-5' ditolak", IllegalArgumentException.class,
                "Tinggi dan berat badan harus lebih dari 0",
                () -> layanan.simpanPemeriksaan(k, "170", "-5", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Berat badan 'NaN' ditolak (salah format)", IllegalArgumentException.class, "Berat badan",
                () -> layanan.simpanPemeriksaan(k, "170", "NaN", "120/80", "-", "-", "-", "Demam", resepStandar(), sari2));
        ditolak("Diagnosis kosong ditolak", IllegalArgumentException.class, "Diagnosis wajib diisi",
                () -> layanan.simpanPemeriksaan(k, "170", "60", "120/80", "-", "-", "-", "  ", resepStandar(), sari2));
        cek("Status tetap MENUNGGU_PEMERIKSAAN setelah input tidak valid",
                k.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN && k.getPemeriksaan() == null);

        layanan.simpanPemeriksaan(k, "170", "65,5", "120/80", "", "Riwayat demam", "", "Demam virus", resepStandar(), sari2);
        cek("Simpan pemeriksaan valid -> status MENUNGGU_APOTEK", k.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK);
        cek("Data pemeriksaan tersimpan", k.getPemeriksaan() != null
                && "120/80".equals(k.getPemeriksaan().getTekananDarah())
                && "Demam virus".equals(k.getPemeriksaan().getDiagnosis()));
        cek("Berat badan desimal koma '65,5' terbaca 65.5", k.getPemeriksaan().getBeratBadan() == 65.5);
        cek("Alergi kosong disimpan '-'", "-".equals(k.getPemeriksaan().getAlergi()));
        cek("Resep 2 item tersimpan", k.getPemeriksaan().getResep().getItems().size() == 2);

        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        cek("Pemeriksaan & resep tersimpan di database", db.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK
                && db.getPemeriksaan() != null && db.getPemeriksaan().getResep().getItems().size() == 2
                && layanan.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_APOTEK).stream()
                        .anyMatch(x -> x.getNomorAntrean().equals(nomor)));
    }

    // ---------- BB-06 ----------

    private static void bb06() {
        // Pasien yang belum diperiksa: penyerahan obat harus ditolak.
        Kunjungan kPeriksa = siapkanKunjunganMenungguPemeriksaan();
        masuk("apoteker", "apoteker123");
        ditolak("Serahkan obat saat status belum MENUNGGU_APOTEK ditolak", IllegalStateException.class,
                "tidak sedang menunggu apotek", () -> layanan.serahkanObat(kPeriksa, "Apoteker Uji"));

        // Stok kurang: OB009 (Dekongestan) stok 5, resep minta 6.
        int stokAwalDekon = stok("OB009");
        cek("Stok awal Dekongestan 5 (data awal)", stokAwalDekon == 5);
        Resep resepKurang = new Resep();
        resepKurang.tambah(new ItemResep(obat("OB009"), 6, "3x1 sesudah makan"));
        Kunjungan kKurang = siapkanKunjunganMenungguApotek(resepKurang);
        masuk("apoteker", "apoteker123");
        ditolak("Serahkan obat saat stok kurang (butuh 6, stok 5) ditolak", IllegalStateException.class,
                "stok kurang", () -> layanan.serahkanObat(kKurang, "Apoteker Uji"));
        cek("Status tetap MENUNGGU_APOTEK saat stok kurang",
                kKurang.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK);
        cek("Stok OB009 tidak berubah saat penyerahan gagal", stok("OB009") == stokAwalDekon);

        // Stok cukup: resep standar OB001 x2 dan OB002 x1.
        Kunjungan k = siapkanKunjunganMenungguApotek(resepStandar());
        String nomor = k.getNomorAntrean();
        masuk("apoteker", "apoteker123");
        int stok1 = stok("OB001");
        int stok2 = stok("OB002");
        layanan.serahkanObat(k, "Apoteker Uji");
        cek("Penyerahan obat berhasil -> status MENUNGGU_PEMBAYARAN",
                k.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN);
        cek("Nama apoteker tercatat 'Apoteker Uji'", "Apoteker Uji".equals(k.getDiserahkanOleh()));
        cek("Stok OB001 berkurang 2 dan OB002 berkurang 1",
                stok("OB001") == stok1 - 2 && stok("OB002") == stok2 - 1);
        cek("Riwayat stok KELUAR tercatat untuk antrean ini",
                adaRiwayat("OB001", RiwayatStok.Jenis.KELUAR, nomor)
                        && adaRiwayat("OB002", RiwayatStok.Jenis.KELUAR, nomor));
        ditolak("Serahkan obat dua kali untuk antrean yang sama ditolak", IllegalStateException.class,
                "tidak sedang menunggu apotek", () -> layanan.serahkanObat(k, "Apoteker Uji"));
        cek("Stok tidak berkurang dua kali", stok("OB001") == stok1 - 2 && stok("OB002") == stok2 - 1);

        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        cek("Status & stok konsisten setelah muat ulang",
                db.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN
                        && stok("OB001") == stok1 - 2 && stok("OB002") == stok2 - 1);
    }

    // ---------- BB-07 ----------

    private static void bb07() {
        Kunjungan k = siapkanKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        cek("Tagihan = tarif Poli Umum + harga obat (54500)",
                Math.abs(tagihan - (50000 + 2 * 1000 + 2500)) < 0.001);
        int stok1 = stok("OB001");

        ditolak("Bayar kurang Rp 1 ditolak (boundary)", IllegalArgumentException.class, "Pembayaran kurang",
                () -> layanan.bayar(k, MetodeBayar.CASH, tagihan - 1));
        ditolak("Bayar Rp 0 ditolak", IllegalArgumentException.class, "Pembayaran kurang",
                () -> layanan.bayar(k, MetodeBayar.CASH, 0));
        cek("Tidak ada data berubah setelah pembayaran ditolak",
                k.getPembayaran() == null && k.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN);

        Pembayaran p = layanan.bayar(k, MetodeBayar.CASH, tagihan);
        cek("Bayar pas (boundary) berhasil dengan kembalian Rp 0",
                p != null && p.getKembalian() == 0.0 && p.getTagihan() == tagihan && p.getDibayar() == tagihan);
        cek("Kode transaksi berformat TRX-xxxx", p.getKodeTransaksi().matches("TRX-\\d{4}"));
        cek("Status kunjungan menjadi SELESAI", k.getStatus() == Kunjungan.Status.SELESAI);
        cek("Status pembayaran SUKSES", "SUKSES".equals(p.getStatus()) && !p.isBatal());
        cek("Pembayaran tidak mengubah stok obat", stok("OB001") == stok1);

        String struk = layanan.buatStruk(k);
        cek("Struk memuat kode, pasien, total, dan kembalian",
                struk.contains(p.getKodeTransaksi()) && struk.contains(k.getPasien().getNama())
                        && struk.contains("TOTAL") && struk.contains("Kembali"));
        ditolak("Bayar ulang transaksi yang sudah SELESAI ditolak", IllegalStateException.class,
                "tidak sedang menunggu pembayaran", () -> layanan.bayar(k, MetodeBayar.CASH, tagihan));

        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        cek("Pembayaran tersimpan di database", db.getStatus() == Kunjungan.Status.SELESAI
                && db.getPembayaran() != null
                && p.getKodeTransaksi().equals(db.getPembayaran().getKodeTransaksi())
                && !db.getPembayaran().isBatal());
    }

    // ---------- BB-08 ----------

    private static void bb08() {
        cek("'Rp 25.000' terbaca 25000", KlinikService.bacaUang("Rp 25.000") == 25000.0);
        cek("'25000' terbaca 25000", KlinikService.bacaUang("25000") == 25000.0);
        cek("'abc' terbaca 0", KlinikService.bacaUang("abc") == 0.0);
        cek("Kosong dan null terbaca 0", KlinikService.bacaUang("") == 0.0 && KlinikService.bacaUang(null) == 0.0);
        cek("'-15.000' terbaca -15000 (tanda minus dipertahankan)",
                KlinikService.bacaUang("-15.000") == -15000.0);

        Kunjungan k = siapkanKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        ditolak("Bayar dengan '-15.000' ditolak", IllegalArgumentException.class, "Pembayaran kurang",
                () -> layanan.bayar(k, MetodeBayar.CASH, KlinikService.bacaUang("-15.000")));
        ditolak("Bayar dengan teks 'abc' (0) ditolak", IllegalArgumentException.class, "Pembayaran kurang",
                () -> layanan.bayar(k, MetodeBayar.CASH, KlinikService.bacaUang("abc")));
        ditolak("Bayar dengan NaN ditolak", IllegalArgumentException.class, "Nominal pembayaran tidak valid",
                () -> layanan.bayar(k, MetodeBayar.CASH, Double.NaN));
        ditolak("Bayar dengan Infinity ditolak", IllegalArgumentException.class, "Nominal pembayaran tidak valid",
                () -> layanan.bayar(k, MetodeBayar.CASH, Double.POSITIVE_INFINITY));
        ditolak("Bayar tanpa metode (null) ditolak", IllegalArgumentException.class, "Metode pembayaran wajib dipilih",
                () -> layanan.bayar(k, null, tagihan));
        ditolak("Bayar dengan kunjungan null ditolak", IllegalArgumentException.class, "Kunjungan tidak ditemukan",
                () -> layanan.bayar(null, MetodeBayar.CASH, tagihan));
        cek("Semua percobaan tidak valid tidak mengubah data",
                k.getPembayaran() == null && k.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN
                        && layanan.getRiwayatTransaksi().stream()
                                .noneMatch(r -> r.getNomorAntrean().equals(nomor)));

        Pembayaran p = layanan.bayar(k, MetodeBayar.CASH, tagihan + 5000);
        cek("Bayar lebih Rp 5.000 -> kembalian Rp 5.000",
                p.getDibayar() == tagihan + 5000 && p.getKembalian() == 5000.0);
    }

    // ---------- BB-09 ----------

    private static void bb09() {
        Kunjungan k = siapkanKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        Pembayaran p = layanan.bayar(k, MetodeBayar.CASH, tagihan);
        String kode = p.getKodeTransaksi();
        LocalDate hari = LocalDate.now();
        int stok1 = stok("OB001");
        int stok2 = stok("OB002");
        StatistikTransaksi sebelum = layanan.getRingkasanPeriode(hari, hari);

        layanan.batalkanTransaksi(kode, KasirService.ModeBatal.RETUR_OBAT);
        cek("Pembayaran berstatus BATAL", k.getPembayaran().isBatal());
        cek("Status kunjungan menjadi BATAL", k.getStatus() == Kunjungan.Status.BATAL);
        cek("Stok OB001 +2 dan OB002 +1 (retur obat)",
                stok("OB001") == stok1 + 2 && stok("OB002") == stok2 + 1);
        cek("Riwayat stok RETUR mencatat kode transaksi",
                adaRiwayat("OB001", RiwayatStok.Jenis.RETUR, kode)
                        && adaRiwayat("OB002", RiwayatStok.Jenis.RETUR, kode));

        StatistikTransaksi sesudah = layanan.getRingkasanPeriode(hari, hari);
        cek("Ringkasan periode tidak menghitung transaksi BATAL",
                sesudah.getTotalTransaksi() == sebelum.getTotalTransaksi() - 1
                        && Math.abs(sesudah.getTotalOmzet() - (sebelum.getTotalOmzet() - tagihan)) < 0.001);

        ditolak("Void kedua kali ditolak", IllegalStateException.class, "sudah berstatus BATAL",
                () -> layanan.batalkanTransaksi(kode, KasirService.ModeBatal.RETUR_OBAT));
        ditolak("Void dengan kode kosong ditolak", IllegalArgumentException.class, "Kode transaksi tidak valid",
                () -> layanan.batalkanTransaksi("   "));
        ditolak("Void tanpa jenis pembatalan ditolak", IllegalArgumentException.class,
                "Jenis pembatalan tidak valid", () -> layanan.batalkanTransaksi(kode, null));
        ditolak("Void kode yang tidak ada ditolak", IllegalStateException.class, "tidak ditemukan",
                () -> layanan.batalkanTransaksi("TRX-9999"));
        ditolak("Kunjungan BATAL tidak bisa dibayar lagi", IllegalStateException.class,
                "tidak sedang menunggu pembayaran", () -> layanan.bayar(k, MetodeBayar.CASH, tagihan));

        cek("Stok tidak berubah setelah void gagal",
                stok("OB001") == stok1 + 2 && stok("OB002") == stok2 + 1);
        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        cek("Pembatalan & stok tersimpan setelah muat ulang", db.getStatus() == Kunjungan.Status.BATAL
                && db.getPembayaran() != null && db.getPembayaran().isBatal()
                && stok("OB001") == stok1 + 2 && stok("OB002") == stok2 + 1);
    }

    // ---------- BB-10 ----------

    private static void bb10() {
        Kunjungan k = siapkanKunjunganSiapBayar();
        String nomor = k.getNomorAntrean();
        double tagihan = k.getTotalTagihan();
        Pembayaran pLama = layanan.bayar(k, MetodeBayar.CASH, tagihan);
        String kodeLama = pLama.getKodeTransaksi();
        int stok1 = stok("OB001");
        int stok2 = stok("OB002");

        layanan.batalkanTransaksi(kodeLama, KasirService.ModeBatal.KOREKSI_PEMBAYARAN);
        cek("Pembayaran lama berstatus BATAL", k.getPembayaran().isBatal());
        cek("Kunjungan kembali MENUNGGU_PEMBAYARAN",
                k.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN);
        cek("Stok tidak berubah pada koreksi pembayaran",
                stok("OB001") == stok1 && stok("OB002") == stok2);
        cek("Tidak ada riwayat RETUR untuk koreksi",
                !adaRiwayat("OB001", RiwayatStok.Jenis.RETUR, kodeLama)
                        && !adaRiwayat("OB002", RiwayatStok.Jenis.RETUR, kodeLama));
        cek("Pasien muncul lagi di antrean pembayaran", layanan.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN)
                .stream().anyMatch(x -> x.getNomorAntrean().equals(nomor)));

        layanan.muatUlang();
        Kunjungan db = cariKunjungan(nomor);
        cek("Koreksi tersimpan di database", db.getStatus() == Kunjungan.Status.MENUNGGU_PEMBAYARAN
                && db.getPembayaran() != null && db.getPembayaran().isBatal()
                && stok("OB001") == stok1 && stok("OB002") == stok2);

        masuk("kasir", "kasir123");
        Pembayaran pBaru = layanan.bayar(db, MetodeBayar.TRANSFER, tagihan + 10000);
        cek("Bayar ulang berhasil dengan kode transaksi baru", !pBaru.getKodeTransaksi().equals(kodeLama)
                && !pBaru.isBatal() && "SUKSES".equals(pBaru.getStatus()));
        cek("Kembalian Rp 10.000 & metode TRANSFER",
                pBaru.getKembalian() == 10000.0 && pBaru.getMetode() == MetodeBayar.TRANSFER);
        cek("Status kunjungan SELESAI lagi & stok tetap",
                db.getStatus() == Kunjungan.Status.SELESAI && stok("OB001") == stok1 && stok("OB002") == stok2);

        layanan.muatUlang();
        long baris = layanan.getRiwayatTransaksi().stream()
                .filter(x -> x.getNomorAntrean().equals(nomor)).count();
        Kunjungan db2 = cariKunjungan(nomor);
        cek("Hanya ada satu baris pembayaran untuk kunjungan tersebut", baris == 1);
        cek("Data akhir: SELESAI, TRANSFER, kode transaksi baru",
                db2.getStatus() == Kunjungan.Status.SELESAI && db2.getPembayaran() != null
                        && db2.getPembayaran().getMetode() == MetodeBayar.TRANSFER
                        && pBaru.getKodeTransaksi().equals(db2.getPembayaran().getKodeTransaksi()));
    }

    // ---------- BB-11 ----------

    private static void bb11() throws IOException {
        Kunjungan k1 = siapkanKunjunganSiapBayar();
        Pembayaran p1 = layanan.bayar(k1, MetodeBayar.CASH, k1.getTotalTagihan());
        Kunjungan k2 = siapkanKunjunganSiapBayar();
        Pembayaran p2 = layanan.bayar(k2, MetodeBayar.CASH, k2.getTotalTagihan());
        layanan.batalkanTransaksi(p2.getKodeTransaksi(), KasirService.ModeBatal.RETUR_OBAT);
        masuk("kasir", "kasir123");
        String nomor1 = k1.getNomorAntrean();
        String nomor2 = k2.getNomorAntrean();
        LocalDate hari = LocalDate.now();

        ditolak("Periode terbalik (mulai > akhir) ditolak", IllegalArgumentException.class, "tidak boleh setelah",
                () -> layanan.validasiPeriode(hari, hari.minusDays(1)));
        ditolak("Tanggal mulai null ditolak", IllegalArgumentException.class, "wajib diisi",
                () -> layanan.validasiPeriode(null, hari));
        ditolak("Tanggal akhir null ditolak", IllegalArgumentException.class, "wajib diisi",
                () -> layanan.validasiPeriode(hari, null));

        LocalDate kosong = LocalDate.of(2000, 1, 1);
        cek("Periode kosong tidak berisi transaksi", layanan.getRiwayatPeriode(kosong, kosong).isEmpty());
        StatistikTransaksi nol = layanan.getRingkasanPeriode(kosong, kosong);
        cek("Ringkasan periode kosong = 0 transaksi, Rp 0", nol.getTotalTransaksi() == 0 && nol.getTotalOmzet() == 0.0);
        File csvKosong = folderUji.resolve("ekspor-kosong.csv").toFile();
        File pdfKosong = folderUji.resolve("ekspor-kosong.pdf").toFile();
        ditolak("Ekspor CSV periode kosong ditolak", IllegalArgumentException.class, "Tidak ada data",
                () -> layanan.eksporLaporanCsv(kosong, kosong, csvKosong));
        ditolak("Ekspor PDF periode kosong ditolak", IllegalArgumentException.class, "Tidak ada data",
                () -> layanan.eksporLaporanPdf(kosong, kosong, pdfKosong));
        cek("Berkas CSV/PDF kosong tidak dibuat", !csvKosong.exists() && !pdfKosong.exists());

        List<Kunjungan> isi = layanan.getRiwayatPeriode(hari, hari);
        cek("Periode hari ini (mulai = akhir) berisi data", !isi.isEmpty());
        cek("Transaksi sukses & BATAL sama-sama tampil di riwayat periode",
                isi.stream().anyMatch(x -> x.getNomorAntrean().equals(nomor1) && !x.getPembayaran().isBatal())
                        && isi.stream().anyMatch(x -> x.getNomorAntrean().equals(nomor2) && x.getPembayaran().isBatal()));
        StatistikTransaksi ring = layanan.getRingkasanPeriode(hari, hari);
        int jumlahNonBatal = (int) isi.stream().filter(x -> !x.getPembayaran().isBatal()).count();
        double omzet = isi.stream().filter(x -> !x.getPembayaran().isBatal())
                .mapToDouble(x -> x.getPembayaran().getTagihan()).sum();
        cek("Ringkasan periode = transaksi non-BATAL", ring.getTotalTransaksi() == jumlahNonBatal
                && Math.abs(ring.getTotalOmzet() - omzet) < 0.01);
        cek("Ringkasan tidak menghitung transaksi BATAL", ring.getTotalTransaksi() < isi.size());
        StatistikTransaksi stat = layanan.getStatistikTransaksi();
        cek("Statistik transaksi global = ringkasan periode hari ini", stat.getTotalTransaksi() == ring.getTotalTransaksi()
                && Math.abs(stat.getTotalOmzet() - ring.getTotalOmzet()) < 0.01);

        File csv = folderUji.resolve("laporan-uji.csv").toFile();
        layanan.eksporLaporanCsv(hari, hari, csv);
        String teks = Files.readString(csv.toPath(), StandardCharsets.UTF_8);
        cek("CSV dibuat dan berisi header", csv.isFile() && csv.length() > 0
                && teks.contains("Kode Transaksi,Waktu,No. Antrean,Pasien,Poli,Jenis,Metode,Total,Status"));
        cek("CSV memuat transaksi SUKSES dan BATAL", teks.contains(p1.getKodeTransaksi())
                && teks.contains(p2.getKodeTransaksi()) && teks.contains(",SUKSES")
                && teks.contains(",BATAL"));
        cek("CSV memuat ringkasan jumlah & omzet", teks.contains("Jumlah transaksi (tidak batal)," + ring.getTotalTransaksi())
                && teks.contains("Total omzet," + Math.round(ring.getTotalOmzet())));

        File pdf = folderUji.resolve("laporan-uji.pdf").toFile();
        layanan.eksporLaporanPdf(hari, hari, pdf);
        byte[] isiPdf = Files.readAllBytes(pdf.toPath());
        cek("PDF dibuat dan berheader %PDF", pdf.isFile() && isiPdf.length > 100
                && "%PDF".equals(new String(isiPdf, 0, 4, StandardCharsets.ISO_8859_1)));

        ditolak("Ekspor dengan periode terbalik ditolak", IllegalArgumentException.class, "tidak boleh setelah",
                () -> layanan.eksporLaporanCsv(hari, hari.minusDays(1), folderUji.resolve("x.csv").toFile()));
    }

    // ---------- BB-12 ----------

    private static void bb12() {
        masuk("finance", "finance123");
        LocalDate hari = LocalDate.now();
        int awal = layanan.getDaftarPengeluaran().size();
        Pengeluaran e = layanan.tambahPengeluaran(hari, KategoriPengeluaran.OPERASIONAL,
                "  Listrik Januari  ", "250.000");
        cek("Tambah pengeluaran valid berhasil", e != null && layanan.getDaftarPengeluaran().size() == awal + 1);
        cek("Nominal '250.000' terbaca 250000", e.getJumlah() == 250000.0);
        cek("Keterangan dirapikan & kategori benar", "Listrik Januari".equals(e.getKeterangan())
                && e.getKategori() == KategoriPengeluaran.OPERASIONAL);
        cek("Pengeluaran muncul di daftar", layanan.getDaftarPengeluaran().contains(e));
        cek("Total pengeluaran hari ini = 250000", layanan.getTotalPengeluaran(hari, hari) == 250000.0);

        ditolak("Nominal '-50.000' ditolak", IllegalArgumentException.class, "harus lebih dari 0",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.OPERASIONAL, "Koreksi", "-50.000"));
        ditolak("Nominal 'abc' ditolak", IllegalArgumentException.class, "harus lebih dari 0",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", "abc"));
        ditolak("Nominal kosong ditolak", IllegalArgumentException.class, "harus lebih dari 0",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", ""));
        ditolak("Nominal '0' ditolak (boundary)", IllegalArgumentException.class, "harus lebih dari 0",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", "0"));
        ditolak("Nominal NaN ditolak (salah format)", IllegalArgumentException.class, "harus lebih dari 0",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", Double.NaN));
        ditolak("Nominal Infinity ditolak (salah format)", IllegalArgumentException.class, "harus lebih dari 0",
                () -> layanan.tambahPengeluaran(hari, KategoriPengeluaran.GAJI, "Gaji", Double.POSITIVE_INFINITY));
        ditolak("Tanggal pengeluaran null ditolak", IllegalArgumentException.class, "Tanggal pengeluaran wajib diisi",
                () -> layanan.tambahPengeluaran((LocalDate) null, KategoriPengeluaran.GAJI, "Gaji", 100000.0));
        ditolak("Kategori pengeluaran null ditolak", IllegalArgumentException.class, "Kategori pengeluaran wajib dipilih",
                () -> layanan.tambahPengeluaran(hari, null, "Gaji", 100000.0));
        cek("Input tidak valid tidak menambah pengeluaran",
                layanan.getDaftarPengeluaran().size() == awal + 1
                        && layanan.getTotalPengeluaran(hari, hari) == 250000.0);

        double pemasukan = layanan.getTotalPemasukan(hari, hari);
        double layananPoli = layanan.getPendapatanLayanan(hari, hari);
        double obatPoli = layanan.getPendapatanObat(hari, hari);
        StatistikTransaksi ring = layanan.getRingkasanPeriode(hari, hari);
        cek("Pemasukan = pendapatan layanan + pendapatan obat",
                pemasukan > 0 && Math.abs(pemasukan - (layananPoli + obatPoli)) < 0.01);
        cek("Total pemasukan = omzet ringkasan periode (tanpa BATAL)",
                Math.abs(pemasukan - ring.getTotalOmzet()) < 0.01);
        cek("Jumlah transaksi keuangan = transaksi non-BATAL",
                layanan.getJumlahTransaksi(hari, hari) == ring.getTotalTransaksi());
        cek("Laba bersih = pemasukan - pengeluaran saat pengeluaran > 0",
                Math.abs(FinanceService.labaBersih(pemasukan, 250000, false) - (pemasukan - 250000)) < 0.01);
        cek("Laba bersih = 0 untuk periode mingguan", FinanceService.labaBersih(pemasukan, 250000, true) == 0.0);
        cek("Laba bersih = 0 bila pengeluaran 0", FinanceService.labaBersih(pemasukan, 0, false) == 0.0);
        cek("Peta pemasukan harian hari ini = total pemasukan",
                Math.abs(layanan.getPemasukanHarian(hari, hari).getOrDefault(hari, 0.0) - pemasukan) < 0.01);
        cek("Peta pengeluaran harian hari ini = total pengeluaran",
                layanan.getPengeluaranHarian(hari, hari).getOrDefault(hari, 0.0) == 250000.0);

        layanan.muatUlang();
        cek("Pengeluaran tersimpan di database",
                layanan.getDaftarPengeluaran().stream().anyMatch(x -> x.getId().equals(e.getId())));
    }
}
