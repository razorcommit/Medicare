package com.medicare.model;

/** Kategori pengeluaran operasional klinik pada halaman Finance. */
public enum KategoriPengeluaran {
    PEMBELIAN_OBAT("Pembelian obat"),
    GAJI("Gaji tenaga medis"),
    OPERASIONAL("Operasional"),
    LAINNYA("Lainnya");

    private final String label;
    KategoriPengeluaran(String label) { this.label = label; }
    public String getLabel() { return label; }
    @Override public String toString() { return label; }
}
