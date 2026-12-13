package com.medicare.db;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Pengelola koneksi JDBC ke database SQLite (Serverless / File-based).
 * Database tersimpan otomatis dalam satu file `medicare.db`.
 * Tidak membutuhkan instalasi server eksternal seperti XAMPP/MySQL.
 */
public final class KoneksiDatabase {
    private static final String DEFAULT_DB_FILE = "medicare.db";
    private static final String DB_FILE_PATH = System.getProperty("medicore.db", DEFAULT_DB_FILE);
    private static final String DB_URL = "jdbc:sqlite:" + DB_FILE_PATH;

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            System.err.println("Driver SQLite JDBC tidak ditemukan: " + e.getMessage());
        }
    }

    private KoneksiDatabase() {}

    /**
     * Memeriksa apakah SQLite driver tersedia dan siap dipakai.
     */
    public static boolean isTersedia() {
        try (Connection c = getConnection()) {
            return c != null && !c.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Mendapatkan path absolut file database SQLite.
     */
    public static String getLokasiDatabase() {
        return new File(DB_FILE_PATH).getAbsolutePath();
    }

    /**
     * Mendapatkan koneksi aktif ke database SQLite.
     */
    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        // Aktifkan foreign keys di SQLite
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON;");
            // Tunggu sebentar bila web sedang menulis, supaya tidak langsung "database is locked".
            st.execute("PRAGMA busy_timeout = 5000;");
        }
        return conn;
    }

    /**
     * Inisialisasi skema tabel jika belum ada di database SQLite.
     */
    public static void inisialisasiSkema() {
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS poli (
                    kode TEXT PRIMARY KEY,
                    nama TEXT NOT NULL UNIQUE,
                    tarif REAL NOT NULL DEFAULT 0 CHECK (tarif >= 0)
                );
            """);
            st.executeUpdate("""
                INSERT OR IGNORE INTO poli (kode, nama, tarif) VALUES
                ('ANAK', 'Poli Anak', 60000),
                ('IBU_HAMIL', 'Poli Ibu Hamil', 75000),
                ('THT', 'Poli THT', 70000),
                ('GIGI', 'Poli Gigi', 80000),
                ('UMUM', 'Poli Umum', 50000);
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS dokter (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    nama TEXT NOT NULL,
                    nik TEXT NOT NULL UNIQUE,
                    no_hp TEXT NOT NULL,
                    poli TEXT NOT NULL REFERENCES poli(kode),
                    jadwal TEXT NOT NULL
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT NOT NULL UNIQUE,
                    password_hash TEXT NOT NULL,
                    password_salt TEXT NOT NULL,
                    nama_tampil TEXT NOT NULL,
                    role TEXT NOT NULL,
                    dokter_nik TEXT REFERENCES dokter(nik) ON DELETE SET NULL,
                    nik TEXT
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS obat (
                    kode TEXT PRIMARY KEY,
                    nama TEXT NOT NULL,
                    satuan TEXT NOT NULL,
                    harga REAL NOT NULL DEFAULT 0,
                    stok INTEGER NOT NULL DEFAULT 0,
                    batas_minimal INTEGER NOT NULL DEFAULT 20
                );
            """);

            // Database lama belum punya kolom batas_minimal; tambahkan tanpa menghapus data.
            boolean batasBaru = false;
            try {
                st.executeUpdate("ALTER TABLE obat ADD COLUMN batas_minimal INTEGER NOT NULL DEFAULT 20;");
                batasBaru = true;
            } catch (SQLException ignored) {}

            // Saat kolom baru ditambahkan, isi batas minimal data contoh agar sesuai rancangan.
            if (batasBaru) {
                st.executeUpdate("""
                    UPDATE obat SET batas_minimal = CASE kode
                        WHEN 'OB001' THEN 50
                        WHEN 'OB002' THEN 50
                        WHEN 'OB003' THEN 30
                        WHEN 'OB004' THEN 20
                        WHEN 'OB005' THEN 40
                        WHEN 'OB006' THEN 30
                        WHEN 'OB007' THEN 10
                        WHEN 'OB008' THEN 10
                        WHEN 'OB009' THEN 10
                        WHEN 'OB010' THEN 15
                        ELSE batas_minimal END
                    WHERE kode IN ('OB001','OB002','OB003','OB004','OB005','OB006','OB007','OB008','OB009','OB010');
                """);
            }

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS riwayat_stok (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    obat_kode TEXT NOT NULL REFERENCES obat(kode),
                    jenis TEXT NOT NULL,
                    jumlah INTEGER NOT NULL,
                    stok_sesudah INTEGER NOT NULL,
                    keterangan TEXT,
                    waktu TEXT NOT NULL
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pasien (
                    no_rekam_medis TEXT PRIMARY KEY,
                    nama TEXT NOT NULL,
                    nik TEXT NOT NULL,
                    no_hp TEXT NOT NULL,
                    alamat TEXT,
                    keluhan TEXT,
                    jenis_pasien TEXT NOT NULL DEFAULT 'Reguler',
                    no_bpjs TEXT
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS kunjungan (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    nomor_antrean TEXT NOT NULL UNIQUE,
                    pasien_rm TEXT NOT NULL REFERENCES pasien(no_rekam_medis),
                    dokter_nik TEXT NOT NULL REFERENCES dokter(nik),
                    poli TEXT NOT NULL REFERENCES poli(kode),
                    dokter_pemeriksa_nik TEXT REFERENCES dokter(nik) ON DELETE SET NULL,
                    waktu_daftar TEXT NOT NULL,
                    status TEXT NOT NULL,
                    dipanggil INTEGER NOT NULL DEFAULT 0,
                    diserahkan_oleh TEXT
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pemeriksaan (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    kunjungan_antrean TEXT NOT NULL UNIQUE REFERENCES kunjungan(nomor_antrean) ON DELETE CASCADE,
                    tinggi_badan REAL,
                    berat_badan REAL,
                    tekanan_darah TEXT,
                    alergi TEXT,
                    riwayat_penyakit TEXT,
                    diagnosis TEXT NOT NULL
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS resep_item (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    pemeriksaan_id INTEGER NOT NULL REFERENCES pemeriksaan(id) ON DELETE CASCADE,
                    obat_kode TEXT NOT NULL REFERENCES obat(kode),
                    jumlah INTEGER NOT NULL DEFAULT 1,
                    aturan_pakai TEXT NOT NULL
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pembayaran (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    kunjungan_antrean TEXT NOT NULL UNIQUE REFERENCES kunjungan(nomor_antrean),
                    kode_transaksi TEXT NOT NULL UNIQUE,
                    metode TEXT NOT NULL DEFAULT 'CASH',
                    tagihan REAL NOT NULL DEFAULT 0,
                    dibayar REAL NOT NULL DEFAULT 0,
                    kembalian REAL NOT NULL DEFAULT 0,
                    waktu TEXT NOT NULL,
                    status TEXT NOT NULL DEFAULT 'SUKSES'
                );
            """);

            try {
                st.executeUpdate("ALTER TABLE pembayaran ADD COLUMN status TEXT DEFAULT 'SUKSES';");
            } catch (SQLException ignored) {}

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS penggantian_dokter (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    dokter_asal_nik TEXT NOT NULL REFERENCES dokter(nik),
                    dokter_pengganti_nik TEXT NOT NULL REFERENCES dokter(nik),
                    tanggal TEXT NOT NULL,
                    alasan TEXT
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pengeluaran (
                    id TEXT PRIMARY KEY,
                    tanggal TEXT NOT NULL,
                    kategori TEXT NOT NULL,
                    keterangan TEXT,
                    jumlah REAL NOT NULL DEFAULT 0
                );
            """);

            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS counters (
                    kunci TEXT PRIMARY KEY,
                    nilai INTEGER NOT NULL DEFAULT 0
                );
            """);

            // Tabel pada instalasi lama tidak bisa diberi FOREIGN KEY dengan ALTER TABLE.
            // Trigger berikut menegakkan referensi yang sama tanpa menghapus/membangun ulang data lama.
            pasangTriggerReferensi(st, "dokter", "poli", "NEW.poli", "kode");
            pasangTriggerReferensi(st, "kunjungan", "pasien", "NEW.pasien_rm", "no_rekam_medis");
            pasangTriggerReferensi(st, "kunjungan", "dokter", "NEW.dokter_nik", "nik");
            pasangTriggerReferensi(st, "kunjungan", "poli", "NEW.poli", "kode");
            pasangTriggerReferensiOpsional(st, "kunjungan", "dokter", "NEW.dokter_pemeriksa_nik", "nik");
            pasangTriggerReferensi(st, "pemeriksaan", "kunjungan", "NEW.kunjungan_antrean", "nomor_antrean");
            pasangTriggerReferensi(st, "resep_item", "pemeriksaan", "NEW.pemeriksaan_id", "id");
            pasangTriggerReferensi(st, "resep_item", "obat", "NEW.obat_kode", "kode");
            pasangTriggerReferensi(st, "pembayaran", "kunjungan", "NEW.kunjungan_antrean", "nomor_antrean");
            pasangTriggerReferensi(st, "riwayat_stok", "obat", "NEW.obat_kode", "kode");
            pasangTriggerReferensi(st, "penggantian_dokter", "dokter", "NEW.dokter_asal_nik", "nik");
            pasangTriggerReferensi(st, "penggantian_dokter", "dokter", "NEW.dokter_pengganti_nik", "nik");
        } catch (SQLException e) {
            System.err.println("Peringatan inisialisasi skema SQLite: " + e.getMessage());
        }
    }

    private static void pasangTriggerReferensi(Statement st, String tabel, String induk,
                                                String nilai, String kolomInduk) throws SQLException {
        pasangTriggerReferensi(st, tabel, induk, nilai, kolomInduk, false);
    }

    private static void pasangTriggerReferensiOpsional(Statement st, String tabel, String induk,
                                                        String nilai, String kolomInduk) throws SQLException {
        pasangTriggerReferensi(st, tabel, induk, nilai, kolomInduk, true);
    }

    private static void pasangTriggerReferensi(Statement st, String tabel, String induk,
                                                String nilai, String kolomInduk, boolean opsional) throws SQLException {
        String error = "Referensi " + tabel + " -> " + induk + " tidak valid";
        for (String aksi : new String[]{"INSERT", "UPDATE"}) {
            String when = (opsional ? nilai + " IS NOT NULL AND " : "")
                    + "NOT EXISTS (SELECT 1 FROM " + induk + " WHERE " + kolomInduk + " = " + nilai + ")";
            String kolomChild = nilai.replace("NEW.", "");
            String nama = "cek_" + tabel + "_" + kolomChild + "_" + aksi.toLowerCase();
            st.executeUpdate("CREATE TRIGGER IF NOT EXISTS " + nama + " BEFORE " + aksi + " ON " + tabel
                    + " WHEN " + when + " BEGIN SELECT RAISE(ABORT, '" + error + "'); END;");
        }
    }
}
