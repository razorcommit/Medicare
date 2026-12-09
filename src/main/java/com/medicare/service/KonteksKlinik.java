package com.medicare.service;

import com.medicare.db.PenyimpananData;

/** Data aplikasi yang dipakai bersama oleh semua service, beserta cara menyimpannya. */
final class KonteksKlinik {
    final DataKlinik data;
    private final PenyimpananData penyimpanan;

    KonteksKlinik(DataKlinik data, PenyimpananData penyimpanan) {
        this.data = data;
        this.penyimpanan = penyimpanan;
    }

    boolean menggunakanDatabase() { return penyimpanan.isMenggunakanDatabase(); }

    /**
     * Menyimpan hanya salinan file cadangan. Pakai ini setelah perubahan sudah ditulis lewat DAO,
     * agar SQLite tidak menerima penulisan ganda (DAO lalu snapshot).
     */
    void simpanBerkas() { penyimpanan.simpanBerkas(data); }
}
