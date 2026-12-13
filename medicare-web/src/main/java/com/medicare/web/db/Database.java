package com.medicare.web.db;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Satu-satunya pintu koneksi ke file SQLite milik aplikasi desktop.
 *
 * Penting:
 * - Path database harus menunjuk ke file yang sama dengan yang dipakai desktop.
 * - busy_timeout + WAL supaya web dan desktop bisa menulis bergantian tanpa "database is locked".
 */
@Component
public class Database {

    private static final Logger log = LoggerFactory.getLogger(Database.class);

    private final Path file;
    private final boolean otomatis;

    public Database(@Value("${medicare.db.path:}") String configured,
                    @Value("${medicare.db.candidates:}") String candidates) {
        // Urutan prioritas: -Dmedicore.db=... (sama seperti desktop), lalu application.properties.
        // Bila keduanya kosong, pilih otomatis file medicare.db yang paling baru diubah.
        String p = System.getProperty("medicore.db");
        if (p == null || p.isBlank()) {
            p = configured;
        }

        if (p != null && !p.isBlank()) {
            this.file = Paths.get(p.trim()).toAbsolutePath().normalize();
            this.otomatis = false;
        } else {
            this.file = pilihTerbaru(candidates);
            this.otomatis = true;
        }

        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("""
                    File database SQLite tidak ditemukan: %s

                    Perbaiki dengan salah satu cara:
                      1. Ubah medicare.db.path di src/main/resources/application.properties
                      2. Set environment variable MEDICARE_DB ke path file .db
                      3. Jalankan dengan -Dmedicore.db=<path file .db>
                    """.formatted(file));
        }
        log.info("Database SQLite yang dipakai: {}{}", file,
                otomatis ? "  (dipilih otomatis: file medicare.db terbaru)" : "");
    }

    /**
     * Mode otomatis: pilih file medicare.db yang paling terakhir diubah dari daftar kandidat.
     * Tujuannya supaya web memakai database yang sama dengan aplikasi desktop yang terakhir dijalankan,
     * meskipun di komputer ada beberapa salinan proyek.
     */
    private static Path pilihTerbaru(String candidates) {
        if (candidates == null || candidates.isBlank()) {
            return Paths.get("medicare.db").toAbsolutePath().normalize();
        }

        Path terpilih = null;
        long waktuTerpilih = Long.MIN_VALUE;
        StringBuilder ditemukan = new StringBuilder();

        for (String bagian : candidates.split(",")) {
            String kandidat = bagian.trim();
            if (kandidat.isEmpty()) continue;

            Path path = Paths.get(kandidat).toAbsolutePath().normalize();
            if (!Files.isRegularFile(path)) continue;

            try {
                long waktu = Files.getLastModifiedTime(path).toMillis();
                ditemukan.append("\n  - ").append(path).append("  (").append(waktu).append(')');
                if (waktu > waktuTerpilih) {
                    waktuTerpilih = waktu;
                    terpilih = path;
                }
            } catch (Exception e) {
                log.warn("Tidak bisa membaca waktu file {}: {}", path, e.getMessage());
            }
        }

        if (terpilih == null) {
            throw new IllegalStateException("""
                    Tidak ada file medicare.db pada daftar kandidat.
                    Set environment variable MEDICARE_DB ke path file .db milik desktop,
                    atau isi medicare.db.path di application.properties.
                    """);
        }

        log.info("Kandidat database yang ditemukan:{}", ditemukan);
        return terpilih;
    }

    public Path getFile() {
        return file;
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA busy_timeout = 5000");
            st.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

    @PostConstruct
    public void siapkan() {
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            try {
                st.execute("PRAGMA journal_mode = WAL");
                st.execute("PRAGMA synchronous = NORMAL");
            } catch (SQLException e) {
                log.warn("Gagal mengaktifkan WAL (mungkin file di folder network): {}", e.getMessage());
            }

            pastikanTabelInti(st);

            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pendaftaran_web (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        kode_tiket TEXT NOT NULL UNIQUE,
                        nama TEXT NOT NULL,
                        nik TEXT NOT NULL,
                        no_hp TEXT NOT NULL DEFAULT '',
                        alamat TEXT,
                        keluhan TEXT NOT NULL,
                        poli TEXT NOT NULL,
                        jenis_pasien TEXT NOT NULL DEFAULT 'Reguler',
                        no_bpjs TEXT,
                        dokter_nik TEXT NOT NULL,
                        dokter_nama TEXT NOT NULL,
                        no_rekam_medis TEXT NOT NULL,
                        nomor_antrean TEXT NOT NULL,
                        waktu_daftar TEXT NOT NULL,
                        ip TEXT
                    )
                    """);
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_pendaftaran_web_nik ON pendaftaran_web(nik)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_pendaftaran_web_kode ON pendaftaran_web(kode_tiket)");

            log.info("Database siap. Tabel pendaftaran_web tersedia.");
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyiapkan database: " + e.getMessage(), e);
        }
    }

    private void pastikanTabelInti(Statement st) throws SQLException {
        try (ResultSet rs = st.executeQuery(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' "
                        + "AND name IN ('dokter','pasien','kunjungan','counters')")) {
            rs.next();
            if (rs.getInt(1) < 4) {
                throw new IllegalStateException("""
                        File %s bukan database MediCare yang valid.
                        Tabel dokter/pasien/kunjungan/counters tidak lengkap.
                        Pastikan path menunjuk ke medicare.db milik aplikasi desktop.
                        """.formatted(file));
            }
        }
        st.executeUpdate("CREATE TABLE IF NOT EXISTS counters (kunci TEXT PRIMARY KEY, nilai INTEGER NOT NULL DEFAULT 0)");
    }
}
