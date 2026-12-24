-- =====================================================================
-- DATABASE SCHEMA: MediCare (Sistem Manajemen Klinik)
-- Kompatibel dengan SQLite (medicare.db)
-- =====================================================================
PRAGMA foreign_keys = ON;

-- Master poli (kode disamakan dengan enum model Poli).
CREATE TABLE IF NOT EXISTS poli (
    kode TEXT PRIMARY KEY,
    nama TEXT NOT NULL UNIQUE,
    tarif REAL NOT NULL DEFAULT 0 CHECK (tarif >= 0)
);
INSERT OR IGNORE INTO poli (kode, nama, tarif) VALUES
    ('ANAK', 'Poli Anak', 60000),
    ('IBU_HAMIL', 'Poli Ibu Hamil', 75000),
    ('THT', 'Poli THT', 70000),
    ('GIGI', 'Poli Gigi', 80000),
    ('UMUM', 'Poli Umum', 50000);

-- 1. TABEL DOKTER
CREATE TABLE IF NOT EXISTS dokter (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nama TEXT NOT NULL,
    nik TEXT NOT NULL UNIQUE,
    no_hp TEXT NOT NULL,
    poli TEXT NOT NULL REFERENCES poli(kode),
    jadwal TEXT NOT NULL
);

-- 2. TABEL USERS (Akun Login Sistem)
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    password_salt TEXT NOT NULL,
    nama_tampil TEXT NOT NULL,
    role TEXT NOT NULL,
    dokter_nik TEXT,
    nik TEXT,
    FOREIGN KEY (dokter_nik) REFERENCES dokter(nik) ON DELETE SET NULL
);

-- 3. TABEL OBAT
CREATE TABLE IF NOT EXISTS obat (
    kode TEXT PRIMARY KEY,
    nama TEXT NOT NULL,
    satuan TEXT NOT NULL,
    harga REAL NOT NULL DEFAULT 0,
    stok INTEGER NOT NULL DEFAULT 0,
    batas_minimal INTEGER NOT NULL DEFAULT 20
);

-- 4. TABEL PASIEN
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

-- 5. TABEL KUNJUNGAN (Antrean & Alur Pasien)
CREATE TABLE IF NOT EXISTS kunjungan (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    nomor_antrean TEXT NOT NULL UNIQUE,
    pasien_rm TEXT NOT NULL,
    dokter_nik TEXT NOT NULL,
    poli TEXT NOT NULL REFERENCES poli(kode),
    dokter_pemeriksa_nik TEXT,
    waktu_daftar TEXT NOT NULL,
    status TEXT NOT NULL,
    dipanggil INTEGER NOT NULL DEFAULT 0,
    diserahkan_oleh TEXT,
    FOREIGN KEY (pasien_rm) REFERENCES pasien(no_rekam_medis),
    FOREIGN KEY (dokter_nik) REFERENCES dokter(nik),
    FOREIGN KEY (dokter_pemeriksa_nik) REFERENCES dokter(nik)
);

-- 6. TABEL PEMERIKSAAN
CREATE TABLE IF NOT EXISTS pemeriksaan (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    kunjungan_antrean TEXT NOT NULL UNIQUE,
    tinggi_badan REAL,
    berat_badan REAL,
    tekanan_darah TEXT,
    alergi TEXT,
    riwayat_penyakit TEXT,
    diagnosis TEXT NOT NULL,
    FOREIGN KEY (kunjungan_antrean) REFERENCES kunjungan(nomor_antrean) ON DELETE CASCADE
);

-- 7. TABEL ITEM RESEP OBAT
CREATE TABLE IF NOT EXISTS resep_item (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    pemeriksaan_id INTEGER NOT NULL,
    obat_kode TEXT NOT NULL REFERENCES obat(kode),
    jumlah INTEGER NOT NULL DEFAULT 1,
    aturan_pakai TEXT NOT NULL,
    FOREIGN KEY (pemeriksaan_id) REFERENCES pemeriksaan(id) ON DELETE CASCADE,
    FOREIGN KEY (obat_kode) REFERENCES obat(kode)
);

-- 8. TABEL PEMBAYARAN / TRANSAKSI
CREATE TABLE IF NOT EXISTS pembayaran (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    kunjungan_antrean TEXT NOT NULL UNIQUE,
    kode_transaksi TEXT NOT NULL UNIQUE,
    metode TEXT NOT NULL DEFAULT 'CASH',
    tagihan REAL NOT NULL DEFAULT 0,
    dibayar REAL NOT NULL DEFAULT 0,
    kembalian REAL NOT NULL DEFAULT 0,
    waktu TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'SUKSES',
    FOREIGN KEY (kunjungan_antrean) REFERENCES kunjungan(nomor_antrean) ON DELETE CASCADE
);

-- 9. TABEL PENGGANTIAN DOKTER
CREATE TABLE IF NOT EXISTS penggantian_dokter (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    dokter_asal_nik TEXT NOT NULL,
    dokter_pengganti_nik TEXT NOT NULL,
    tanggal TEXT NOT NULL,
    alasan TEXT,
    FOREIGN KEY (dokter_asal_nik) REFERENCES dokter(nik),
    FOREIGN KEY (dokter_pengganti_nik) REFERENCES dokter(nik)
);

-- 10. TABEL RIWAYAT STOK OBAT
CREATE TABLE IF NOT EXISTS riwayat_stok (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    obat_kode TEXT NOT NULL REFERENCES obat(kode),
    jenis TEXT NOT NULL,
    jumlah INTEGER NOT NULL,
    stok_sesudah INTEGER NOT NULL,
    keterangan TEXT,
    waktu TEXT NOT NULL
);

-- 11. TABEL PENGELUARAN (FINANCE)
CREATE TABLE IF NOT EXISTS pengeluaran (
    id TEXT PRIMARY KEY,
    tanggal TEXT NOT NULL,
    kategori TEXT NOT NULL,
    keterangan TEXT,
    jumlah REAL NOT NULL DEFAULT 0
);

-- 12. TABEL COUNTER SISTEM
CREATE TABLE IF NOT EXISTS counters (
    kunci TEXT PRIMARY KEY,
    nilai INTEGER NOT NULL DEFAULT 0
);
