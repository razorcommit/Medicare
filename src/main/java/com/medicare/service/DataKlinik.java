package com.medicare.service;

import com.medicare.model.*;

import java.io.Serializable;
import java.util.*;

/** Seluruh data aplikasi dalam satu objek, supaya relasi antar objek (dokter, kunjungan, akun) ikut tersimpan utuh. */
public class DataKlinik implements Serializable {
    private static final long serialVersionUID = 1L;

    final List<User> daftarUser = new ArrayList<>();
    final List<Dokter> daftarDokter = new ArrayList<>();
    final List<Obat> daftarObat = new ArrayList<>();
    final List<Pasien> daftarPasien = new ArrayList<>();
    final List<Kunjungan> daftarKunjungan = new ArrayList<>();
    final List<PenggantianDokter> daftarPenggantian = new ArrayList<>();
    final List<Pengeluaran> daftarPengeluaran = new ArrayList<>();
    final Map<Poli, Integer> counterAntrean = new EnumMap<>(Poli.class);
    int counterRM = 0;
    int counterTransaksi = 0;

    public List<User> getDaftarUser() { return daftarUser; }
    public List<Dokter> getDaftarDokter() { return daftarDokter; }
    public List<Obat> getDaftarObat() { return daftarObat; }
    public List<Pasien> getDaftarPasien() { return daftarPasien; }
    public List<Kunjungan> getDaftarKunjungan() { return daftarKunjungan; }
    public List<PenggantianDokter> getDaftarPenggantian() { return daftarPenggantian; }
    public List<Pengeluaran> getDaftarPengeluaran() { return daftarPengeluaran; }
    public Map<Poli, Integer> getCounterAntrean() { return counterAntrean; }
    public int getCounterRM() { return counterRM; }
    public void setCounterRM(int counterRM) { this.counterRM = counterRM; }
    public int getCounterTransaksi() { return counterTransaksi; }
    public void setCounterTransaksi(int counterTransaksi) { this.counterTransaksi = counterTransaksi; }
}
