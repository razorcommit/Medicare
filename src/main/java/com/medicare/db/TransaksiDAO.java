package com.medicare.db;

import com.medicare.model.*;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object (DAO) khusus untuk tabel transaksi (`pembayaran`, `kunjungan`, dan relasi master `obat`).
 * Mengimplementasikan:
 * 1. Query INNER JOIN riwayat transaksi dengan nama entitas master.
 * 2. Transaksi Database Atomik dengan explicit commit() dan rollback() (Simpan & Pembatalan / Void).
 * 3. Fitur Pembatalan / Pengembalian (Void) yang mengembalikan stok obat ke tabel master.
 * 4. Pencarian Data (Live Search) menggunakan Query SQL "LIKE".
 * 5. Agregasi Statistik & Laba Rugi menggunakan COUNT & SUM.
 */
public class TransaksiDAO {

    /**
     * Menyimpan transaksi pembayaran kasir dan memperbarui status kunjungan secara ATOMIK.
     * Jika salah satu query gagal, seluruh perubahan dibatalkan (rollback).
     */
    public void simpanTransaksiBayarAtomik(Kunjungan k, Pembayaran p, int counterTransaksi) {
        try {
            simpanTransaksiBayarAtomikImpl(k, p, counterTransaksi);
        } catch (SQLException e) {
            throw new DataAksesException(e.getMessage(), e);
        }
    }

