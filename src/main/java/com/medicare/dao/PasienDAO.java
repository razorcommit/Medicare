package com.medicare.dao;

import com.medicare.db.DataAksesException;

import com.medicare.db.KoneksiDatabase;

import com.medicare.model.Pasien;
import com.medicare.model.PasienBPJS;
import com.medicare.model.PasienReguler;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** DAO tabel `pasien`: seluruh SQL untuk pasien ada di sini. */
public class PasienDAO {
    private static final String KOLOM = "no_rekam_medis, nama, nik, no_hp, alamat, keluhan, jenis_pasien, no_bpjs";

    /** Mengambil nomor urut rekam medis berikutnya (atomik, tidak akan kembar). */
    public int ambilNomorRMBerikutnya() {
        try {
            return CounterDb.naikkan("counter_rm");
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membuat nomor rekam medis.", e);
        }
    }

    public Pasien findByNoRekamMedis(String noRM) {
        return cariSatu("SELECT " + KOLOM + " FROM pasien WHERE no_rekam_medis = ?", noRM);
    }

    /** Pasien terbaru dengan NIK tersebut, atau null bila belum pernah terdaftar. */
    public Pasien findByNik(String nik) {
        return cariSatu("SELECT " + KOLOM + " FROM pasien WHERE nik = ? ORDER BY rowid DESC LIMIT 1", nik);
    }

    public void insert(Pasien p) {
        try (Connection conn = KoneksiDatabase.getConnection()) {
            insert(conn, p);
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan data pasien.", e);
        }
    }

    /** Dipakai KunjunganDAO agar pasien dan kunjungan tersimpan dalam satu transaksi. */
    void insert(Connection conn, Pasien p) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO pasien (" + KOLOM + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, p.getNoRekamMedis());
            ps.setString(2, p.getNama());
            ps.setString(3, p.getNik());
            ps.setString(4, p.getNoHp() == null ? "" : p.getNoHp());
            ps.setString(5, p.getAlamat());
            ps.setString(6, p.getKeluhan());
            ps.setString(7, p.getJenisPasien());
            ps.setString(8, p instanceof PasienBPJS ? ((PasienBPJS) p).getNoBPJS() : null);
            ps.executeUpdate();
        }
    }

    private Pasien cariSatu(String sql, String parameter) {
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, parameter);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? dariBaris(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membaca data pasien.", e);
        }
    }

    private Pasien dariBaris(ResultSet rs) throws SQLException {
        String rm = rs.getString("no_rekam_medis");
        String nama = rs.getString("nama");
        String nik = rs.getString("nik");
        String hp = rs.getString("no_hp");
        String alamat = rs.getString("alamat");
        String keluhan = rs.getString("keluhan");
        if ("BPJS".equals(rs.getString("jenis_pasien"))) {
            return new PasienBPJS(rm, nama, nik, hp, alamat, keluhan, rs.getString("no_bpjs"));
        }
        return new PasienReguler(rm, nama, nik, hp, alamat, keluhan);
    }
}
