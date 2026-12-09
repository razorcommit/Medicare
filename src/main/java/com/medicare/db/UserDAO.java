package com.medicare.db;

import com.medicare.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** DAO tabel `users`: seluruh SQL akun login ada di sini. */
public class UserDAO {
    private static final String UPSERT =
            "INSERT INTO users (username, password_salt, password_hash, nama_tampil, role, dokter_nik, nik) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?) "
            + "ON CONFLICT(username) DO UPDATE SET password_salt=excluded.password_salt, "
            + "password_hash=excluded.password_hash, nama_tampil=excluded.nama_tampil, "
            + "role=excluded.role, dokter_nik=excluded.dokter_nik, nik=excluded.nik";

    /** Menyimpan akun baru atau memperbarui akun yang sudah ada (kunci: username). */
    public void simpan(User u) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            simpan(conn, u);
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan akun " + u.getUsername() + ".", e);
        }
    }

    /** Dipakai DAO lain agar akun tersimpan dalam satu transaksi bersama entitas induknya. */
    void simpan(Connection conn, User u) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPSERT)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getSalt());
            ps.setString(3, u.getHash());
            ps.setString(4, u.getNamaTampil());
            ps.setString(5, u.getRole().name());
            ps.setString(6, u.getDokter() != null ? u.getDokter().getNik() : null);
            ps.setString(7, u.getNik());
            ps.executeUpdate();
        }
    }

    public void hapus(String username) {
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE username = ?")) {
            ps.setString(1, username);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menghapus akun " + username + ".", e);
        }
    }

    /** Menghapus akun milik dokter tertentu; dipakai saat dokter dihapus (satu transaksi). */
    void hapusByDokterNik(Connection conn, String dokterNik) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE dokter_nik = ?")) {
            ps.setString(1, dokterNik);
            ps.executeUpdate();
        }
    }
}