    private void simpanTransaksiBayarAtomikImpl(Kunjungan k, Pembayaran p, int counterTransaksi) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        Connection conn = null;
        try {
            conn = KoneksiDatabase.getConnection();
            conn.setAutoCommit(false);

            String sqlBayar = """
                INSERT INTO pembayaran (kunjungan_antrean, kode_transaksi, metode, tagihan, dibayar, kembalian, waktu, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(kunjungan_antrean) DO UPDATE SET
                    kode_transaksi = excluded.kode_transaksi,
                    metode = excluded.metode,
                    tagihan = excluded.tagihan,
                    dibayar = excluded.dibayar,
                    kembalian = excluded.kembalian,
                    waktu = excluded.waktu,
                    status = excluded.status;
            """;
            try (PreparedStatement psBayar = conn.prepareStatement(sqlBayar)) {
                psBayar.setString(1, k.getNomorAntrean());
                psBayar.setString(2, p.getKodeTransaksi());
                psBayar.setString(3, p.getMetode().name());
                psBayar.setDouble(4, p.getTagihan());
                psBayar.setDouble(5, p.getDibayar());
                psBayar.setDouble(6, p.getKembalian());
                psBayar.setString(7, p.getWaktu().toString());
                psBayar.setString(8, p.getStatus());
                psBayar.executeUpdate();
            }

            String sqlStatus = "UPDATE kunjungan SET status = ? WHERE nomor_antrean = ?;";
            try (PreparedStatement psStatus = conn.prepareStatement(sqlStatus)) {
                psStatus.setString(1, Kunjungan.Status.SELESAI.name());
                psStatus.setString(2, k.getNomorAntrean());
                psStatus.executeUpdate();
            }

            String sqlCounter = """
                INSERT INTO counters (kunci, nilai) VALUES ('counter_transaksi', ?)
                ON CONFLICT(kunci) DO UPDATE SET nilai = excluded.nilai;
            """;
            try (PreparedStatement psCounter = conn.prepareStatement(sqlCounter)) {
                psCounter.setInt(1, counterTransaksi);
                psCounter.executeUpdate();
            }

            conn.commit();

        } catch (SQLException ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                    System.err.println("[TransaksiDAO] Terjadi error! Transaksi dibatalkan (rollback): " + ex.getMessage());
                } catch (SQLException rollbackEx) {
                    System.err.println("[TransaksiDAO] Gagal rollback: " + rollbackEx.getMessage());
                }
            }
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * Penyerahan obat apotek secara ATOMIK: mengurangi stok pada tabel master obat.
     */
    public void serahkanObatAtomik(Kunjungan k, String namaApoteker) {
        try {
            serahkanObatAtomikImpl(k, namaApoteker);
        } catch (SQLException e) {
            throw new DataAksesException(e.getMessage(), e);
        }
    }

    private void serahkanObatAtomikImpl(Kunjungan k, String namaApoteker) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        Connection conn = null;
        try {
            conn = KoneksiDatabase.getConnection();
            conn.setAutoCommit(false);

            Resep resep = k.getPemeriksaan().getResep();
            String sqlKurangiStok = "UPDATE obat SET stok = stok - ? WHERE kode = ? AND stok >= ?;";
            try (PreparedStatement psStok = conn.prepareStatement(sqlKurangiStok)) {
                for (ItemResep item : resep.getItems()) {
                    psStok.setInt(1, item.getJumlah());
                    psStok.setString(2, item.getObat().getKode());
                    psStok.setInt(3, item.getJumlah());
                    int updated = psStok.executeUpdate();
                    if (updated == 0) {
                        throw new SQLException("Gagal mengurangi stok obat " + item.getObat().getNama() + ": stok di database tidak mencukupi!");
                    }
                    RiwayatStokDAO.catatDenganStok(conn, item.getObat().getKode(), RiwayatStok.Jenis.KELUAR,
                            item.getJumlah(), "Resep antrean " + k.getNomorAntrean());
                }
            }

            String sqlKunjungan = "UPDATE kunjungan SET status = ?, diserahkan_oleh = ? WHERE nomor_antrean = ?;";
            try (PreparedStatement psK = conn.prepareStatement(sqlKunjungan)) {
                psK.setString(1, Kunjungan.Status.MENUNGGU_PEMBAYARAN.name());
                psK.setString(2, namaApoteker);
                psK.setString(3, k.getNomorAntrean());
                psK.executeUpdate();
            }

            conn.commit();

        } catch (SQLException ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                    System.err.println("[TransaksiDAO] Rollback penyerahan obat: " + ex.getMessage());
                } catch (SQLException rollbackEx) {
                    System.err.println("[TransaksiDAO] Gagal rollback: " + rollbackEx.getMessage());
                }
            }
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * FITUR PEMBATALAN / PENGEMBALIAN (VOID / RETURN):
     * Mengubah status pembayaran menjadi 'BATAL' secara atomik.
     * Stok obat hanya dikembalikan bila transaksi adalah retur obat; status kunjungan mengikuti jenis pembatalan
     * (BATAL untuk retur obat, MENUNGGU_PEMBAYARAN untuk koreksi pembayaran).
     */
    public void batalkanTransaksiAtomik(String kodeTransaksi, boolean kembalikanStok, Kunjungan.Status statusKunjungan) {
        try {
            batalkanTransaksiAtomikImpl(kodeTransaksi, kembalikanStok, statusKunjungan);
        } catch (SQLException e) {
            throw new DataAksesException(e.getMessage(), e);
        }
    }

    private void batalkanTransaksiAtomikImpl(String kodeTransaksi, boolean kembalikanStok,
                                             Kunjungan.Status statusKunjungan) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        Connection conn = null;
        try {
            conn = KoneksiDatabase.getConnection();
            conn.setAutoCommit(false);

            // 1. Ambil info kunjungan dari transaksi
            String kunjunganAntrean = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT kunjungan_antrean FROM pembayaran WHERE kode_transaksi = ? AND status != 'BATAL'")) {
                ps.setString(1, kodeTransaksi);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        kunjunganAntrean = rs.getString("kunjungan_antrean");
                    }
                }
            }

            if (kunjunganAntrean == null) {
                throw new SQLException("Transaksi " + kodeTransaksi + " tidak ditemukan atau sudah dibatalkan sebelumnya.");
            }

            // 2. Ubah status transaksi pembayaran menjadi 'BATAL'
            try (PreparedStatement ps = conn.prepareStatement("UPDATE pembayaran SET status = 'BATAL' WHERE kode_transaksi = ?")) {
                ps.setString(1, kodeTransaksi);
                ps.executeUpdate();
            }

            // 3. Kembalikan stok obat master (restock) hanya bila obat benar-benar diretur ke apotek
            if (kembalikanStok) {
                String sqlItem = """
                    SELECT ri.obat_kode, ri.jumlah 
                    FROM resep_item ri
                    JOIN pemeriksaan pem ON ri.pemeriksaan_id = pem.id
                    WHERE pem.kunjungan_antrean = ?;
                """;
                try (PreparedStatement psItem = conn.prepareStatement(sqlItem)) {
                    psItem.setString(1, kunjunganAntrean);
                    try (ResultSet rsItem = psItem.executeQuery()) {
                        while (rsItem.next()) {
                            String obatKode = rsItem.getString("obat_kode");
                            int jumlah = rsItem.getInt("jumlah");
                            try (PreparedStatement psRestock = conn.prepareStatement("UPDATE obat SET stok = stok + ? WHERE kode = ?")) {
                                psRestock.setInt(1, jumlah);
                                psRestock.setString(2, obatKode);
                                psRestock.executeUpdate();
                            }
                            RiwayatStokDAO.catatDenganStok(conn, obatKode, RiwayatStok.Jenis.RETUR, jumlah,
                                    "Batal transaksi " + kodeTransaksi);
                        }
                    }
                }
            }

            // 4. Ubah status kunjungan sesuai jenis pembatalan
            try (PreparedStatement ps = conn.prepareStatement("UPDATE kunjungan SET status = ? WHERE nomor_antrean = ?")) {
                ps.setString(1, statusKunjungan.name());
                ps.setString(2, kunjunganAntrean);
                ps.executeUpdate();
            }

            conn.commit();

        } catch (SQLException ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                    System.err.println("[TransaksiDAO] Rollback pembatalan transaksi: " + ex.getMessage());
                } catch (SQLException ignored) {}
            }
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * PANEL RINGKASAN STATISTIK (SUMMARY BAR):
     * Menggunakan fungsi agregasi SQL COUNT(*) dan SUM(tagihan).
     */
    public StatistikTransaksi getRingkasanStatistik() {
        KoneksiDatabase.inisialisasiSkema();
        String sql = "SELECT COUNT(*), COALESCE(SUM(tagihan), 0) FROM pembayaran WHERE status != 'BATAL';";
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                return new StatistikTransaksi(rs.getInt(1), rs.getDouble(2));
            }
        } catch (SQLException e) {
            System.err.println("[TransaksiDAO] Gagal query agregasi statistik: " + e.getMessage());
        }
        return new StatistikTransaksi(0, 0);
    }

    /** Statistik kunjungan BPJS/Reguler dan pendapatan Reguler dihitung oleh SQLite. */
    public StatistikKlinik getStatistikKlinik() {
        KoneksiDatabase.inisialisasiSkema();
        String sql = """
            SELECT
                COALESCE(SUM(CASE WHEN UPPER(p.jenis_pasien) = 'BPJS' THEN 1 ELSE 0 END), 0) AS bpjs,
                COALESCE(SUM(CASE WHEN UPPER(p.jenis_pasien) = 'REGULER' THEN 1 ELSE 0 END), 0) AS reguler,
                COALESCE(SUM(CASE
                    WHEN UPPER(p.jenis_pasien) = 'REGULER' AND b.status != 'BATAL'
                    THEN b.tagihan ELSE 0 END), 0) AS pendapatan_reguler
            FROM kunjungan k
            INNER JOIN pasien p ON p.no_rekam_medis = k.pasien_rm
            LEFT JOIN pembayaran b ON b.kunjungan_antrean = k.nomor_antrean;
            """;
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                return new StatistikKlinik(
                        rs.getInt("bpjs"),
                        rs.getInt("reguler"),
                        rs.getDouble("pendapatan_reguler"));
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menghitung statistik klinik.", e);
        }
        return new StatistikKlinik(0, 0, 0);
    }

    /**
     * LAPORAN LABA RUGI KLINIK:
     * Menghitung total transaksi, total omzet, pendapatan layanan poli, pendapatan obat,
     * modal HPP obat, dan laba bersih.
     */
    public LabaRugiData hitungLabaRugi() {
        KoneksiDatabase.inisialisasiSkema();
        int totalTrx = 0;
        double totalOmzet = 0;
        double totalLayanan = 0;
        double totalObat = 0;

        String sql = """
            SELECT 
                b.tagihan,
                k.poli
            FROM pembayaran b
            INNER JOIN kunjungan k ON b.kunjungan_antrean = k.nomor_antrean
            WHERE b.status != 'BATAL';
        """;

        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                totalTrx++;
                double tagihan = rs.getDouble("tagihan");
                totalOmzet += tagihan;
                String poliName = rs.getString("poli");
                try {
                    Poli p = Poli.valueOf(poliName);
                    double tarifLayanan = p.getTarif();
                    double porsiLayanan = Math.min(tagihan, tarifLayanan);
                    double porsiObat = Math.max(0, tagihan - porsiLayanan);
                    totalLayanan += porsiLayanan;
                    totalObat += porsiObat;
                } catch (Exception ignored) {}
            }
        } catch (SQLException e) {
            System.err.println("[TransaksiDAO] Gagal menghitung laba rugi: " + e.getMessage());
        }

        // Estimasi HPP / Modal Obat (70% dari harga jual obat)
        double hppObat = totalObat * 0.70;
        double labaKotor = totalOmzet - hppObat;
        double labaBersih = labaKotor; // Laba bersih sebelum beban operasional lain

        return new LabaRugiData(totalTrx, totalOmzet, totalLayanan, totalObat, hppObat, labaKotor, labaBersih);
    }

    /**
     * PENCARIAN & TAMPILAN RIWAYAT TRANSAKSI DENGAN QUERY INNER JOIN:
     * Menggabungkan tabel pembayaran dengan kunjungan, master pasien, dan master dokter
     * sehingga menampilkan Nama Pasien dan Nama Dokter (bukan sekadar ID/kode).
     */
    public List<Kunjungan> cariRiwayatDenganLike(String keyword) {
        try {
            return cariRiwayatDenganLikeImpl(keyword);
        } catch (SQLException e) {
            throw new DataAksesException(e.getMessage(), e);
        }
    }

    private static final String SELECT_RIWAYAT = """
            SELECT b.kode_transaksi, b.metode, b.tagihan, b.dibayar, b.kembalian, b.waktu AS bayar_waktu, b.status AS bayar_status,
                   k.nomor_antrean, k.pasien_rm, k.dokter_nik, k.poli, k.dokter_pemeriksa_nik,
                   k.waktu_daftar, k.status AS kunjungan_status, k.dipanggil, k.diserahkan_oleh,
                   p.nama AS pasien_nama, p.nik AS pasien_nik, p.no_hp AS pasien_hp,
                   p.alamat AS pasien_alamat, p.keluhan AS pasien_keluhan, p.jenis_pasien, p.no_bpjs,
                   d.nama AS dokter_nama, d.poli AS dokter_poli, d.jadwal AS dokter_jadwal, d.no_hp AS dokter_hp
            FROM pembayaran b
            INNER JOIN kunjungan k ON b.kunjungan_antrean = k.nomor_antrean
            INNER JOIN pasien p ON k.pasien_rm = p.no_rekam_medis
            INNER JOIN dokter d ON k.dokter_nik = d.nik
            """;

    private List<Kunjungan> cariRiwayatDenganLikeImpl(String keyword) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        List<Kunjungan> hasil = new ArrayList<>();
        String sql = SELECT_RIWAYAT + """
            WHERE b.kode_transaksi LIKE ? OR p.nama LIKE ? OR p.no_rekam_medis LIKE ? OR k.nomor_antrean LIKE ?
            ORDER BY b.id DESC;
        """;

        String pola = "%" + (keyword == null ? "" : keyword.trim()) + "%";

        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pola);
            ps.setString(2, pola);
            ps.setString(3, pola);
            ps.setString(4, pola);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) hasil.add(petakanBarisRiwayat(rs));
            }
        }
        return hasil;
    }

    /** Memetakan satu baris hasil query riwayat (pembayaran + kunjungan + pasien + dokter) menjadi objek Kunjungan. */
    private Kunjungan petakanBarisRiwayat(ResultSet rs) throws SQLException {
        String noAntrean = rs.getString("nomor_antrean");
        String noRm = rs.getString("pasien_rm");
        String pNama = rs.getString("pasien_nama");
        String pNik = rs.getString("pasien_nik");
        String pHp = rs.getString("pasien_hp");
        String pAlamat = rs.getString("pasien_alamat");
        String pKeluhan = rs.getString("pasien_keluhan");
        String pJenis = rs.getString("jenis_pasien");
        String pNoBpjs = rs.getString("no_bpjs");

        Pasien pasien = "BPJS".equalsIgnoreCase(pJenis)
                ? new PasienBPJS(noRm, pNama, pNik, pHp, pAlamat, pKeluhan, pNoBpjs)
                : new PasienReguler(noRm, pNama, pNik, pHp, pAlamat, pKeluhan);

        String dNik = rs.getString("dokter_nik");
        String dNama = rs.getString("dokter_nama");
        String dHp = rs.getString("dokter_hp");
        Poli dPoli = Poli.valueOf(rs.getString("dokter_poli"));
        String dJadwal = rs.getString("dokter_jadwal");
        Dokter dokter = new Dokter(dNama, dNik, dHp, dPoli, dJadwal);

        Poli kPoli = Poli.valueOf(rs.getString("poli"));
        Kunjungan k = new Kunjungan(noAntrean, pasien, dokter, kPoli);
        k.setStatus(Kunjungan.Status.valueOf(rs.getString("kunjungan_status")));

        String kodeTrx = rs.getString("kode_transaksi");
        MetodeBayar metode = MetodeBayar.valueOf(rs.getString("metode"));
        double tagihan = rs.getDouble("tagihan");
        double dibayar = rs.getDouble("dibayar");
        String waktuStr = rs.getString("bayar_waktu");
        String bayarStatus = rs.getString("bayar_status");
        LocalDateTime waktu = LocalDateTime.now();
        if (waktuStr != null) {
            try { waktu = LocalDateTime.parse(waktuStr); } catch (Exception ignored) {}
        }

        Pembayaran bayar = new Pembayaran(kodeTrx, metode, tagihan, dibayar, waktu, bayarStatus != null ? bayarStatus : "SUKSES");
        k.setPembayaran(bayar);
        return k;
    }

    /**
     * LAPORAN PER PERIODE:
     * Mengambil transaksi yang dibayar antara tanggal mulai dan akhir (keduanya inklusif),
     * terbaru lebih dulu. Transaksi berstatus BATAL ikut ditampilkan agar laporan lengkap.
     */
    public List<Kunjungan> getByPeriode(LocalDate mulai, LocalDate akhir) {
        try {
            return getByPeriodeImpl(mulai, akhir);
        } catch (SQLException e) {
            throw new DataAksesException(e.getMessage(), e);
        }
    }

    private List<Kunjungan> getByPeriodeImpl(LocalDate mulai, LocalDate akhir) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        List<Kunjungan> hasil = new ArrayList<>();
        String sql = SELECT_RIWAYAT + """
            WHERE date(b.waktu) BETWEEN ? AND ?
            ORDER BY b.waktu DESC, b.id DESC;
        """;
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, mulai.toString());
            ps.setString(2, akhir.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) hasil.add(petakanBarisRiwayat(rs));
            }
        }
        return hasil;
    }

    /** Ringkasan periode (COUNT & SUM) untuk transaksi yang tidak dibatalkan. */
    public StatistikTransaksi getRingkasanPeriode(LocalDate mulai, LocalDate akhir) {
        KoneksiDatabase.inisialisasiSkema();
        String sql = "SELECT COUNT(*), COALESCE(SUM(tagihan), 0) FROM pembayaran "
                + "WHERE status != 'BATAL' AND date(waktu) BETWEEN ? AND ?;";
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, mulai.toString());
            ps.setString(2, akhir.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return new StatistikTransaksi(rs.getInt(1), rs.getDouble(2));
            }
        } catch (SQLException e) {
            System.err.println("[TransaksiDAO] Gagal query ringkasan periode: " + e.getMessage());
        }
        return new StatistikTransaksi(0, 0);
    }

    /**
     * Pencarian Data Kunjungan & Pasien menggunakan query SQL "LIKE" untuk Live Search di Pendaftaran.
     */
    public List<Kunjungan> cariKunjunganDenganLike(String keyword) {
        try {
            return cariKunjunganDenganLikeImpl(keyword);
        } catch (SQLException e) {
            throw new DataAksesException(e.getMessage(), e);
        }
    }

    private List<Kunjungan> cariKunjunganDenganLikeImpl(String keyword) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        List<Kunjungan> hasil = new ArrayList<>();
        String sql = """
            SELECT k.nomor_antrean, k.pasien_rm, k.dokter_nik, k.poli, k.dokter_pemeriksa_nik,
                   k.waktu_daftar, k.status, k.dipanggil, k.diserahkan_oleh,
                   p.nama AS pasien_nama, p.nik AS pasien_nik, p.no_hp AS pasien_hp,
                   p.alamat AS pasien_alamat, p.keluhan AS pasien_keluhan, p.jenis_pasien, p.no_bpjs,
                   d.nama AS dokter_nama, d.poli AS dokter_poli, d.jadwal AS dokter_jadwal, d.no_hp AS dokter_hp
            FROM kunjungan k
            INNER JOIN pasien p ON k.pasien_rm = p.no_rekam_medis
            INNER JOIN dokter d ON k.dokter_nik = d.nik
            WHERE p.nama LIKE ? OR p.no_rekam_medis LIKE ? OR k.nomor_antrean LIKE ?
            ORDER BY k.id DESC;
        """;

        String pola = "%" + (keyword == null ? "" : keyword.trim()) + "%";

        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pola);
            ps.setString(2, pola);
            ps.setString(3, pola);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String noAntrean = rs.getString("nomor_antrean");
                    String noRm = rs.getString("pasien_rm");
                    String pNama = rs.getString("pasien_nama");
                    String pNik = rs.getString("pasien_nik");
                    String pHp = rs.getString("pasien_hp");
                    String pAlamat = rs.getString("pasien_alamat");
                    String pKeluhan = rs.getString("pasien_keluhan");
                    String pJenis = rs.getString("jenis_pasien");
                    String pNoBpjs = rs.getString("no_bpjs");

                    Pasien pasien = "BPJS".equalsIgnoreCase(pJenis)
                            ? new PasienBPJS(noRm, pNama, pNik, pHp, pAlamat, pKeluhan, pNoBpjs)
                            : new PasienReguler(noRm, pNama, pNik, pHp, pAlamat, pKeluhan);

                    String dNik = rs.getString("dokter_nik");
                    String dNama = rs.getString("dokter_nama");
                    String dHp = rs.getString("dokter_hp");
                    Poli dPoli = Poli.valueOf(rs.getString("dokter_poli"));
                    String dJadwal = rs.getString("dokter_jadwal");
                    Dokter dokter = new Dokter(dNama, dNik, dHp, dPoli, dJadwal);

                    Poli kPoli = Poli.valueOf(rs.getString("poli"));
                    Kunjungan k = new Kunjungan(noAntrean, pasien, dokter, kPoli);
                    String waktuStr = rs.getString("waktu_daftar");
                    if (waktuStr != null) {
                        try { k.setWaktuDaftar(LocalDateTime.parse(waktuStr)); } catch (Exception ignored) {}
                    }
                    k.setStatus(Kunjungan.Status.valueOf(rs.getString("status")));
                    k.setDipanggil(rs.getInt("dipanggil") == 1);
                    k.setDiserahkanOleh(rs.getString("diserahkan_oleh"));

                    hasil.add(k);
                }
            }
        }
        return hasil;
    }
}
