package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.UserDAO;
import com.medicare.model.Role;
import com.medicare.model.User;

import java.util.HashMap;
import java.util.Map;

/** Logika bisnis akun: login dan lupa password mandiri. */
public class AuthService {
    static final int MIN_PASSWORD = 6;
    private static final int MAKS_PERCOBAAN_RESET = 5;
    private static final long KUNCI_RESET_MS = 5 * 60 * 1000L;

    private static final class PercobaanReset {
        int gagal;
        long kunciSampai;
    }

    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final UserDAO userDAO = new UserDAO();
    private final UserSession sesi = new UserSession();
    private final Map<String, PercobaanReset> percobaanReset = new HashMap<>();

    AuthService(KonteksKlinik konteks) {
        this.konteks = konteks;
        this.data = konteks.data;
    }

    public User login(String username, String password) {
        for (User u : data.daftarUser) {
            if (u.cocok(username, password)) {
                sesi.masuk(u);
                return u;
            }
        }
        sesi.keluar();
        return null;
    }

    /** Menutup sesi aktif saat pengguna logout. */
    public void logout() {
        sesi.keluar();
    }

    /** Pengguna yang sedang login, atau null bila belum ada sesi. */
    public User penggunaAktif() {
        return sesi.getPenggunaAktif();
    }

    UserSession sesi() {
        return sesi;
    }

    public boolean usernameDipakai(String username) {
        if (username == null) return false;
        for (User u : data.daftarUser) if (u.getUsername().equalsIgnoreCase(username)) return true;
        return false;
    }

    /**
     * Lupa password oleh dokter, apoteker, atau kasir. Identitas diverifikasi dengan username + NIK.
     * Setelah {@value #MAKS_PERCOBAAN_RESET} kali gagal, username tersebut dikunci 5 menit.
     * Pesan gagal sengaja seragam agar tidak membocorkan username mana yang ada.
     */
    public synchronized void resetPasswordMandiri(String username, String nik, String passwordBaru) {
        username = username == null ? "" : username.trim();
        PercobaanReset p = percobaanReset.computeIfAbsent(username.toLowerCase(), k -> new PercobaanReset());
        long sekarang = System.currentTimeMillis();
        if (p.kunciSampai > sekarang) {
            long menit = (p.kunciSampai - sekarang + 59_999) / 60_000;
            throw new IllegalArgumentException("Terlalu banyak percobaan gagal. Coba lagi dalam " + menit + " menit.");
        }
        User u = null;
        for (User x : data.daftarUser) if (x.getUsername().equalsIgnoreCase(username)) { u = x; break; }
        boolean valid = u != null && u.getRole() != Role.ADMIN && u.cocokNik(nik);
        if (!valid) {
            if (++p.gagal >= MAKS_PERCOBAAN_RESET) { p.gagal = 0; p.kunciSampai = sekarang + KUNCI_RESET_MS; }
            throw new IllegalArgumentException("Username atau NIK tidak cocok.");
        }
        validasiPassword(passwordBaru);
        u.setPassword(passwordBaru);
        if (konteks.menggunakanDatabase()) {
            try {
                userDAO.simpan(u);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Password baru gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        percobaanReset.remove(username.toLowerCase());
        konteks.simpanBerkas();
    }

    static void validasiPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD)
            throw new IllegalArgumentException("Password minimal " + MIN_PASSWORD + " karakter.");
    }

    /** Menyimpan seluruh akun ke database; dipakai saat migrasi data lama melengkapi NIK akun demo. */
    void simpanSemuaAkunKeDatabase() {
        if (!konteks.menggunakanDatabase()) return;
        try {
            for (User u : data.daftarUser) userDAO.simpan(u);
        } catch (DataAksesException e) {
            throw new IllegalStateException("Akun demo gagal diperbarui di database.", e);
        }
    }
}
