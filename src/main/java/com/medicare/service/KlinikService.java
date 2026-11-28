package com.medicare.service;

import com.medicare.db.KoneksiDatabase;
import com.medicare.db.PenyimpananDatabase;
import com.medicare.db.TransaksiDAO;
import com.medicare.model.*;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Logika bisnis MEDICORE.
 * Data disimpan ke file (lihat {@link Penyimpanan}) setiap kali ada perubahan, sehingga tetap ada
 * setelah aplikasi ditutup. Database menyusul.
 */
public class KlinikService {
    private static final Pattern POLA_USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,30}");
    private static final int MIN_PASSWORD = 6;
    private static final int MAKS_PERCOBAAN_RESET = 5;
    private static final long KUNCI_RESET_MS = 5 * 60 * 1000L;
    private static final String NIK_APOTEKER_DEMO = "3301000000000007";
    private static final String NIK_KASIR_DEMO = "3301000000000008";
    private static final DateTimeFormatter FORMAT_TANGGAL = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final Penyimpanan penyimpanan;
    private final PenyimpananDatabase penyimpananDb = new PenyimpananDatabase();
    private final TransaksiDAO transaksiDAO = new TransaksiDAO();
    private boolean menggunakanDatabase = false;
    private DataKlinik data;
    private String peringatanMuat;
    private final Map<String, PercobaanReset> percobaanReset = new HashMap<>();
    private Consumer<String> penangananErrorSimpan = msg -> System.err.println(msg);

    public KlinikService() { this(Penyimpanan.lokasiDefault()); }

    public KlinikService(Path fileData) {
        penyimpanan = new Penyimpanan(fileData);

        // 1. Coba hubungkan ke SQLite
        if (KoneksiDatabase.isTersedia()) {
            try {
                if (penyimpananDb.adaData()) {
                    data = penyimpananDb.muat();
                    menggunakanDatabase = true;
                } else if (penyimpanan.ada()) {
                    // Migrasi otomatis dari file lokal yang sudah ada ke SQLite
                    try {
                        data = penyimpanan.muat();
                        lengkapiNikAkunDemo();
                        penyimpananDb.simpan(data);
                        menggunakanDatabase = true;
                    } catch (Exception ex) {
                        data = null;
                    }
                }
            } catch (SQLException e) {
                System.err.println("Gagal memuat data dari SQLite, beralih ke penyimpanan file: " + e.getMessage());
                data = null;
            }
        }

        // 2. Jika SQLite belum ada data, gunakan penyimpanan file jika ada
        if (data == null && penyimpanan.ada()) {
            try {
                data = penyimpanan.muat();
            } catch (IOException | ClassNotFoundException | RuntimeException e) {
                data = null;
                try {
                    Path bak = penyimpanan.amankanFileRusak();
                    peringatanMuat = "File data tidak dapat dibaca (" + e.getMessage() + ").\n"
                            + "File lama dipindahkan ke:\n" + bak + "\nAplikasi dimulai dengan data awal.";
                } catch (IOException ex) {
                    peringatanMuat = "File data tidak dapat dibaca dan tidak bisa diamankan: " + ex.getMessage();
                }
            }
        }

        // 3. Jika data masih kosong, buat data awal
        if (data == null) {
            data = new DataKlinik();
            seedDokterDanUser();
            seedObat();
            if (KoneksiDatabase.isTersedia()) {
                try {
                    penyimpananDb.simpan(data);
                    menggunakanDatabase = true;
                } catch (SQLException ignored) {}
            }
            simpan();
        } else {
            lengkapiNikAkunDemo();
        }
    }

    /** Mengembalikan true jika sistem saat ini terhubung langsung ke database SQLite. */
    public boolean isMenggunakanDatabase() { return menggunakanDatabase; }

    /** File data lama belum punya NIK untuk akun apoteker/kasir demo; isi agar lupa password bisa dipakai. */
    private void lengkapiNikAkunDemo() {
        boolean berubah = false;
        for (User u : data.getDaftarUser()) {
            if (u.getRole() == Role.DOKTER || u.punyaNik()) continue;
            if (u.getRole() == Role.APOTEKER && u.getUsername().equals("apoteker")) { u.setNik(NIK_APOTEKER_DEMO); berubah = true; }
            if (u.getRole() == Role.KASIR && u.getUsername().equals("kasir")) { u.setNik(NIK_KASIR_DEMO); berubah = true; }
        }
        if (berubah) simpan();
    }

    // ---------- Penyimpanan ----------
    private void simpan() {
        if (menggunakanDatabase) {
            try {
                penyimpananDb.simpan(data);
            } catch (SQLException e) {
                penangananErrorSimpan.accept("Data gagal disimpan ke SQLite:\n" + e.getMessage());
            }
        }
        try {
            penyimpanan.simpan(data);
        } catch (IOException e) {
            if (!menggunakanDatabase) {
                penangananErrorSimpan.accept("Data gagal disimpan ke " + penyimpanan.getFile() + ":\n" + e.getMessage());
            }
        }
    }

    /** Dipanggil UI agar kegagalan menyimpan ditampilkan ke pengguna. */
    public void setPenangananErrorSimpan(Consumer<String> handler) { this.penangananErrorSimpan = handler; }

    /** Pesan jika file data lama rusak saat dimuat; null jika normal. */
    public String getPeringatanMuat() { return peringatanMuat; }

    public Path getLokasiData() { return penyimpanan.getFile(); }

    // ---------- Data awal (hanya saat pertama kali dijalankan) ----------
    private void seedDokterDanUser() {
        seedDokter("dr. Budi", "3301000000000001", "08111111111", Poli.ANAK, "Senin-Rabu 13:00-16:00", "budi");
        seedDokter("dr. Rina", "3301000000000002", "08222222222", Poli.IBU_HAMIL, "Senin-Jumat 09:00-12:00", "rina");
        seedDokter("dr. Hendra", "3301000000000003", "08333333333", Poli.THT, "Selasa-Kamis 10:00-14:00", "hendra");
        seedDokter("dr. Dewi", "3301000000000004", "08444444444", Poli.GIGI, "Kamis-Sabtu 09:00-13:00", "dewi");
        seedDokter("dr. Sari", "3301000000000005", "08555555555", Poli.UMUM, "Senin-Jumat 08:00-12:00", "sari");
        seedDokter("dr. Andi", "3301000000000006", "08666666666", Poli.UMUM, "Senin-Jumat 13:00-17:00", "andi");
        data.daftarUser.add(new User("admin", "admin123", "Admin Pendaftaran", Role.ADMIN, null));
        User apoteker = new User("apoteker", "apoteker123", "Apoteker Klinik", Role.APOTEKER, null);
        apoteker.setNik(NIK_APOTEKER_DEMO);
        data.daftarUser.add(apoteker);
        User kasir = new User("kasir", "kasir123", "Kasir Klinik", Role.KASIR, null);
        kasir.setNik(NIK_KASIR_DEMO);
        data.daftarUser.add(kasir);
    }

    private void seedDokter(String nama, String nik, String hp, Poli poli, String jadwal, String username) {
        Dokter d = new Dokter(nama, nik, hp, poli, jadwal);
        data.daftarDokter.add(d);
        data.daftarUser.add(new User(username, "dokter123", nama, Role.DOKTER, d));
    }

    private void seedObat() {
        data.daftarObat.add(new Obat("OB001", "Paracetamol 500 mg", "tablet", 1000, 200));
        data.daftarObat.add(new Obat("OB002", "Amoxicillin 500 mg", "kapsul", 2500, 100));
        data.daftarObat.add(new Obat("OB003", "Ibuprofen 400 mg", "tablet", 1500, 80));
        data.daftarObat.add(new Obat("OB004", "Cetirizine 10 mg", "tablet", 1200, 60));
        data.daftarObat.add(new Obat("OB005", "Vitamin C 500 mg", "tablet", 800, 150));
        data.daftarObat.add(new Obat("OB006", "Asam Folat 400 mcg", "tablet", 700, 120));
        data.daftarObat.add(new Obat("OB007", "Sirup Paracetamol Anak", "botol", 18000, 30));
        data.daftarObat.add(new Obat("OB008", "Obat Kumur Antiseptik", "botol", 22000, 25));
        data.daftarObat.add(new Obat("OB009", "Dekongestan", "tablet", 1800, 5));
        data.daftarObat.add(new Obat("OB010", "Antasida", "tablet", 900, 90));
    }

    // ---------- Akses data ----------
    public List<Dokter> getDaftarDokter() { return Collections.unmodifiableList(data.daftarDokter); }
    /** Obat dengan stok menipis (<= {@value Obat#BATAS_MENIPIS}), yang paling sedikit lebih dulu. */
    public List<Obat> getObatMenipis() {
        List<Obat> r = new ArrayList<>();
        for (Obat o : data.daftarObat) if (o.isMenipis()) r.add(o);
        r.sort(Comparator.comparingInt(Obat::getStok).thenComparing(Obat::getNama));
        return r;
    }

    public List<Obat> getDaftarObat() { return Collections.unmodifiableList(data.daftarObat); }
    public List<Kunjungan> getDaftarKunjungan() { return Collections.unmodifiableList(data.daftarKunjungan); }
    public List<PenggantianDokter> getDaftarPenggantian() { return Collections.unmodifiableList(data.daftarPenggantian); }

    public List<Kunjungan> getKunjunganByStatus(Kunjungan.Status status) {
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) if (k.getStatus() == status) r.add(k);
        return r;
    }

    public List<Kunjungan> getRiwayatTransaksi() {
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) if (k.getPembayaran() != null) r.add(k);
        return r;
    }

    // ---------- Tugas dokter per hari (termasuk penggantian) ----------
    private static LocalDate hariIni() { return LocalDate.now(); }

    /** Poli yang menjadi tugas dokter pada tanggal tertentu: poli sendiri (kecuali berhalangan) + poli dokter yang digantikan. */
    private Set<Poli> poliBertugas(Dokter d, LocalDate tgl, Collection<PenggantianDokter> daftar) {
        Set<Poli> r = EnumSet.noneOf(Poli.class);
        boolean berhalangan = false;
        for (PenggantianDokter p : daftar) {
            if (!p.getTanggal().equals(tgl)) continue;
            if (p.getDokterAsal() == d) berhalangan = true;
            if (p.getDokterPengganti() == d) r.add(p.getDokterAsal().getPoli());
        }
        if (!berhalangan) r.add(d.getPoli());
        return r;
    }

    public Set<Poli> getPoliBertugas(Dokter d, LocalDate tgl) { return poliBertugas(d, tgl, data.daftarPenggantian); }

    public boolean isBerhalangan(Dokter d, LocalDate tgl) {
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(tgl) && p.getDokterAsal() == d) return true;
        return false;
    }

    /** Dokter yang bertugas melayani sebuah poli hari ini (dokter yang berhalangan tidak termasuk, pengganti termasuk). */
    public List<Dokter> getDokterBertugas(Poli poli) {
        List<Dokter> r = new ArrayList<>();
        for (Dokter d : data.daftarDokter) if (getPoliBertugas(d, hariIni()).contains(poli)) r.add(d);
        return r;
    }

    /** Status dokter hari ini untuk ditampilkan di tabel admin. */
    public String getStatusHariIni(Dokter d) {
        LocalDate t = hariIni();
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(t) && p.getDokterAsal() == d)
                return "Berhalangan - digantikan " + p.getDokterPengganti().getNama();
        List<String> digantikan = new ArrayList<>();
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(t) && p.getDokterPengganti() == d) digantikan.add(p.getDokterAsal().getNama());
        return digantikan.isEmpty() ? "Bertugas" : "Bertugas (menggantikan " + String.join(", ", digantikan) + ")";
    }

    /** Antrean pemeriksaan yang boleh dilihat dokter: hanya poli yang menjadi tugasnya hari ini. */
    public List<Kunjungan> getAntreanDokter(Dokter dokter) {
        Set<Poli> polis = getPoliBertugas(dokter, hariIni());
        List<Kunjungan> r = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN && polis.contains(k.getPoli())) r.add(k);
        }
        return r;
    }

    // ---------- Login ----------
    public User login(String username, String password) {
        for (User u : data.daftarUser) if (u.cocok(username, password)) return u;
        return null;
    }

    // ---------- Lupa password (mandiri) ----------
    private static final class PercobaanReset {
        int gagal;
        long kunciSampai;
    }

    /**
     * Lupa password oleh dokter, apoteker, atau kasir. Identitas diverifikasi dengan username + NIK.
     * Setelah {@value #MAKS_PERCOBAAN_RESET} kali gagal, username tersebut dikunci 5 menit.
     * Pesan gagal sengaja seragam agar tidak membocorkan username mana yang ada.
     */
    public synchronized void resetPasswordMandiri(String username, String nik, String passwordBaru) {
        username = username == null ? "" : username.trim();
        PercobaanReset p = percobaanReset.computeIfAbsent(username.toLowerCase(), k -> new PercobaanReset());
        long sekarang = System.currentTimeMillis();
        if (p.kunciSampai > sekarang) {
            long menit = (p.kunciSampai - sekarang + 59_999) / 60_000;
            throw new IllegalArgumentException("Terlalu banyak percobaan gagal. Coba lagi dalam " + menit + " menit.");
        }
        User u = null;
        for (User x : data.daftarUser) if (x.getUsername().equalsIgnoreCase(username)) { u = x; break; }
        boolean valid = u != null && u.getRole() != Role.ADMIN && u.cocokNik(nik);
        if (!valid) {
            if (++p.gagal >= MAKS_PERCOBAAN_RESET) { p.gagal = 0; p.kunciSampai = sekarang + KUNCI_RESET_MS; }
            throw new IllegalArgumentException("Username atau NIK tidak cocok.");
        }
        validasiPassword(passwordBaru);
        u.setPassword(passwordBaru);
        percobaanReset.remove(username.toLowerCase());
        simpan();
    }

    // ---------- Admin: pendaftaran ----------
    public Kunjungan daftarPasien(String nama, String nik, String noHp, String alamat, String keluhan,
                                  boolean bpjs, String noBPJS, Poli poli, Dokter dokter) {
        if (poli == null) throw new IllegalArgumentException("Poli belum dipilih.");
        if (dokter == null) throw new IllegalArgumentException("Dokter belum dipilih.");
        if (!getDokterBertugas(poli).contains(dokter))
            throw new IllegalArgumentException(dokter.getNama() + " tidak bertugas di " + poli + " hari ini.");
        data.counterRM++;
        String noRM = String.format("RM-%04d", data.counterRM);
        Pasien p = bpjs
                ? new PasienBPJS(noRM, nama, nik, noHp, alamat, keluhan, noBPJS)
                : new PasienReguler(noRM, nama, nik, noHp, alamat, keluhan);
        data.daftarPasien.add(p);

        int no = data.counterAntrean.merge(poli, 1, Integer::sum);
        String kode = String.format("%s-%03d", poli.name().substring(0, 1), no);
        Kunjungan k = new Kunjungan(kode, p, dokter, poli);
        data.daftarKunjungan.add(k);
        simpan();
        return k;
    }

    /** Pencarian data kunjungan/pasien untuk Live Search menggunakan query SQL LIKE via DAO. */
    public List<Kunjungan> cari(String kata) {
        if (kata == null || kata.trim().isEmpty()) {
            return getDaftarKunjungan();
        }
        if (menggunakanDatabase) {
            try {
                return transaksiDAO.cariKunjunganDenganLike(kata.trim());
            } catch (SQLException e) {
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

    /** Pencarian data riwayat transaksi untuk Live Search menggunakan query SQL LIKE via DAO. */
    public List<Kunjungan> cariRiwayat(String kata) {
        if (kata == null || kata.trim().isEmpty()) {
            return getRiwayatTransaksi();
        }
        if (menggunakanDatabase) {
            try {
                return transaksiDAO.cariRiwayatDenganLike(kata.trim());
            } catch (SQLException e) {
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

    // ---------- Admin: kelola dokter ----------
    public User getAkunDokter(Dokter d) {
        for (User u : data.daftarUser) if (u.getDokter() == d) return u;
        return null;
    }

    /** Menambah dokter baru sekaligus membuat akun login-nya (username & password ditentukan admin). */
    public Dokter tambahDokterBaru(String nama, String nik, String noHp, Poli poli, String jadwal,
                                   String username, String password) {
        nama = nama == null ? "" : nama.trim();
        nik = nik == null ? "" : nik.trim();
        noHp = noHp == null ? "" : noHp.trim();
        jadwal = jadwal == null ? "" : jadwal.trim();
        username = username == null ? "" : username.trim();

        if (nama.isEmpty()) throw new IllegalArgumentException("Nama dokter wajib diisi.");
        if (!nik.matches("\\d{16}")) throw new IllegalArgumentException("NIK harus 16 digit angka.");
        for (Dokter d : data.daftarDokter)
            if (d.getNik().equals(nik)) throw new IllegalArgumentException("NIK sudah terdaftar atas nama " + d.getNama() + ".");
        if (!noHp.isEmpty() && !noHp.matches("\\d{8,15}")) throw new IllegalArgumentException("No. HP harus 8-15 digit angka.");
        if (poli == null) throw new IllegalArgumentException("Poli wajib dipilih.");
        if (jadwal.isEmpty()) throw new IllegalArgumentException("Jadwal praktik wajib diisi (mis. Senin-Jumat 08:00-12:00).");
        if (!POLA_USERNAME.matcher(username).matches())
            throw new IllegalArgumentException("Username 3-30 karakter: huruf, angka, titik, garis bawah, atau strip.");
        for (User u : data.daftarUser)
            if (u.getUsername().equalsIgnoreCase(username)) throw new IllegalArgumentException("Username \"" + username + "\" sudah dipakai.");
        validasiPassword(password);

        Dokter d = new Dokter(nama, nik, noHp, poli, jadwal);
        data.daftarDokter.add(d);
        data.daftarUser.add(new User(username, password, nama, Role.DOKTER, d));
        simpan();
        return d;
    }

    private void validasiPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD)
            throw new IllegalArgumentException("Password minimal " + MIN_PASSWORD + " karakter.");
    }

    public void resetPasswordDokter(Dokter dokter, String passwordBaru) {
        User u = getAkunDokter(dokter);
        if (u == null) throw new IllegalStateException("Akun untuk " + dokter.getNama() + " tidak ditemukan.");
        validasiPassword(passwordBaru);
        u.setPassword(passwordBaru);
        simpan();
    }

    /** Menghapus dokter beserta akun loginnya. Riwayat kunjungan yang sudah ada tetap tersimpan. */
    public void hapusDokter(Dokter dokter) {
        if (!data.daftarDokter.contains(dokter)) throw new IllegalStateException("Dokter tidak ditemukan.");

        // Pasien yang masih menunggu harus tetap bisa dilayani dokter lain di poli yang sama.
        List<PenggantianDokter> tanpaDokterIni = new ArrayList<>();
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getDokterAsal() != dokter && p.getDokterPengganti() != dokter) tanpaDokterIni.add(p);
        LocalDate hariIni = hariIni();
        Map<Poli, Integer> menunggu = new EnumMap<>(Poli.class);
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN
                    && (k.getDokter() == dokter || k.getDokterPemeriksa() == dokter))
                menunggu.merge(k.getPoli(), 1, Integer::sum);
        }
        for (Map.Entry<Poli, Integer> e : menunggu.entrySet()) {
            boolean adaPengganti = false;
            for (Dokter d : data.daftarDokter)
                if (d != dokter && poliBertugas(d, hariIni, tanpaDokterIni).contains(e.getKey())) { adaPengganti = true; break; }
            if (!adaPengganti)
                throw new IllegalStateException(dokter.getNama() + " tidak bisa dihapus: masih ada " + e.getValue()
                        + " pasien menunggu di " + e.getKey() + " dan tidak ada dokter lain yang bertugas di poli tersebut.\n"
                        + "Tambahkan/atur dokter pengganti atau selesaikan antrean terlebih dahulu.");
        }

        data.daftarPenggantian.removeIf(p -> p.getDokterAsal() == dokter || p.getDokterPengganti() == dokter);
        data.daftarUser.removeIf(u -> u.getDokter() == dokter);
        data.daftarDokter.remove(dokter);
        lepasPanggilanTidakValid();
        simpan();
    }

    // ---------- Admin: penggantian dokter ----------
    /** Dokter A tidak bisa masuk pada tanggal tertentu, praktiknya digantikan dokter B. */
    public PenggantianDokter gantiDokter(Dokter asal, Dokter pengganti, LocalDate tanggal, String alasan) {
        if (asal == null || pengganti == null) throw new IllegalArgumentException("Pilih dokter yang berhalangan dan dokter penggantinya.");
        if (asal == pengganti) throw new IllegalArgumentException("Dokter pengganti harus berbeda dari dokter yang berhalangan.");
        if (asal.getPoli() != pengganti.getPoli())
            throw new IllegalArgumentException("Dokter pengganti harus dari poli yang sama (" + asal.getPoli() + ").");
        if (tanggal == null || tanggal.isBefore(hariIni())) throw new IllegalArgumentException("Tanggal tidak boleh sebelum hari ini.");
        if (isBerhalangan(asal, tanggal))
            throw new IllegalArgumentException(asal.getNama() + " sudah ditandai berhalangan pada " + tanggal.format(FORMAT_TANGGAL) + ".");
        if (isBerhalangan(pengganti, tanggal))
            throw new IllegalArgumentException(pengganti.getNama() + " sendiri berhalangan pada " + tanggal.format(FORMAT_TANGGAL) + ".");
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(tanggal) && p.getDokterPengganti() == asal)
                throw new IllegalArgumentException(asal.getNama() + " sedang menggantikan " + p.getDokterAsal().getNama()
                        + " pada tanggal tersebut. Batalkan penggantian itu terlebih dahulu.");

        PenggantianDokter pg = new PenggantianDokter(asal, pengganti, tanggal, alasan == null ? "" : alasan.trim());
        data.daftarPenggantian.add(pg);
        lepasPanggilanTidakValid();
        simpan();
        return pg;
    }

    public void batalkanPenggantian(PenggantianDokter pg) {
        if (!data.daftarPenggantian.remove(pg)) throw new IllegalStateException("Data penggantian tidak ditemukan.");
        lepasPanggilanTidakValid();
        simpan();
    }

    /** Pasien yang sudah dipanggil dokter yang tidak lagi bertugas di poli itu dikembalikan ke antrean. */
    private void lepasPanggilanTidakValid() {
        LocalDate t = hariIni();
        for (Kunjungan k : data.daftarKunjungan) {
            Dokter pm = k.getDokterPemeriksa();
            if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN || pm == null) continue;
            boolean valid = data.daftarDokter.contains(pm) && getPoliBertugas(pm, t).contains(k.getPoli());
            if (!valid) k.batalPanggil();
        }
    }

    // ---------- Dokter ----------
    public void panggilPasien(Kunjungan k, Dokter dokter) {
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN)
            throw new IllegalStateException("Pasien tidak sedang menunggu pemeriksaan.");
        if (!getPoliBertugas(dokter, hariIni()).contains(k.getPoli()))
            throw new IllegalStateException("Anda tidak bertugas di " + k.getPoli() + " hari ini.");
        Dokter lain = k.getDokterPemeriksa();
        if (lain != null && lain != dokter)
            throw new IllegalStateException("Pasien ini sudah dipanggil oleh " + lain.getNama() + ".");
        k.panggilOleh(dokter);
        simpan();
    }

    public void simpanPemeriksaan(Kunjungan k, Pemeriksaan p, Dokter dokter) {
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN)
            throw new IllegalStateException("Pasien tidak sedang menunggu pemeriksaan.");
        if (!k.isDipanggil() || k.getDokterPemeriksa() != dokter)
            throw new IllegalStateException("Panggil pasien terlebih dahulu.");
        k.setPemeriksaan(p);
        k.setStatus(Kunjungan.Status.MENUNGGU_APOTEK);
        simpan();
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
        if (menggunakanDatabase) {
            try {
                transaksiDAO.serahkanObatAtomik(k, namaApoteker);
            } catch (SQLException e) {
                throw new IllegalStateException("Gagal memproses penyerahan obat di database (rollback): " + e.getMessage(), e);
            }
        }
        for (ItemResep i : resep.getItems()) i.getObat().kurangiStok(i.getJumlah());
        k.setDiserahkanOleh(namaApoteker);
        k.setStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN);
        simpan();
    }

    /** Menambah jenis obat baru ke daftar persediaan; kode dibuat otomatis (OB011, OB012, ...). */
    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal) {
        nama = nama == null ? "" : nama.trim().replaceAll("\\s+", " ");
        satuan = satuan == null ? "" : satuan.trim();
        if (nama.isEmpty()) throw new IllegalArgumentException("Nama obat wajib diisi.");
        if (satuan.isEmpty()) throw new IllegalArgumentException("Satuan wajib diisi (mis. tablet, kapsul, botol).");
        for (Obat o : data.daftarObat)
            if (o.getNama().equalsIgnoreCase(nama))
                throw new IllegalArgumentException("Obat \"" + o.getNama() + "\" sudah ada (" + o.getKode() + "). Gunakan Tambah Stok.");
        if (harga <= 0) throw new IllegalArgumentException("Harga harus lebih dari 0.");
        if (stokAwal < 0) throw new IllegalArgumentException("Stok awal tidak boleh negatif.");
        int maks = 0;
        for (Obat o : data.daftarObat) {
            String k = o.getKode();
            if (k.startsWith("OB") && k.substring(2).matches("\\d+")) maks = Math.max(maks, Integer.parseInt(k.substring(2)));
        }
        Obat baru = new Obat(String.format("OB%03d", maks + 1), nama, satuan, harga, stokAwal);
        data.daftarObat.add(baru);
        simpan();
        return baru;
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
        data.daftarObat.remove(obat);
        simpan();
    }

    public void tambahStok(Obat obat, int jumlah) {
        obat.tambahStok(jumlah);
        simpan();
    }

    // ---------- Kasir ----------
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
        if (menggunakanDatabase) {
            try {
                transaksiDAO.simpanTransaksiBayarAtomik(k, p, data.counterTransaksi);
            } catch (SQLException e) {
                k.setPembayaran(null);
                k.setStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN);
                data.counterTransaksi--;
                throw new IllegalStateException("Gagal memproses transaksi kasir di database (rollback): " + e.getMessage(), e);
            }
        }
        simpan();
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

    public static String rupiah(double v) {
        return NumberFormat.getCurrencyInstance(new Locale("id", "ID")).format(v);
    }

    /**
     * Membatalkan transaksi kasir (Void / Return) dan mengembalikan stok obat ke apotek secara atomik.
     */
    public void batalkanTransaksi(String kodeTransaksi) {
        if (kodeTransaksi == null || kodeTransaksi.trim().isEmpty()) {
            throw new IllegalArgumentException("Kode transaksi tidak valid.");
        }

        // 1. Eksekusi pembatalan atomik dan pengembalian stok di database SQLite via TransaksiDAO
        if (menggunakanDatabase) {
            try {
                transaksiDAO.batalkanTransaksiAtomik(kodeTransaksi.trim());
            } catch (SQLException e) {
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
        simpan();
    }

    /**
     * Mengambil ringkasan statistik (COUNT & SUM) untuk Summary Bar tabel transaksi.
     */
    public StatistikTransaksi getStatistikTransaksi() {
        if (menggunakanDatabase) {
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

    /**
     * Mengambil laporan laba rugi klinik (untuk admin).
     */
    public LabaRugiData getLaporanLabaRugi() {
        if (menggunakanDatabase) {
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
