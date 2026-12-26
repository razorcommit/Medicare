package com.medicare.service;

/** Pembantu kecil untuk membaca nominal rupiah dari isian teks bebas (mis. "Rp 15.000" -> 15000). */
final class Uang {
    private Uang() {}

    static double baca(String teks) {
        String asli = teks == null ? "" : teks.trim();
        // Tanda minus dipertahankan agar nominal negatif ditolak aturan bisnis, bukan berubah jadi positif.
        boolean negatif = asli.indexOf('-') >= 0;
        String angka = asli.replaceAll("[^0-9]", "");
        if (angka.isEmpty()) return 0;
        try {
            double nilai = Double.parseDouble(angka);
            return negatif ? -nilai : nilai;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
