package com.medicare.service;

import com.medicare.db.PenyimpananData;
import com.medicare.model.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Pintu depan lapisan Service untuk tampilan (UI). Kelas ini tidak berisi aturan bisnis: ia hanya merakit
 * data dan meneruskan panggilan ke service per tugas:
 * {@link AuthService}, {@link DokterService}, {@link PendaftaranService}, {@link PemeriksaanService},
 * {@link ObatService}, dan {@link KasirService}.
 * Tidak ada java.sql, java.io, maupun java.nio di sini; penyimpanan ditangani {@link PenyimpananData} (lapisan DAO).
 */
public class KlinikService {
    private final PenyimpananData penyimpanan;
    private final KonteksKlinik konteks;
    private final AuthService auth;
    private final DokterService dokter;
    private final PendaftaranService pendaftaran;
    private final PemeriksaanService pemeriksaan;
    private final ObatService obat;
    private final KasirService kasir;
    private final FinanceService finance;

    /** Database utama dapat dipilih dengan -Dmedicore.db=/lokasi/medicare.db */
    public KlinikService() {
        penyimpanan = new PenyimpananData();
        DataKlinik data = penyimpanan.muat();
        boolean dataBaru = data == null;
        if (dataBaru) {
            // Pertama kali dijalankan: buat data awal (akun demo, dokter, obat).
            data = new DataKlinik();
            DataAwalKlinik.isi(data);
            penyimpanan.simpanDataAwal(data);
        }
        konteks = new KonteksKlinik(data, penyimpanan);
        auth = new AuthService(konteks);
        dokter = new DokterService(konteks);
        pendaftaran = new PendaftaranService(konteks, (poli, d) -> dokter.getDokterBertugas(poli).contains(d));
        pemeriksaan = new PemeriksaanService(konteks, dokter);
        obat = new ObatService(konteks);
        kasir = new KasirService(konteks);
        finance = new FinanceService(konteks);

        // Data lama: lengkapi NIK akun demo. Disimpan lewat DAO agar tidak menulis snapshot penuh.
        if (!dataBaru && DataAwalKlinik.lengkapiNikAkunDemo(data)) {
            auth.simpanSemuaAkunKeDatabase();
            konteks.simpanBerkas();
        }
    }

    // ---------- Status penyimpanan ----------
    /** Mengembalikan true jika sistem saat ini terhubung langsung ke database SQLite. */
    public boolean isMenggunakanDatabase() { return penyimpanan.isMenggunakanDatabase(); }

    /** Dipanggil UI agar kegagalan menyimpan ditampilkan ke pengguna. */
    public void setPenangananErrorSimpan(Consumer<String> handler) { penyimpanan.setPenangananError(handler); }

    /** Pesan jika file data lama rusak saat dimuat; null jika normal. */
    public String getPeringatanMuat() { return penyimpanan.getPeringatanMuat(); }

    public String getLokasiData() { return penyimpanan.getLokasiFile(); }

    /**
     * Memuat ulang seluruh data dari SQLite ke memori.
     * Dipakai setelah ada pendaftaran dari web, supaya data baru langsung terlihat tanpa restart.
     * @return false bila tidak ada data yang bisa dimuat.
     */
    public boolean muatUlang() {
        DataKlinik baru = penyimpanan.muat();
        if (baru == null) return false;

        DataKlinik lama = konteks.data;
        lama.getDaftarUser().clear();
        lama.getDaftarUser().addAll(baru.getDaftarUser());
        lama.getDaftarDokter().clear();
        lama.getDaftarDokter().addAll(baru.getDaftarDokter());
        lama.getDaftarObat().clear();
        lama.getDaftarObat().addAll(baru.getDaftarObat());
        lama.getDaftarPasien().clear();
        lama.getDaftarPasien().addAll(baru.getDaftarPasien());
        lama.getDaftarKunjungan().clear();
        lama.getDaftarKunjungan().addAll(baru.getDaftarKunjungan());
        lama.getDaftarPenggantian().clear();
        lama.getDaftarPenggantian().addAll(baru.getDaftarPenggantian());
        lama.getDaftarPengeluaran().clear();
        lama.getDaftarPengeluaran().addAll(baru.getDaftarPengeluaran());
        lama.getCounterAntrean().clear();
        lama.getCounterAntrean().putAll(baru.getCounterAntrean());
        lama.setCounterRM(baru.getCounterRM());
        lama.setCounterTransaksi(baru.getCounterTransaksi());
        return true;
    }

