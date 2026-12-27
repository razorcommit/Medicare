package com.medicare;

import com.medicare.model.Role;
import com.medicare.model.User;
import com.medicare.service.KlinikService;
import com.medicare.util.PasswordUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Uji keamanan sederhana tanpa JUnit (cukup JDK).
 * Cara menjalankan di NetBeans: klik kanan file ini -> Run File (Shift+F6).
 * Uji memakai salinan medicare.db di folder sementara, jadi database proyek tidak diubah.
 */
public class UjiKeamanan {
    private static int lolos = 0, gagal = 0;

    private static void cek(String nama, boolean kondisi) {
        if (kondisi) {
            lolos++;
            System.out.println("[LOLOS] " + nama);
        } else {
            gagal++;
            System.out.println("[GAGAL] " + nama);
        }
    }

    private static Path cariDatabase() {
        Path dariKerja = Paths.get("medicare.db").toAbsolutePath().normalize();
        if (Files.isRegularFile(dariKerja)) return dariKerja;
        try {
            Path lokasi = Paths.get(UjiKeamanan.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path folder = Files.isDirectory(lokasi) ? lokasi : lokasi.getParent();
            for (int i = 0; i < 5 && folder != null; i++, folder = folder.getParent()) {
                Path calon = folder.resolve("medicare.db");
                if (Files.isRegularFile(calon)) return calon;
            }
        } catch (Exception e) {
            // lanjut ke pesan di bawah
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        Path dbAsli = cariDatabase();
        if (dbAsli == null) {
            System.out.println("[GAGAL] medicare.db tidak ditemukan. Jalankan file ini dari folder proyek MediCare.");
            System.exit(1);
        }

        // 1. Siapkan salinan database agar database asli aman.
        Path folderUji = Files.createTempDirectory("medicore-uji-keamanan-");
        Path dbUji = folderUji.resolve("medicare.db");
        Files.copy(dbAsli, dbUji, StandardCopyOption.REPLACE_EXISTING);
        System.setProperty("medicore.db", dbUji.toString());
        System.setProperty("medicore.data", folderUji.resolve("medicore-data.dat").toString());
        System.out.println("Uji memakai salinan database: " + dbUji);
        System.out.println();

        // 2. Utilitas password.
        String salt = PasswordUtil.buatSalt();
        String hash = PasswordUtil.hash("rahasia123", salt);
        cek("Hash bukan plaintext", !hash.equals("rahasia123") && !hash.contains("rahasia123"));
        cek("Salt acak 16 byte (Base64)", !salt.equals(PasswordUtil.buatSalt()));
        cek("Verifikasi password benar", PasswordUtil.cocok("rahasia123", salt, hash));
        cek("Verifikasi password salah ditolak", !PasswordUtil.cocok("salah", salt, hash));
        cek("Salt tidak valid ditolak aman", !PasswordUtil.cocok("rahasia123", "bukan-base64-!", hash));

        User u = new User("uji", "rahasia123", "Pengguna Uji", Role.KASIR, null);
        cek("User baru memakai PasswordUtil", u.cocok("uji", "rahasia123") && !u.cocok("uji", "salah"));
        cek("Hash user berbeda tiap salt", !u.getHash().equals(hash));

        // 3. Login kompatibel dengan database lama + sesi.
        KlinikService layanan = new KlinikService();
        boolean ditolak = false;
        try {
            layanan.tambahObatBaru("X", "tablet", 1000, 1);
        } catch (SecurityException e) {
            ditolak = e.getMessage().contains("Akses Ditolak");
        }
        cek("Tanpa login, operasi sensitif ditolak Service", ditolak);

        User admin = layanan.login("admin", "admin123");
        cek("Login admin dari database lama berhasil", admin != null && admin.getRole() == Role.ADMIN);
        cek("Sesi aktif berisi pengguna login", layanan.getPenggunaAktif() == admin);

        cek("Login password salah ditolak", layanan.login("admin", "salah") == null);
        cek("Sesi dibersihkan saat login gagal", layanan.getPenggunaAktif() == null);

        // 4. RBAC di Service.
        User kasir = layanan.login("kasir", "kasir123");
        cek("Login kasir berhasil", kasir != null && kasir.getRole() == Role.KASIR);
        ditolak = false;
        try {
            layanan.tambahDokterBaru(null, null, null, null, null, null, null);
        } catch (SecurityException e) {
            ditolak = e.getMessage().contains("Akses Ditolak");
        }
        cek("KASIR ditolak menambah dokter", ditolak);

        ditolak = false;
        try {
            layanan.tambahObatBaru("X", "tablet", 1000, 1);
        } catch (SecurityException e) {
            ditolak = e.getMessage().contains("Akses Ditolak");
        }
        cek("KASIR ditolak menambah obat", ditolak);

        User apoteker = layanan.login("apoteker", "apoteker123");
        cek("Login apoteker berhasil", apoteker != null && apoteker.getRole() == Role.APOTEKER);
        boolean boleh = true;
        try {
            layanan.tambahObatBaru("Obat Uji Keamanan", "tablet", 1000, 1);
        } catch (Exception e) {
            boleh = false;
            System.out.println("  error: " + e);
        }
        cek("APOTEKER boleh menambah obat (uji di DB salinan)", boleh);

        // 5. Logout benar-benar menghapus sesi.
        layanan.logout();
        cek("Logout mengosongkan sesi", layanan.getPenggunaAktif() == null);
        ditolak = false;
        try {
            layanan.tambahObatBaru("X", "tablet", 1000, 1);
        } catch (SecurityException e) {
            ditolak = true;
        }
        cek("Setelah logout, operasi sensitif ditolak lagi", ditolak);

        System.out.println();
        System.out.println("HASIL: lolos=" + lolos + ", gagal=" + gagal);
        System.exit(gagal == 0 ? 0 : 1);
    }
}
