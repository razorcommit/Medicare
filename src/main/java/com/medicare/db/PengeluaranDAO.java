package com.medicare.db;

import com.medicare.model.Pengeluaran;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** DAO tabel `pengeluaran`: seluruh SQL pencatatan biaya operasional ada di sini. */
public class PengeluaranDAO {

    /** Menyimpan satu pengeluaran; id yang sama akan diperbarui (bukan diduplikasi). */
    public void tambah(Pengeluaran p) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO pengeluaran (id, tanggal, kategori, keterangan, jumlah) VALUES (?, ?, ?, ?, ?) "
                     + "ON CONFLICT(id) DO UPDATE SET tanggal=excluded.tanggal, kategori=excluded.kategori, "
                     + "keterangan=excluded.keterangan, jumlah=excluded.jumlah")) {
            ps.setString(1, p.getId());
            ps.setString(2, p.getTanggal().toString());
            ps.setString(3, p.getKategori().name());
            ps.setString(4, p.getKeterangan());
            ps.setDouble(5, p.getJumlah());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan pengeluaran.", e);
        }
    }
}
