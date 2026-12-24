package com.medicare.dao;

import com.medicare.db.KoneksiDB;
import com.medicare.model.Pengguna;
import com.medicare.util.PasswordUtil;

import java.util.ArrayList;
import java.util.List;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Akses data tabel pengguna. */
public class PenggunaDAO {

    public Pengguna cariByUsername(String username) {
        String sql = "SELECT id, username, password_hash, salt, nama, peran FROM pengguna WHERE username = ?";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username == null ? "" : username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Pengguna(rs.getInt("id"), rs.getString("username"),
                        rs.getString("password_hash"), rs.getString("salt"),
                        rs.getString("nama"), rs.getString("peran"));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca tabel pengguna.", e);
        }
    }

    /** Semua pengguna terdaftar (tanpa menampilkan hash ke UI). */
    public List<Pengguna> daftarSemua() {
        List<Pengguna> hasil = new ArrayList<>();
        String sql = "SELECT id, username, password_hash, salt, nama, peran FROM pengguna ORDER BY peran, username";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) hasil.add(new Pengguna(rs.getInt("id"), rs.getString("username"),
                    rs.getString("password_hash"), rs.getString("salt"),
                    rs.getString("nama"), rs.getString("peran")));
            return hasil;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar pengguna.", e);
        }
    }

    /** Tambah pengguna baru; password disimpan ter-hash PBKDF2 + salt. */
    public void tambah(String username, String password, String nama, String peran) {
        String salt = PasswordUtil.buatSalt();
        String sql = "INSERT INTO pengguna (username, password_hash, salt, nama, peran) VALUES (?,?,?,?,?)";
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            ps.setString(2, PasswordUtil.hash(password, salt));
            ps.setString(3, salt);
            ps.setString(4, nama.trim());
            ps.setString(5, peran);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menambah pengguna (username mungkin sudah dipakai).", e);
        }
    }

    /** Hapus pengguna berdasarkan id. */
    public void hapus(int id) {
        try (Connection conn = KoneksiDB.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM pengguna WHERE id = ?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new IllegalStateException("Pengguna tidak ditemukan.");
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghapus pengguna.", e);
        }
    }
}
