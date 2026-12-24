package com.medicare.db;

import com.medicare.service.DataKlinik;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.function.Consumer;

/**
 * Pintu tunggal penyimpanan data aplikasi untuk lapisan Service.
 * Mengurus pilihan SQLite atau file cadangan, migrasi data lama, dan penanganan file rusak,
 * sehingga Service tidak perlu mengimpor java.sql, java.io, maupun java.nio.
 */
public class PenyimpananData {
    private final Penyimpanan file;
    private final PenyimpananDatabase db = new PenyimpananDatabase();
    private boolean menggunakanDatabase = false;
    private String peringatanMuat;
    private Consumer<String> penangananError = msg -> System.err.println(msg);

    public PenyimpananData() { this(Penyimpanan.lokasiDefault()); }

    public PenyimpananData(Path lokasiFile) { this.file = new Penyimpanan(lokasiFile); }

    /** Memuat data dari SQLite (atau file cadangan). Mengembalikan null bila belum ada data sama sekali. */
    public DataKlinik muat() {
        DataKlinik data = null;

        // 1. Coba SQLite
        if (KoneksiDatabase.isTersedia()) {
            try {
                if (db.adaData()) {
                    data = db.muat();
                    menggunakanDatabase = true;
                } else if (file.ada()) {
                    // Migrasi otomatis dari file lokal yang sudah ada ke SQLite
                    try {
                        data = file.muat();
                        db.simpan(data);
                        menggunakanDatabase = true;
                    } catch (Exception ex) {
                        data = null;
                    }
                }
            } catch (SQLException e) {
                System.err.println("Gagal memuat data dari SQLite, beralih ke penyimpanan file: " + e.getMessage());
                data = null;
            }
        }

        // 2. Jika SQLite belum ada data, gunakan file bila ada
        if (data == null && file.ada()) {
            try {
                data = file.muat();
            } catch (IOException | ClassNotFoundException | RuntimeException e) {
                data = null;
                try {
                    Path bak = file.amankanFileRusak();
                    peringatanMuat = "File data tidak dapat dibaca (" + e.getMessage() + ").\n"
                            + "File lama dipindahkan ke:\n" + bak + "\nAplikasi dimulai dengan data awal.";
                } catch (IOException ex) {
                    peringatanMuat = "File data tidak dapat dibaca dan tidak bisa diamankan: " + ex.getMessage();
                }
            }
        }
        return data;
    }

    /** Menyimpan data awal (pertama kali dijalankan): ke SQLite bila tersedia, lalu ke file. */
    public void simpanDataAwal(DataKlinik data) {
        if (KoneksiDatabase.isTersedia()) {
            try {
                db.simpan(data);
                menggunakanDatabase = true;
            } catch (SQLException ignored) {}
        }
        simpan(data);
    }

    /** Menyimpan seluruh data. Kegagalan dilaporkan lewat penanganan error, bukan dilempar. */
    public void simpan(DataKlinik data) {
        if (menggunakanDatabase) {
            try {
                db.simpan(data);
            } catch (SQLException e) {
                penangananError.accept("Data gagal disimpan ke SQLite:\n" + e.getMessage());
            }
        }
        try {
            file.simpan(data);
        } catch (IOException e) {
            if (!menggunakanDatabase) {
                penangananError.accept("Data gagal disimpan ke " + file.getFile() + ":\n" + e.getMessage());
            }
        }
    }

    public boolean isMenggunakanDatabase() { return menggunakanDatabase; }

    /** Pesan jika file data lama rusak saat dimuat; null jika normal. */
    public String getPeringatanMuat() { return peringatanMuat; }

    public String getLokasiFile() { return file.getFile().toString(); }

    public void setPenangananError(Consumer<String> handler) { this.penangananError = handler; }
}
