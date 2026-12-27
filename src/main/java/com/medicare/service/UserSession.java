package com.medicare.service;

import com.medicare.model.Role;
import com.medicare.model.User;

/**
 * Konteks sesi pengguna yang sedang login. Disimpan di lapisan Service agar
 * pengecekan hak akses tidak hanya bergantung pada tombol/panel di View.
 */
public final class UserSession {
    private User penggunaAktif;

    /** Mencatat pengguna aktif setelah autentikasi berhasil. */
    public synchronized void masuk(User pengguna) {
        if (pengguna == null) throw new IllegalArgumentException("Pengguna tidak valid.");
        this.penggunaAktif = pengguna;
    }

    /** Menghapus konteks pengguna aktif (logout). */
    public synchronized void keluar() {
        this.penggunaAktif = null;
    }

    /** Mengembalikan pengguna aktif, atau null jika belum login. */
    public synchronized User getPenggunaAktif() {
        return penggunaAktif;
    }

    /** True bila ada pengguna yang sedang login. */
    public synchronized boolean sedangMasuk() {
        return penggunaAktif != null;
    }

    /** Mengembalikan pengguna aktif atau melempar SecurityException bila belum login. */
    public synchronized User wajibMasuk() {
        if (penggunaAktif == null) {
            throw new SecurityException("Akses Ditolak: pengguna belum login.");
        }
        return penggunaAktif;
    }

    /**
     * Memastikan pengguna aktif memiliki salah satu peran yang diizinkan.
     * Dipakai sebagai pengaman lapisan Service (defense-in-depth).
     */
    public synchronized void wajibPeran(String aksi, Role... peranDiizinkan) {
        User u = wajibMasuk();
        if (peranDiizinkan != null) {
            for (Role r : peranDiizinkan) {
                if (u.getRole() == r) return;
            }
        }
        throw new SecurityException("Akses Ditolak: peran " + u.getRole().getLabel()
                + " tidak diizinkan untuk " + aksi + ".");
    }
}
