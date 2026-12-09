package com.medicare.service;

/** Pembantu kecil untuk membaca nominal rupiah dari isian teks bebas (mis. "Rp 15.000" -> 15000). */
final class Uang {
    private Uang() {}

    static double baca(String teks) {
        String angka = teks == null ? "" : teks.replaceAll("[^0-9]", "");
        if (angka.isEmpty()) return 0;
        try {
            return Double.parseDouble(angka);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
