package com.medicare.db;

import com.medicare.util.PasswordUtil;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Koneksi database SQLite MEDICORE.
 * Membuat tabel pengguna beserta akun bawaan ter-hash (admin dan kasir)
 * saat aplikasi pertama kali dijalankan.
 */
public final class KoneksiDB {
    private static final String DB_URL = "jdbc:sqlite:"
            + System.getProperty("medicore.db", "medicare.db");

    static {
        try { Class.forName("org.sqlite.JDBC"); }
        catch (ClassNotFoundException e) {
            System.err.println("Driver SQLite JDBC tidak ditemukan: " + e.getMessage());
        }
    }

    private KoneksiDB() {}

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    /** Buat tabel pengguna dan akun bawaan admin/kasir (password ter-hash PBKDF2 + salt). */
    public static void inisialisasi() {
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pengguna (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT NOT NULL UNIQUE,
                    password_hash TEXT NOT NULL,
                    salt TEXT NOT NULL,
                    nama TEXT NOT NULL,
                    peran TEXT NOT NULL CHECK (peran IN ('admin','kasir'))
                );
            """);
            seedAkunBawaan(conn, "admin", "admin123", "Admin Klinik", "admin");
            seedAkunBawaan(conn, "kasir", "kasir123", "Kasir Klinik", "kasir");
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyiapkan tabel pengguna.", e);
        }
    }

    private static void seedAkunBawaan(Connection conn, String username, String password,
                                       String nama, String peran) throws SQLException {
        String salt = PasswordUtil.buatSalt();
        String hash = PasswordUtil.hash(password, salt);
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO pengguna (username, password_hash, salt, nama, peran) VALUES (?,?,?,?,?)")) {
            ps.setString(1, username);
            ps.setString(2, hash);
            ps.setString(3, salt);
            ps.setString(4, nama);
            ps.setString(5, peran);
            ps.executeUpdate();
        }
    }
}
