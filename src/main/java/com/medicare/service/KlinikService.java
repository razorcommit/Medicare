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

    /** Lokasi file cadangan dapat diganti dengan -Dmedicore.data=/lokasi/file.dat */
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
        if (!dataBaru && DataAwalKlinik.lengkapiNikAkunDemo(data)) konteks.simpan();

        auth = new AuthService(konteks);
        dokter = new DokterService(konteks);
        pendaftaran = new PendaftaranService(konteks, (poli, d) -> dokter.getDokterBertugas(poli).contains(d));
        pemeriksaan = new PemeriksaanService(konteks, dokter);
        obat = new ObatService(konteks);
        kasir = new KasirService(konteks);
        finance = new FinanceService(konteks);
    }

    // ---------- Status penyimpanan ----------
    /** Mengembalikan true jika sistem saat ini terhubung langsung ke database SQLite. */
    public boolean isMenggunakanDatabase() { return penyimpanan.isMenggunakanDatabase(); }

    /** Dipanggil UI agar kegagalan menyimpan ditampilkan ke pengguna. */
    public void setPenangananErrorSimpan(Consumer<String> handler) { penyimpanan.setPenangananError(handler); }

    /** Pesan jika file data lama rusak saat dimuat; null jika normal. */
    public String getPeringatanMuat() { return penyimpanan.getPeringatanMuat(); }

    public String getLokasiData() { return penyimpanan.getLokasiFile(); }

    // ---------- Login ----------
    public User login(String username, String password) { return auth.login(username, password); }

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

    public Dokter tambahDokterBaru(String nama, String nik, String noHp, Poli poli, String jadwal,
                                   String username, String password) {
        return dokter.tambahDokterBaru(nama, nik, noHp, poli, jadwal, username, password);
    }

    public void resetPasswordDokter(Dokter d, String passwordBaru) { dokter.resetPasswordDokter(d, passwordBaru); }
    public void ubahDokter(Dokter d, String nama, String noHp, Poli poli, String jadwal) {
        dokter.ubahDokter(d, nama, noHp, poli, jadwal);
    }
    public void hapusDokter(Dokter d) { dokter.hapusDokter(d); }

    public PenggantianDokter gantiDokter(Dokter asal, Dokter pengganti, LocalDate tanggal, String alasan) {
        return dokter.gantiDokter(asal, pengganti, tanggal, alasan);
    }

    public void batalkanPenggantian(PenggantianDokter pg) { dokter.batalkanPenggantian(pg); }

    // ---------- Pendaftaran ----------
    public Kunjungan daftarPasien(String nama, String nik, String noHp, String alamat, String keluhan,
                                  boolean bpjs, String noBPJS, Poli poli, Dokter d) {
        return pendaftaran.daftarPasien(nama, nik, noHp, alamat, keluhan, bpjs, noBPJS, poli, d);
    }

    public List<Kunjungan> getDaftarKunjungan() { return pendaftaran.getDaftarKunjungan(); }
    public List<Kunjungan> getKunjunganByStatus(Kunjungan.Status status) { return pendaftaran.getKunjunganByStatus(status); }
    public List<Kunjungan> cari(String kata) { return pendaftaran.cari(kata); }

    // ---------- Pemeriksaan (dokter) ----------
    public List<Kunjungan> getAntreanDokter(Dokter d) { return pemeriksaan.getAntreanDokter(d); }
    public void panggilPasien(Kunjungan k, Dokter d) { pemeriksaan.panggilPasien(k, d); }
    public void simpanPemeriksaan(Kunjungan k, Pemeriksaan p, Dokter d) { pemeriksaan.simpanPemeriksaan(k, p, d); }

    // ---------- Obat dan apotek ----------
    public List<Obat> getDaftarObat() { return obat.getDaftarObat(); }
    public List<Obat> getObatMenipis() { return obat.getObatMenipis(); }
    public List<RiwayatStok> getRiwayatStok(Obat o) { return obat.getRiwayatStok(o); }

    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal) {
        return obat.tambahObatBaru(nama, satuan, harga, stokAwal);
    }

    public Obat tambahObatBaru(String nama, String satuan, double harga, int stokAwal, int batasMinimal) {
        return obat.tambahObatBaru(nama, satuan, harga, stokAwal, batasMinimal);
    }

    public Obat ubahObat(Obat o, String nama, String satuan, double harga, int batasMinimal) {
        return obat.ubahObat(o, nama, satuan, harga, batasMinimal);
    }

    public void hapusObat(Obat o) { obat.hapusObat(o); }
    public void tambahStok(Obat o, int jumlah) { obat.tambahStok(o, jumlah); }
    public void serahkanObat(Kunjungan k, String namaApoteker) { obat.serahkanObat(k, namaApoteker); }

    // ---------- Kasir ----------
    public Pembayaran bayar(Kunjungan k, MetodeBayar metode, double jumlah) { return kasir.bayar(k, metode, jumlah); }
    public String buatStruk(Kunjungan k) { return kasir.buatStruk(k); }
    public static String rupiah(double v) { return KasirService.rupiah(v); }
    public void batalkanTransaksi(String kodeTransaksi) { kasir.batalkanTransaksi(kodeTransaksi); }
    public List<Kunjungan> getRiwayatTransaksi() { return kasir.getRiwayatTransaksi(); }
    public List<Kunjungan> cariRiwayat(String kata) { return kasir.cariRiwayat(kata); }
    public void validasiPeriode(java.time.LocalDate mulai, java.time.LocalDate akhir) { kasir.validasiPeriode(mulai, akhir); }
    public List<Kunjungan> getRiwayatPeriode(java.time.LocalDate mulai, java.time.LocalDate akhir) { return kasir.getRiwayatPeriode(mulai, akhir); }
    public StatistikTransaksi getRingkasanPeriode(java.time.LocalDate mulai, java.time.LocalDate akhir) { return kasir.getRingkasanPeriode(mulai, akhir); }
    public void eksporLaporanCsv(java.time.LocalDate mulai, java.time.LocalDate akhir, java.io.File berkas) throws java.io.IOException { kasir.eksporLaporanCsv(mulai, akhir, berkas); }
    public void eksporLaporanPdf(java.time.LocalDate mulai, java.time.LocalDate akhir, java.io.File berkas) throws java.io.IOException { kasir.eksporLaporanPdf(mulai, akhir, berkas); }
    public StatistikTransaksi getStatistikTransaksi() { return kasir.getStatistikTransaksi(); }
    public StatistikJenisPasien getStatistikJenisPasien() { return kasir.getStatistikJenisPasien(); }
    public LabaRugiData getLaporanLabaRugi() { return kasir.getLaporanLabaRugi(); }

    // ---------- Finance / pengeluaran ----------
    public java.util.List<Pengeluaran> getDaftarPengeluaran() { return finance.getDaftarPengeluaran(); }
    public java.util.List<Pengeluaran> getPengeluaranAntara(LocalDate dari, LocalDate sampai) {
        return finance.getPengeluaranAntara(dari, sampai);
    }
    public Pengeluaran tambahPengeluaran(LocalDate tanggal, KategoriPengeluaran kategori,
                                         String keterangan, double jumlah) {
        return finance.tambahPengeluaran(tanggal, kategori, keterangan, jumlah);
    }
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
