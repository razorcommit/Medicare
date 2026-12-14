package com.medicare.web.service;

import com.medicare.web.db.Database;
import com.medicare.web.model.Dokter;
import com.medicare.web.model.HasilPendaftaran;
import com.medicare.web.model.PendaftaranForm;
import com.medicare.web.model.Poli;
import com.medicare.web.model.StatusPendaftaran;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Logika pendaftaran mandiri.
 *
 * Meniru alur PendaftaranService milik desktop:
 *   1. counter_rm dinaikkan  -> nomor rekam medis RM-0001
 *   2. baris pasien ditulis
 *   3. counter antrean poli dinaikkan -> nomor antrean (mis. U-006)
 *   4. baris kunjungan ditulis dengan status MENUNGGU_PEMERIKSAAN
 * Semua dalam SATU transaksi, memakai tabel counters yang sama,
 * sehingga nomor tidak bentrok dengan pendaftaran dari desktop.
 */
@Service
public class PendaftaranService {

    private static final DateTimeFormatter FORMAT_WAKTU = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter FORMAT_TANGGAL_KODE = DateTimeFormatter.ofPattern("yyMMdd");

    private final Database db;
    private final SecureRandom random = new SecureRandom();

    public PendaftaranService(Database db) {
        this.db = db;
    }

    public List<Poli> daftarPoli() {
        return List.of(Poli.values());
    }

    /** Mendaftarkan pasien dari web dan langsung menulis ke tabel pasien + kunjungan. */
    public HasilPendaftaran daftar(PendaftaranForm form, String ip) {
        validasi(form);

        Poli poli = Poli.valueOf(form.getPoli());
        String nama = form.getNama().trim();
        String nik = form.getNik().trim();
        String noHp = form.getNoHp() == null ? "" : form.getNoHp().trim();
        String alamat = form.getAlamat().trim();
        String keluhan = form.getKeluhan().trim();
        String jenisPasien = form.isBpjs() ? "BPJS" : "Reguler";
        String noBpjs = form.isBpjs() ? form.getNoBpjs().trim() : null;

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Dokter dokter = pilihDokter(conn, poli, form.getDokterNik());

                int nomorRm = naikkanCounter(conn, "counter_rm");
                String noRekamMedis = String.format("RM-%04d", nomorRm);
                insertPasien(conn, noRekamMedis, nama, nik, noHp, alamat, keluhan, jenisPasien, noBpjs);

                // Nomor antrean mulai dari 001 lagi setiap hari (pukul 00.00). Tanggal ikut di kunci
                // counter dan di kode (mis. U-261214-001); formatnya sama dengan aplikasi desktop.
                LocalDateTime sekarang = LocalDateTime.now().withNano(0);
                LocalDate hari = sekarang.toLocalDate();
                int nomorAntrean = naikkanCounter(conn,
                        "antrean_" + poli.name() + "_" + hari.format(DateTimeFormatter.BASIC_ISO_DATE));
                String kodeAntrean = String.format("%s-%s-%03d", poli.getKodeAntrean(),
                        hari.format(DateTimeFormatter.ofPattern("yyMMdd")), nomorAntrean);

                insertKunjungan(conn, kodeAntrean, noRekamMedis, dokter.nik(), poli, sekarang);

                String kodeTiket = buatKodeTiket(conn);
                insertPendaftaranWeb(conn, kodeTiket, nama, nik, noHp, alamat, keluhan,
                        poli, jenisPasien, noBpjs, dokter, noRekamMedis, kodeAntrean, sekarang, ip);

                conn.commit();

                return new HasilPendaftaran(kodeTiket, noRekamMedis, kodeAntrean,
                        nama, poli.getLabel(), dokter.nama(), sekarang, jenisPasien);
            } catch (Exception e) {
                conn.rollback();
                if (e instanceof ValidasiException ve) throw ve;
                if (e instanceof SQLException se) {
                    throw new IllegalStateException("Gagal menyimpan pendaftaran ke database: " + se.getMessage(), se);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal terhubung ke database: " + e.getMessage(), e);
        }
    }