    // ---------- Login ----------
    public User login(String username, String password) { return auth.login(username, password); }

    public void logout() { auth.logout(); }

    /** Pengguna yang sedang login (sesi aktif), atau null jika belum login. */
    public User getPenggunaAktif() { return auth.penggunaAktif(); }

    /** Pengecekan hak akses terpusat di lapisan Service (defense-in-depth). */
    private void wajibPeran(String aksi, Role... peran) { auth.sesi().wajibPeran(aksi, peran); }

    public boolean isUsernameDipakai(String username) { return auth.usernameDipakai(username); }

    public void resetPasswordMandiri(String username, String nik, String passwordBaru) {
        auth.resetPasswordMandiri(username, nik, passwordBaru);
    }

    // ---------- Dokter, jadwal, dan penggantian ----------
    public List<Dokter> getDaftarDokter() { return dokter.getDaftarDokter(); }
    public List<PenggantianDokter> getDaftarPenggantian() { return dokter.getDaftarPenggantian(); }
    public Set<Poli> getPoliBertugas(Dokter d, LocalDate tgl) { return dokter.getPoliBertugas(d, tgl); }
    public boolean isBerhalangan(Dokter d, LocalDate tgl) { return dokter.isBerhalangan(d, tgl); }
    public List<Dokter> getDokterBertugas(Poli poli) { return dokter.getDokterBertugas(poli); }
    public String getStatusHariIni(Dokter d) { return dokter.getStatusHariIni(d); }
    public User getAkunDokter(Dokter d) { return dokter.getAkunDokter(d); }
    /** Username login otomatis dari nama dokter (unik, maksimal 24 karakter). */
    public String usernameOtomatis(String nama) { return dokter.usernameOtomatis(nama); }

    public Dokter tambahDokterBaru(String nama, String nik, String noHp, Poli poli, String jadwal,
                                   String username, String password) {
        wajibPeran("menambah dokter", Role.ADMIN);
        return dokter.tambahDokterBaru(nama, nik, noHp, poli, jadwal, username, password);
    }

    public void resetPasswordDokter(Dokter d, String passwordBaru) {
        wajibPeran("reset password dokter", Role.ADMIN);
        dokter.resetPasswordDokter(d, passwordBaru);
    }
    public void ubahDokter(Dokter d, String nama, String noHp, Poli poli, String jadwal) {
        wajibPeran("mengubah data dokter", Role.ADMIN);
        dokter.ubahDokter(d, nama, noHp, poli, jadwal);
    }
    public void hapusDokter(Dokter d) {
        wajibPeran("menghapus dokter", Role.ADMIN);
        dokter.hapusDokter(d);
    }

    public PenggantianDokter gantiDokter(Dokter asal, Dokter pengganti, LocalDate tanggal, String alasan) {
        wajibPeran("mengatur pengganti dokter", Role.ADMIN);
        return dokter.gantiDokter(asal, pengganti, tanggal, alasan);
    }

    public void batalkanPenggantian(PenggantianDokter pg) {
        wajibPeran("membatalkan penggantian dokter", Role.ADMIN);
        dokter.batalkanPenggantian(pg);
    }

    // ---------- Pendaftaran ----------
    public Kunjungan daftarPasien(String nama, String nik, String noHp, String alamat, String keluhan,
                                  boolean bpjs, String noBPJS, Poli poli, Dokter d) {
        wajibPeran("mendaftarkan pasien", Role.ADMIN);
        return pendaftaran.daftarPasien(nama, nik, noHp, alamat, keluhan, bpjs, noBPJS, poli, d);
    }

    public List<Kunjungan> getDaftarKunjungan() { return pendaftaran.getDaftarKunjungan(); }
    public List<Kunjungan> getKunjunganByStatus(Kunjungan.Status status) { return pendaftaran.getKunjunganByStatus(status); }
    public List<Kunjungan> cari(String kata) { return pendaftaran.cari(kata); }
    /** Penanda ringan untuk mendeteksi pendaftaran baru di database (mis. dari web); null bila tidak tersedia. */
    public String penandaPerubahanKunjungan() { return pendaftaran.penandaPerubahan(); }

