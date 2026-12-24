package com.medicare.dao;

import com.medicare.db.DataAksesException;

import com.medicare.db.KoneksiDatabase;

import com.medicare.model.Kunjungan;
import com.medicare.model.Poli;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** DAO tabel `kunjungan` (antrean pasien): seluruh SQL untuk pendaftaran kunjungan ada di sini. */
public class KunjunganDAO {
    private final PasienDAO pasienDAO = new PasienDAO();

    /** Mengambil nomor urut antrean berikutnya untuk satu poli (atomik, tidak akan kembar). */
    public int ambilNomorAntreanBerikutnya(Poli poli) {
        try {
            return CounterDb.naikkan("antrean_" + poli.name());
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membuat nomor antrean.", e);
        }
    }

    /**
     * Menyimpan pasien baru beserta kunjungannya dalam SATU transaksi:
     * jika salah satu gagal, keduanya dibatalkan (rollback) sehingga tidak ada pasien tanpa antrean.
     */
    public void simpanPendaftaran(Kunjungan k) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                pasienDAO.insert(conn, k.getPasien());
                insert(conn, k);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan pendaftaran.", e);
        }
    }

    private void insert(Connection conn, Kunjungan k) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO kunjungan (nomor_antrean, pasien_rm, dokter_nik, poli, dokter_pemeriksa_nik, "
                        + "waktu_daftar, status, dipanggil, diserahkan_oleh) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, k.getNomorAntrean());
            ps.setString(2, k.getPasien().getNoRekamMedis());
            ps.setString(3, k.getDokter().getNik());
            ps.setString(4, k.getPoli().name());
            ps.setString(5, k.getDokterPemeriksa() != null ? k.getDokterPemeriksa().getNik() : null);
            ps.setString(6, k.getWaktuDaftar().toString());
            ps.setString(7, k.getStatus().name());
            ps.setInt(8, k.isDipanggil() ? 1 : 0);
            ps.setString(9, k.getDiserahkanOleh());
            ps.executeUpdate();
        }
    }
}
