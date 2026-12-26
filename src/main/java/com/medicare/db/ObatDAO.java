package com.medicare.db;

import com.medicare.model.Obat;
import com.medicare.model.RiwayatStok;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** DAO tabel `obat`: seluruh SQL persediaan obat ada di sini. Setiap perubahan stok ikut dicatat ke riwayat_stok. */
public class ObatDAO {
    private static final String KOLOM = "kode, nama, satuan, harga, stok, batas_minimal";

    public List<Obat> getAll() {
        List<Obat> hasil = new ArrayList<>();
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT " + KOLOM + " FROM obat ORDER BY kode")) {
            while (rs.next()) hasil.add(dariBaris(rs));
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membaca daftar obat.", e);
        }
        return hasil;
    }

    public Obat findByKode(String kode) {
        return cariSatu("SELECT " + KOLOM + " FROM obat WHERE kode = ?", kode);
    }

    /** Pencarian nama tanpa membedakan huruf besar/kecil. */
    public Obat findByNama(String nama) {
        return cariSatu("SELECT " + KOLOM + " FROM obat WHERE lower(nama) = lower(?)", nama);
    }

    /** Pencarian obat berdasarkan kode atau nama menggunakan PreparedStatement dan LIKE. */
    public List<Obat> cari(String kataKunci) {
        KoneksiDatabase.inisialisasiSkema();
        List<Obat> hasil = new ArrayList<>();
        String pola = "%" + (kataKunci == null ? "" : kataKunci.trim()) + "%";
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT " + KOLOM + " FROM obat WHERE kode LIKE ? OR nama LIKE ? ORDER BY nama COLLATE NOCASE")) {
            ps.setString(1, pola);
            ps.setString(2, pola);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) hasil.add(dariBaris(rs));
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal mencari data obat.", e);
        }
        return hasil;
    }

    /**
     * Kode obat berikutnya (OB011, OB012, ...). Kode obat yang sudah dihapus tidak dipakai ulang,
     * supaya riwayat stoknya tidak tercampur dengan obat baru.
     */
    public String kodeBerikutnya() {
        KoneksiDatabase.inisialisasiSkema();
        String sql = "SELECT MAX(CAST(SUBSTR(k, 3) AS INTEGER)) FROM "
                + "(SELECT kode AS k FROM obat UNION ALL SELECT obat_kode AS k FROM riwayat_stok) WHERE k LIKE 'OB%'";
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            int maks = rs.next() ? rs.getInt(1) : 0;
            return String.format("OB%03d", maks + 1);
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membuat kode obat.", e);
        }
    }

    /** Menyimpan obat baru dan mencatat stok awalnya (jika > 0) dalam satu transaksi. */
    public void simpanObatBaru(Obat o) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO obat (" + KOLOM + ") VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, o.getKode());
                    ps.setString(2, o.getNama());
                    ps.setString(3, o.getSatuan());
                    ps.setDouble(4, o.getHarga());
                    ps.setInt(5, o.getStok());
                    ps.setInt(6, o.getBatasMinimal());
                    ps.executeUpdate();
                }
                if (o.getStok() > 0) {
                    RiwayatStokDAO.catat(conn, o.getKode(), RiwayatStok.Jenis.STOK_AWAL,
                            o.getStok(), o.getStok(), "Obat baru ditambahkan");
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menyimpan obat baru.", e);
        }
    }

    /** Menambah stok dan mencatatnya ke riwayat dalam satu transaksi. @return stok terbaru setelah penambahan */
    public int tambahStok(String kode, int jumlah, String keterangan) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE obat SET stok = stok + ? WHERE kode = ?")) {
                    ps.setInt(1, jumlah);
                    ps.setString(2, kode);
                    if (ps.executeUpdate() == 0) throw new SQLException("Obat " + kode + " tidak ada di database.");
                }
                int stokBaru;
                try (PreparedStatement ps = conn.prepareStatement("SELECT stok FROM obat WHERE kode = ?")) {
                    ps.setString(1, kode);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        stokBaru = rs.getInt(1);
                    }
                }
                RiwayatStokDAO.catat(conn, kode, RiwayatStok.Jenis.TAMBAH, jumlah, stokBaru, keterangan);
                conn.commit();
                return stokBaru;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menambah stok obat.", e);
        }
    }

    /**
     * Menghapus obat dari persediaan. Riwayat stok dan resep lama tetap disimpan sebagai arsip.
     * Foreign key SQLite akan menolak DELETE selama masih ada riwayat yang menunjuk kode obat,
     * jadi pengecekan foreign key dimatikan khusus pada koneksi ini (skema dan data lama tidak diubah).
     */
    public void hapus(String kode) {
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM obat WHERE kode = ?")) {
            st.execute("PRAGMA foreign_keys = OFF;");
            ps.setString(1, kode);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAksesException("Gagal menghapus obat.", e);
        }
    }

    /** Mengubah data obat (nama, satuan, harga, batas minimal) tanpa mengubah jumlah stok. */
    public void ubah(String kode, String nama, String satuan, double harga, int batasMinimal) {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE obat SET nama = ?, satuan = ?, harga = ?, batas_minimal = ? WHERE kode = ?")) {
            ps.setString(1, nama);
            ps.setString(2, satuan);
            ps.setDouble(3, harga);
            ps.setInt(4, batasMinimal);
            ps.setString(5, kode);
            if (ps.executeUpdate() == 0) throw new SQLException("Obat " + kode + " tidak ada di database.");
        } catch (SQLException e) {
            throw new DataAksesException("Gagal mengubah data obat.", e);
        }
    }

    private Obat cariSatu(String sql, String parameter) {
        try (Connection conn = KoneksiDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, parameter);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? dariBaris(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAksesException("Gagal membaca data obat.", e);
        }
    }

    private Obat dariBaris(ResultSet rs) throws SQLException {
        return new Obat(rs.getString("kode"), rs.getString("nama"), rs.getString("satuan"),
                rs.getDouble("harga"), rs.getInt("stok"), rs.getInt("batas_minimal"));
    }
}
