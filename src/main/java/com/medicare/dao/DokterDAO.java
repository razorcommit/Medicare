package com.medicare.dao;

import com.medicare.db.DataAksesException;

import com.medicare.db.KoneksiDatabase;

import com.medicare.model.Dokter;
import com.medicare.model.Poli;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** DAO tabel `dokter` (hanya baca): dipakai pendaftaran untuk memeriksa dan menampilkan dokter. */
public class DokterDAO {
    private static final String KOLOM = "nama, nik, no_hp, poli, jadwal";

    public List<Dokter> getAll() {
        List<Dokter> hasil = new ArrayList<>();
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT " + KOLOM + " FROM dokter ORDER BY id")) {
            while (rs.next()) hasil.add(dariBaris(rs));
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membaca daftar dokter.", e);
        }
        return hasil;
    }

    public Dokter findByNik(String nik) {
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT " + KOLOM + " FROM dokter WHERE nik = ?")) {
            ps.setString(1, nik);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? dariBaris(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membaca data dokter.", e);
        }
    }

    public boolean ada(String nik) {
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM dokter WHERE nik = ?")) {
            ps.setString(1, nik);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal memeriksa data dokter.", e);
        }
    }

    private Dokter dariBaris(ResultSet rs) throws SQLException {
        return new Dokter(rs.getString("nama"), rs.getString("nik"), rs.getString("no_hp"),
                Poli.valueOf(rs.getString("poli")), rs.getString("jadwal"));
    }
}
