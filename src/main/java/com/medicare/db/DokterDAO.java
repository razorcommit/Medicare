package com.medicare.db;

import com.medicare.model.Dokter;
import com.medicare.model.Poli;
import com.medicare.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** DAO tabel `dokter` (baca dan tulis), termasuk penyimpanan akun login dokter dalam transaksi yang sama. */
public class DokterDAO {
    private static final String KOLOM = "nama, nik, no_hp, poli, jadwal";
    private static final String UPSERT =
            "INSERT INTO dokter (nama, nik, no_hp, poli, jadwal) VALUES (?, ?, ?, ?, ?) "
            + "ON CONFLICT(nik) DO UPDATE SET nama=excluded.nama, no_hp=excluded.no_hp, "
            + "poli=excluded.poli, jadwal=excluded.jadwal";

    private final UserDAO userDAO = new UserDAO();
    private final PenggantianDokterDAO penggantianDAO = new PenggantianDokterDAO();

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

    /** Menambah dokter baru beserta akun login-nya secara atomik. */
    public void tambah(Dokter dokter, User akun) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                simpan(conn, dokter);
                userDAO.simpan(conn, akun);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan dokter " + dokter.getNama() + ".", e);
        }
    }

    /** Memperbarui data dokter dan (bila ada) akun login-nya secara atomik. */
    public void ubah(Dokter dokter, User akun) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                simpan(conn, dokter);
                if (akun != null) userDAO.simpan(conn, akun);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal memperbarui dokter " + dokter.getNama() + ".", e);
        }
    }

    /** Menghapus dokter, akunnya, dan jadwal penggantian yang melibatkannya secara atomik. */
    public void hapus(Dokter dokter) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                penggantianDAO.hapusUntukDokter(conn, dokter.getNik());
                userDAO.hapusByDokterNik(conn, dokter.getNik());
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM dokter WHERE nik = ?")) {
                    ps.setString(1, dokter.getNik());
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menghapus dokter " + dokter.getNama() + ".", e);
        }
    }

    private void simpan(Connection conn, Dokter d) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPSERT)) {
            ps.setString(1, d.getNama());
            ps.setString(2, d.getNik());
            ps.setString(3, d.getNoHp());
            ps.setString(4, d.getPoli().name());
            ps.setString(5, d.getJadwal());
            ps.executeUpdate();
        }
    }

    private Dokter dariBaris(ResultSet rs) throws SQLException {
        return new Dokter(rs.getString("nama"), rs.getString("nik"), rs.getString("no_hp"),
                Poli.valueOf(rs.getString("poli")), rs.getString("jadwal"));
    }
}