    /** Cari berdasarkan NIK atau kode tiket (untuk halaman cek status). */
    public List<StatusPendaftaran> cariStatus(String kata) {
        if (kata == null || kata.isBlank()) {
            return List.of();
        }
        String sql = """
                SELECT pw.kode_tiket, pw.nama, pw.nik, pw.poli, pw.dokter_nama,
                       pw.no_rekam_medis, pw.nomor_antrean, pw.waktu_daftar, pw.jenis_pasien,
                       k.status
                FROM pendaftaran_web pw
                LEFT JOIN kunjungan k ON k.nomor_antrean = pw.nomor_antrean
                WHERE pw.nik = ? OR pw.kode_tiket = ?
                ORDER BY pw.id DESC
                LIMIT 10
                """;
        String kunci = kata.trim();
        List<StatusPendaftaran> hasil = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kunci);
            ps.setString(2, kunci);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hasil.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca status pendaftaran: " + e.getMessage(), e);
        }
        return hasil;
    }

    public StatusPendaftaran cariByKode(String kodeTiket) {
        if (kodeTiket == null || kodeTiket.isBlank()) {
            return null;
        }
        String sql = """
                SELECT pw.kode_tiket, pw.nama, pw.nik, pw.poli, pw.dokter_nama,
                       pw.no_rekam_medis, pw.nomor_antrean, pw.waktu_daftar, pw.jenis_pasien,
                       k.status
                FROM pendaftaran_web pw
                LEFT JOIN kunjungan k ON k.nomor_antrean = pw.nomor_antrean
                WHERE pw.kode_tiket = ?
                LIMIT 1
                """;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, kodeTiket.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca data pendaftaran: " + e.getMessage(), e);
        }
    }

    /** Daftar terbaru untuk halaman admin. */
    public List<StatusPendaftaran> semuaPendaftaran() {
        String sql = """
                SELECT pw.kode_tiket, pw.nama, pw.nik, pw.poli, pw.dokter_nama,
                       pw.no_rekam_medis, pw.nomor_antrean, pw.waktu_daftar, pw.jenis_pasien,
                       k.status
                FROM pendaftaran_web pw
                LEFT JOIN kunjungan k ON k.nomor_antrean = pw.nomor_antrean
                ORDER BY pw.id DESC
                LIMIT 200
                """;
        List<StatusPendaftaran> hasil = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                hasil.add(map(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar pendaftaran: " + e.getMessage(), e);
        }
        return hasil;
    }

    // ------------------------------------------------------------------
    // Validasi: disamakan dengan aturan PendaftaranService desktop
    // ------------------------------------------------------------------
    private void validasi(PendaftaranForm f) {
        if (kosong(f.getNama())) throw new ValidasiException("Nama lengkap wajib diisi.");
        if (kosong(f.getNik())) throw new ValidasiException("NIK wajib diisi.");
        if (!f.getNik().trim().matches("\\d{16}")) throw new ValidasiException("NIK harus 16 digit angka.");
        if (kosong(f.getAlamat())) throw new ValidasiException("Alamat wajib diisi.");
        if (kosong(f.getKeluhan())) throw new ValidasiException("Keluhan wajib diisi.");
        if (!kosong(f.getNoHp()) && !f.getNoHp().trim().matches("\\d{8,15}")) {
            throw new ValidasiException("No. HP harus 8-15 digit angka.");
        }
        if (f.isBpjs() && (kosong(f.getNoBpjs()) || !f.getNoBpjs().trim().matches("\\d{13}"))) {
            throw new ValidasiException("Nomor BPJS harus 13 digit angka.");
        }
        try {
            Poli.valueOf(f.getPoli());
        } catch (IllegalArgumentException e) {
            throw new ValidasiException("Poli yang dipilih tidak valid.");
        }
    }

    // ------------------------------------------------------------------
    // Query database
    // ------------------------------------------------------------------
    /**
     * Pilih dokter untuk poli. Bila pasien memilih dokter tertentu dan dokter itu benar
     * bertugas di poli tersebut, pakai dokter itu; selain itu pakai dokter pertama poli.
     */
    private Dokter pilihDokter(Connection conn, Poli poli, String dokterNik) throws SQLException {
        if (dokterNik != null && !dokterNik.isBlank()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT nama, nik, jadwal FROM dokter WHERE nik = ? AND poli = ? LIMIT 1")) {
                ps.setString(1, dokterNik.trim());
                ps.setString(2, poli.name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new Dokter(rs.getString("nama"), rs.getString("nik"), poli, rs.getString("jadwal"));
                    }
                }
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT nama, nik, jadwal FROM dokter WHERE poli = ? ORDER BY id LIMIT 1")) {
            ps.setString(1, poli.name());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Dokter(rs.getString("nama"), rs.getString("nik"), poli, rs.getString("jadwal"));
                }
            }
        }
        throw new ValidasiException("Belum ada dokter untuk " + poli.getLabel()
                + ". Silakan pilih poli lain atau hubungi admin klinik.");
    }

    private int naikkanCounter(Connection conn, String kunci) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO counters (kunci, nilai) VALUES (?, 1) "
                        + "ON CONFLICT(kunci) DO UPDATE SET nilai = nilai + 1")) {
            ps.setString(1, kunci);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT nilai FROM counters WHERE kunci = ?")) {
            ps.setString(1, kunci);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Counter tidak ditemukan: " + kunci);
                return rs.getInt(1);
            }
        }
    }

    private void insertPasien(Connection conn, String noRm, String nama, String nik, String noHp,
                              String alamat, String keluhan, String jenisPasien, String noBpjs) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO pasien (no_rekam_medis, nama, nik, no_hp, alamat, keluhan, jenis_pasien, no_bpjs) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, noRm);
            ps.setString(2, nama);
            ps.setString(3, nik);
            ps.setString(4, noHp);
            ps.setString(5, alamat);
            ps.setString(6, keluhan);
            ps.setString(7, jenisPasien);
            ps.setString(8, noBpjs);
            ps.executeUpdate();
        }
    }

    private void insertKunjungan(Connection conn, String nomorAntrean, String noRm, String dokterNik,
                                 Poli poli, LocalDateTime waktu) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO kunjungan (nomor_antrean, pasien_rm, dokter_nik, poli, dokter_pemeriksa_nik, "
                        + "waktu_daftar, status, dipanggil, diserahkan_oleh) "
                        + "VALUES (?, ?, ?, ?, NULL, ?, 'MENUNGGU_PEMERIKSAAN', 0, NULL)")) {
            ps.setString(1, nomorAntrean);
            ps.setString(2, noRm);
            ps.setString(3, dokterNik);
            ps.setString(4, poli.name());
            ps.setString(5, FORMAT_WAKTU.format(waktu));
            ps.executeUpdate();
        }
    }

    private void insertPendaftaranWeb(Connection conn, String kodeTiket, String nama, String nik,
                                      String noHp, String alamat, String keluhan, Poli poli,
                                      String jenisPasien, String noBpjs, Dokter dokter,
                                      String noRm, String nomorAntrean, LocalDateTime waktu,
                                      String ip) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO pendaftaran_web (kode_tiket, nama, nik, no_hp, alamat, keluhan, poli, "
                        + "jenis_pasien, no_bpjs, dokter_nik, dokter_nama, no_rekam_medis, nomor_antrean, "
                        + "waktu_daftar, ip) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, kodeTiket);
            ps.setString(2, nama);
            ps.setString(3, nik);
            ps.setString(4, noHp);
            ps.setString(5, alamat);
            ps.setString(6, keluhan);
            ps.setString(7, poli.name());
            ps.setString(8, jenisPasien);
            ps.setString(9, noBpjs);
            ps.setString(10, dokter.nik());
            ps.setString(11, dokter.nama());
            ps.setString(12, noRm);
            ps.setString(13, nomorAntrean);
            ps.setString(14, FORMAT_WAKTU.format(waktu));
            ps.setString(15, ip);
            ps.executeUpdate();
        }
    }

    private String buatKodeTiket(Connection conn) throws SQLException {
        String tanggal = FORMAT_TANGGAL_KODE.format(LocalDateTime.now());
        for (int i = 0; i < 10; i++) {
            String kode = "ONL-" + tanggal + "-" + String.format("%04d", random.nextInt(10000));
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1 FROM pendaftaran_web WHERE kode_tiket = ?")) {
                ps.setString(1, kode);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return kode;
                }
            }
        }
        throw new IllegalStateException("Gagal membuat kode tiket unik. Silakan coba lagi.");
    }

    private StatusPendaftaran map(ResultSet rs) throws SQLException {
        String poliName = rs.getString("poli");
        Poli poli;
        try {
            poli = Poli.valueOf(poliName);
        } catch (IllegalArgumentException e) {
            poli = Poli.UMUM;
        }
        String status = rs.getString("status");
        LocalDateTime waktu;
        try {
            waktu = LocalDateTime.parse(rs.getString("waktu_daftar"));
        } catch (Exception e) {
            waktu = LocalDateTime.now();
        }
        return new StatusPendaftaran(
                rs.getString("kode_tiket"),
                rs.getString("nama"),
                rs.getString("nik"),
                poliName,
                poli.getLabel(),
                rs.getString("dokter_nama"),
                rs.getString("no_rekam_medis"),
                rs.getString("nomor_antrean"),
                waktu,
                rs.getString("jenis_pasien"),
                status == null ? "BELUM_DIPROSES" : status,
                labelStatus(status)
        );
    }

    private String labelStatus(String status) {
        if (status == null) return "Belum diproses";
        return switch (status) {
            case "MENUNGGU_PEMERIKSAAN" -> "Menunggu Pemeriksaan";
            case "MENUNGGU_APOTEK" -> "Menunggu Apotek";
            case "MENUNGGU_PEMBAYARAN" -> "Menunggu Pembayaran";
            case "SELESAI" -> "Selesai";
            default -> status;
        };
    }

    private static boolean kosong(String s) {
        return s == null || s.trim().isEmpty();
    }
}
