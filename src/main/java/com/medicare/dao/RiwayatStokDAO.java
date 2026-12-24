package com.medicare.dao;

import com.medicare.db.DataAksesException;

import com.medicare.db.KoneksiDatabase;

import com.medicare.model.RiwayatStok;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** DAO tabel `riwayat_stok`: jejak setiap perubahan stok obat. */
public class RiwayatStokDAO {
    private static final String KOLOM = "obat_kode, jenis, jumlah, stok_sesudah, keterangan, waktu";

    /** Riwayat satu obat, yang terbaru lebih dulu. */
    public List<RiwayatStok> getByObat(String obatKode) {
        return ambil("SELECT " + KOLOM + " FROM riwayat_stok WHERE obat_kode = ? ORDER BY id DESC", obatKode);
    }

    /** Seluruh riwayat stok, yang terbaru lebih dulu. */
    public List<RiwayatStok> getSemua() {
        return ambil("SELECT " + KOLOM + " FROM riwayat_stok ORDER BY id DESC", null);
    }

    /** Mencatat perubahan stok memakai koneksi/transaksi yang sedang berjalan (dipakai ObatDAO dan TransaksiDAO). */
    static void catat(Connection conn, String obatKode, RiwayatStok.Jenis jenis, int jumlah,
                      int stokSesudah, String keterangan) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO riwayat_stok (" + KOLOM + ") VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, obatKode);
            ps.setString(2, jenis.name());
            ps.setInt(3, jumlah);
            ps.setInt(4, stokSesudah);
            ps.setString(5, keterangan);
            ps.setString(6, LocalDateTime.now().toString());
            ps.executeUpdate();
        }
    }

    /** Sama seperti catat(), tetapi stok sesudah perubahan dibaca dari tabel obat pada transaksi yang sama. */
    static void catatDenganStok(Connection conn, String obatKode, RiwayatStok.Jenis jenis, int jumlah,
                                String keterangan) throws SQLException {
        int stok = 0;
        try (PreparedStatement ps = conn.prepareStatement("SELECT stok FROM obat WHERE kode = ?")) {
            ps.setString(1, obatKode);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) stok = rs.getInt(1);
            }
        }
        catat(conn, obatKode, jenis, jumlah, stok, keterangan);
    }

    private List<RiwayatStok> ambil(String sql, String parameter) {
        KoneksiDatabase.inisialisasiSkema();
        List<RiwayatStok> hasil = new ArrayList<>();
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (parameter != null) ps.setString(1, parameter);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hasil.add(new RiwayatStok(rs.getString("obat_kode"),
                            RiwayatStok.Jenis.valueOf(rs.getString("jenis")),
                            rs.getInt("jumlah"), rs.getInt("stok_sesudah"),
                            rs.getString("keterangan"), LocalDateTime.parse(rs.getString("waktu"))));
                }
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membaca riwayat stok.", e);
        }
        return hasil;
    }
}
