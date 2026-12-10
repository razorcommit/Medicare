package com.medicare.model;

/** Ringkasan kunjungan dan pendapatan yang dihitung langsung dari database. */
public record StatistikKlinik(int kunjunganBpjs, int kunjunganReguler, double pendapatanReguler) {}
