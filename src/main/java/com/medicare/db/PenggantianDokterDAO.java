package com.medicare.db;

import com.medicare.model.PenggantianDokter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** DAO tabel `penggantian_dokter`: jadwal dokter yang berhalangan beserta penggantinya. */
public class PenggantianDokterDAO {

    public void tambah(PenggantianDokter pg) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            tambah(conn, pg);
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan jadwal penggantian dokter.", e);
        }
    }

    void tambah(Connection conn, PenggantianDokter pg) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO penggantian_dokter (dokter_asal_nik, dokter_pengganti_nik, tanggal, alasan) "
                + "VALUES (?, ?, ?, ?)")) {
            ps.setString(1, pg.getDokterAsal().getNik());
            ps.setString(2, pg.getDokterPengganti().getNik());
            ps.setString(3, pg.getTanggal().toString());
            ps.setString(4, pg.getAlasan());
            ps.executeUpdate();
        }
    }

    /** Membatalkan satu jadwal penggantian (dicocokkan lewat dokter asal, pengganti, dan tanggal). */
    public void hapus(PenggantianDokter pg) {
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM penggantian_dokter WHERE dokter_asal_nik = ? AND dokter_pengganti_nik = ? "
                     + "AND tanggal = ?")) {
            ps.setString(1, pg.getDokterAsal().getNik());
            ps.setString(2, pg.getDokterPengganti().getNik());
            ps.setString(3, pg.getTanggal().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membatalkan penggantian dokter.", e);
        }
    }

    /** Menghapus semua jadwal yang melibatkan dokter tertentu; dipakai saat dokter dihapus. */
    void hapusUntukDokter(Connection conn, String nik) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM penggantian_dokter WHERE dokter_asal_nik = ? OR dokter_pengganti_nik = ?")) {
            ps.setString(1, nik);
            ps.setString(2, nik);
            ps.executeUpdate();
        }
    }
}
