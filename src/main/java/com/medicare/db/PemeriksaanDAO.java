package com.medicare.db;

import com.medicare.model.ItemResep;
import com.medicare.model.Kunjungan;
import com.medicare.model.Pemeriksaan;
import com.medicare.model.Resep;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** DAO tabel `pemeriksaan` + `resep_item` beserta pembaruan status kunjungannya. */
public class PemeriksaanDAO {

    /** Menyimpan status "sudah dipanggil" dokter pemeriksa. */
    public void simpanPanggilan(Kunjungan k) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            simpanPanggilan(conn, k);
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan panggilan pasien.", e);
        }
    }

    private void simpanPanggilan(Connection conn, Kunjungan k) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE kunjungan SET dokter_pemeriksa_nik = ?, dipanggil = ? WHERE nomor_antrean = ?")) {
            ps.setString(1, k.getDokterPemeriksa() != null ? k.getDokterPemeriksa().getNik() : null);
            ps.setInt(2, k.isDipanggil() ? 1 : 0);
            ps.setString(3, k.getNomorAntrean());
            ps.executeUpdate();
        }
    }

    /**
     * Menyimpan hasil pemeriksaan, mengganti seluruh item resep, dan memperbarui status kunjungan
     * dalam satu transaksi. Jika salah satu gagal, semuanya dibatalkan.
     */
    public void simpanPemeriksaan(Kunjungan k) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int pemeriksaanId = simpanPemeriksaan(conn, k);
                simpanResep(conn, pemeriksaanId, k.getPemeriksaan().getResep());
                simpanStatusKunjungan(conn, k);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan hasil pemeriksaan.", e);
        }
    }

    private int simpanPemeriksaan(Connection conn, Kunjungan k) throws SQLException {
        Pemeriksaan pem = k.getPemeriksaan();
        int id = -1;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO pemeriksaan (kunjungan_antrean, tinggi_badan, berat_badan, tekanan_darah, "
                + "alergi, riwayat_penyakit, diagnosis) VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT(kunjungan_antrean) DO UPDATE SET tinggi_badan=excluded.tinggi_badan, "
                + "berat_badan=excluded.berat_badan, tekanan_darah=excluded.tekanan_darah, "
                + "alergi=excluded.alergi, riwayat_penyakit=excluded.riwayat_penyakit, diagnosis=excluded.diagnosis",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, k.getNomorAntrean());
            ps.setDouble(2, pem.getTinggiBadan());
            ps.setDouble(3, pem.getBeratBadan());
            ps.setString(4, pem.getTekananDarah());
            ps.setString(5, pem.getAlergi());
            ps.setString(6, pem.getRiwayatPenyakit());
            ps.setString(7, pem.getDiagnosis());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) id = rs.getInt(1);
            }
        }
        if (id == -1) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id FROM pemeriksaan WHERE kunjungan_antrean = ?")) {
                ps.setString(1, k.getNomorAntrean());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) id = rs.getInt(1);
                }
            }
        }
        if (id == -1) throw new SQLException("Pemeriksaan untuk " + k.getNomorAntrean() + " tidak ditemukan.");
        return id;
    }

    private void simpanResep(Connection conn, int pemeriksaanId, Resep resep) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM resep_item WHERE pemeriksaan_id = ?")) {
            ps.setInt(1, pemeriksaanId);
            ps.executeUpdate();
        }
        if (resep == null || resep.isKosong()) return;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO resep_item (pemeriksaan_id, obat_kode, jumlah, aturan_pakai) VALUES (?, ?, ?, ?)")) {
            for (ItemResep item : resep.getItems()) {
                ps.setInt(1, pemeriksaanId);
                ps.setString(2, item.getObat().getKode());
                ps.setInt(3, item.getJumlah());
                ps.setString(4, item.getAturanPakai());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void simpanStatusKunjungan(Connection conn, Kunjungan k) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE kunjungan SET status = ?, dokter_pemeriksa_nik = ?, dipanggil = ? WHERE nomor_antrean = ?")) {
            ps.setString(1, k.getStatus().name());
            ps.setString(2, k.getDokterPemeriksa() != null ? k.getDokterPemeriksa().getNik() : null);
            ps.setInt(3, k.isDipanggil() ? 1 : 0);
            ps.setString(4, k.getNomorAntrean());
            ps.executeUpdate();
        }
    }
}