    // ---------- Pemeriksaan (dokter) ----------
    public List<Kunjungan> getAntreanDokter(Dokter d) { return pemeriksaan.getAntreanDokter(d); }
    public void panggilPasien(Kunjungan k, Dokter d) {
        wajibPeran("memanggil pasien", Role.DOKTER, Role.ADMIN);
        pemeriksaan.panggilPasien(k, d);
    }
    public void simpanPemeriksaan(Kunjungan k, Pemeriksaan p, Dokter d) {
        wajibPeran("menyimpan pemeriksaan", Role.DOKTER, Role.ADMIN);
        pemeriksaan.simpanPemeriksaan(k, p, d);
    }

    /** Simpan pemeriksaan dari input mentah form; validasi dilakukan di Service. */
    public void simpanPemeriksaan(Kunjungan k, String tinggi, String berat, String tensi,
                                  String alergi, String riwayat, String catatan, String diagnosis,
                                  Resep resep, Dokter d) {
        wajibPeran("menyimpan pemeriksaan", Role.DOKTER, Role.ADMIN);
        pemeriksaan.simpanPemeriksaan(k, tinggi, berat, tensi, alergi, riwayat, catatan, diagnosis, resep, d);
    }

    // ---------- Obat dan apotek ----------
    public List<Obat> getDaftarObat() { return obat.getDaftarObat(); }
    public List<Obat> getObatMenipis() { return obat.getObatMenipis(); }
    public List<RiwayatStok> getRiwayatStok(Obat o) { return obat.getRiwayatStok(o); }

    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal) {
        wajibPeran("menambah obat", Role.APOTEKER, Role.ADMIN);
        return obat.tambahObatBaru(nama, satuan, harga, stokAwal);
    }

    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal, int batasMinimal) {
        wajibPeran("menambah obat", Role.APOTEKER, Role.ADMIN);
        return obat.tambahObatBaru(nama, satuan, harga, stokAwal, batasMinimal);
    }

    public Obat ubahObat(Obat o, String nama, String satuan, double harga, int batasMinimal) {
        wajibPeran("mengubah data obat", Role.APOTEKER, Role.ADMIN);
        return obat.ubahObat(o, nama, satuan, harga, batasMinimal);
    }

    /** Simpan isian form obat (teks mentah); pembacaan angka & validasi ada di Service. */
    public Obat simpanObatDariForm(Obat dipilih, String nama, String satuan,
                                   String batasTeks, String tambahTeks, String hargaTeks) {
        wajibPeran("menyimpan data obat", Role.APOTEKER, Role.ADMIN);
        return obat.simpanDariForm(dipilih, nama, satuan, batasTeks, tambahTeks, hargaTeks);
    }

    public void hapusObat(Obat o) {
        wajibPeran("menghapus obat", Role.APOTEKER, Role.ADMIN);
        obat.hapusObat(o);
    }
    public void tambahStok(Obat o, int jumlah) {
        wajibPeran("menambah stok obat", Role.APOTEKER, Role.ADMIN);
        obat.tambahStok(o, jumlah);
    }
    public void serahkanObat(Kunjungan k, String namaApoteker) {
        wajibPeran("menyerahkan obat", Role.APOTEKER, Role.ADMIN);
        obat.serahkanObat(k, namaApoteker);
    }

    // ---------- Kasir ----------
    public Pembayaran bayar(Kunjungan k, MetodeBayar metode, double jumlah) {
        wajibPeran("memproses pembayaran", Role.KASIR, Role.ADMIN);
        return kasir.bayar(k, metode, jumlah);
    }
    public String buatStruk(Kunjungan k) { return kasir.buatStruk(k); }
    public static String rupiah(double v) { return KasirService.rupiah(v); }
    public void batalkanTransaksi(String kodeTransaksi) {
        batalkanTransaksi(kodeTransaksi, KasirService.ModeBatal.RETUR_OBAT);
    }
    public void batalkanTransaksi(String kodeTransaksi, KasirService.ModeBatal mode) {
        wajibPeran("membatalkan transaksi (void)", Role.KASIR, Role.ADMIN);
        kasir.batalkanTransaksi(kodeTransaksi, mode);
    }
    public List<Kunjungan> getRiwayatTransaksi() { return kasir.getRiwayatTransaksi(); }
    public List<Kunjungan> cariRiwayat(String kata) { return kasir.cariRiwayat(kata); }
    public void validasiPeriode(java.time.LocalDate mulai, java.time.LocalDate akhir) { kasir.validasiPeriode(mulai, akhir); }
    public List<Kunjungan> getRiwayatPeriode(java.time.LocalDate mulai, java.time.LocalDate akhir) { return kasir.getRiwayatPeriode(mulai, akhir); }
    public StatistikTransaksi getRingkasanPeriode(java.time.LocalDate mulai, java.time.LocalDate akhir) { return kasir.getRingkasanPeriode(mulai, akhir); }
    public void eksporLaporanCsv(java.time.LocalDate mulai, java.time.LocalDate akhir, java.io.File berkas) throws java.io.IOException {
        wajibPeran("mengekspor laporan CSV", Role.KASIR, Role.FINANCE, Role.ADMIN);
        kasir.eksporLaporanCsv(mulai, akhir, berkas);
    }
    public void eksporLaporanPdf(java.time.LocalDate mulai, java.time.LocalDate akhir, java.io.File berkas) throws java.io.IOException {
        wajibPeran("mengekspor laporan PDF", Role.KASIR, Role.FINANCE, Role.ADMIN);
        kasir.eksporLaporanPdf(mulai, akhir, berkas);
    }
    public StatistikTransaksi getStatistikTransaksi() { return kasir.getStatistikTransaksi(); }
    public StatistikKlinik getStatistikKlinik() { return kasir.getStatistikKlinik(); }
    public LabaRugiData getLaporanLabaRugi() { return kasir.getLaporanLabaRugi(); }

    // ---------- Finance / pengeluaran ----------
    public java.util.List<Pengeluaran> getDaftarPengeluaran() { return finance.getDaftarPengeluaran(); }
    public java.util.List<Pengeluaran> getPengeluaranAntara(LocalDate dari, LocalDate sampai) {
        return finance.getPengeluaranAntara(dari, sampai);
    }
    public Pengeluaran tambahPengeluaran(LocalDate tanggal, KategoriPengeluaran kategori,
                                         String keterangan, double jumlah) {
        wajibPeran("mencatat pengeluaran", Role.FINANCE, Role.ADMIN);
        return finance.tambahPengeluaran(tanggal, kategori, keterangan, jumlah);
    }
    /** Simpan pengeluaran dari isian teks form; pembacaan nominal ada di Service. */
    public Pengeluaran tambahPengeluaran(LocalDate tanggal, KategoriPengeluaran kategori,
                                         String keterangan, String jumlahTeks) {
        wajibPeran("mencatat pengeluaran", Role.FINANCE, Role.ADMIN);
        return finance.tambahPengeluaran(tanggal, kategori, keterangan, jumlahTeks);
    }
    /** Membaca nominal rupiah dari isian teks bebas. */
    public static double bacaUang(String teks) { return KasirService.bacaUang(teks); }
    public double getTotalPengeluaran(LocalDate dari, LocalDate sampai) {
        return finance.getTotalPengeluaran(dari, sampai);
    }
    public double getTotalPemasukan(LocalDate dari, LocalDate sampai) {
        return finance.getTotalPemasukan(dari, sampai);
    }
    public int getJumlahTransaksi(LocalDate dari, LocalDate sampai) {
        return finance.getJumlahTransaksi(dari, sampai);
    }
    public double getPendapatanLayanan(LocalDate dari, LocalDate sampai) {
        return finance.getPendapatanLayanan(dari, sampai);
    }
    public double getPendapatanObat(LocalDate dari, LocalDate sampai) {
        return finance.getPendapatanObat(dari, sampai);
    }
    public java.util.Map<LocalDate, Double> getPemasukanHarian(LocalDate dari, LocalDate sampai) {
        return finance.pemasukanHarian(dari, sampai);
    }
    public java.util.Map<LocalDate, Double> getPengeluaranHarian(LocalDate dari, LocalDate sampai) {
        return finance.pengeluaranHarian(dari, sampai);
    }
    public java.util.Map<KategoriPengeluaran, Double> getPengeluaranPerKategori(LocalDate dari, LocalDate sampai) {
        return finance.pengeluaranPerKategori(dari, sampai);
    }
}
