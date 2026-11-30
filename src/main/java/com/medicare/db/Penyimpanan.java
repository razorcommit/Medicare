package com.medicare.db;

import com.medicare.service.DataKlinik;

import java.io.*;
import java.nio.file.*;

/**
 * Menyimpan dan memuat data ke file di komputer.
 * Lokasi default: ~/.medicore/medicore-data.dat (bisa diganti dengan -Dmedicore.data=/path/file.dat).
 * Penulisan dilakukan ke file sementara lalu dipindah, sehingga file lama tidak rusak jika proses terhenti di tengah jalan.
 */
public final class Penyimpanan {
    private final Path file;

    public Penyimpanan(Path file) { this.file = file; }

    public static Path lokasiDefault() {
        String custom = System.getProperty("medicore.data");
        if (custom != null && !custom.isBlank()) return Paths.get(custom);
        return Paths.get(System.getProperty("user.home"), ".medicore", "medicore-data.dat");
    }

    public Path getFile() { return file; }

    public boolean ada() { return Files.exists(file); }

    public DataKlinik muat() throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            // Hanya kelas MediCare dan tipe dasar Java yang boleh dibaca dari file.
            in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "com.medicare.**;java.lang.*;java.util.*;java.time.*;!*"));
            return (DataKlinik) in.readObject();
        }
    }

    public void simpan(DataKlinik data) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        if (dir != null) Files.createDirectories(dir);
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            out.writeObject(data);
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** File yang tidak bisa dibaca dipindahkan (bukan dihapus) agar masih bisa diperiksa. */
    public Path amankanFileRusak() throws IOException {
        Path bak = file.resolveSibling(file.getFileName() + ".rusak-" + System.currentTimeMillis());
        Files.move(file, bak, StandardCopyOption.REPLACE_EXISTING);
        return bak;
    }
}
