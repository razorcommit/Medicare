package com.medicare.db;

import com.medicare.service.DataKlinik;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.function.Consumer;

/**
 * Pintu tunggal penyimpanan data aplikasi untuk lapisan Service.
 * SQLite adalah sumber data utama. File serialisasi hanya dibaca satu kali untuk migrasi
 * data lama; semua penulisan setelah itu hanya menuju SQLite.
 */
public class PenyimpananData {
    private final Penyimpanan file;
    private final PenyimpananDatabase db = new PenyimpananDatabase();
    private boolean menggunakanDatabase = false;
    private String peringatanMuat;
    private Consumer<String> penangananError = msg -> System.err.println(msg);

    public PenyimpananData() { this(Penyimpanan.lokasiDefault()); }

    public PenyimpananData(Path lokasiFile) { this.file = new Penyimpanan(lokasiFile); }

    /** Memuat dari SQLite; mengimpor file lama hanya bila database belum berisi data. */
    public DataKlinik muat() {
        try {
            if (db.adaData()) {
                DataKlinik data = db.muat();
                menggunakanDatabase = true;
                return data;
            }
            if (!file.ada()) return null;

            // Migrasi satu kali dari versi lama. File lama tidak lagi menjadi fallback.
            try {
                DataKlinik dataLama = file.muat();
                db.simpan(dataLama);
                menggunakanDatabase = true;
                peringatanMuat = "Data lama berhasil diimpor ke SQLite. File sumber tetap disimpan sebagai arsip.";
                return dataLama;
            } catch (IOException | ClassNotFoundException | RuntimeException ex) {
                peringatanMuat = "Database SQLite kosong dan file migrasi lama tidak dapat dibaca: " + ex.getMessage();
                return null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Tidak dapat membaca database SQLite: " + e.getMessage(), e);
        }
    }

    /** Menyimpan data awal hanya ke SQLite. */
    public void simpanDataAwal(DataKlinik data) {
        simpan(data);
    }

    /** Menyimpan seluruh data hanya ke SQLite; tidak ada fallback file diam-diam. */
    public void simpan(DataKlinik data) {
        try {
            db.simpan(data);
            menggunakanDatabase = true;
        } catch (SQLException e) {
            penangananError.accept("Data gagal disimpan ke SQLite:\n" + e.getMessage());
            throw new IllegalStateException("Data tidak tersimpan di SQLite.", e);
        }
    }

    /**
     * Menyimpan hanya salinan file cadangan (tanpa menyentuh SQLite). Dipakai setelah perubahan sudah
     * ditulis lewat DAO, supaya SQLite tidak menerima penulisan ganda. Kegagalan menulis cadangan
     * tidak menggagalkan transaksi karena sumber data utama tetap SQLite.
     */
    public void simpanBerkas(DataKlinik data) {
        try {
            file.simpan(data);
        } catch (IOException e) {
            penangananError.accept("Salinan cadangan gagal ditulis:\n" + e.getMessage());
        }
    }

    public boolean isMenggunakanDatabase() { return menggunakanDatabase; }

    /** Pesan hasil migrasi legacy; null jika tidak ada pesan. */
    public String getPeringatanMuat() { return peringatanMuat; }

    public String getLokasiFile() { return KoneksiDatabase.getLokasiDatabase(); }

    public void setPenangananError(Consumer<String> handler) { this.penangananError = handler; }
}