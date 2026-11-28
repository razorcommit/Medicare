package com.medicare.model;

public class ItemResep implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final Obat obat;
    private final int jumlah;
    private final String aturanPakai;

    public ItemResep(Obat obat, int jumlah, String aturanPakai) {
        this.obat = obat;
        this.jumlah = jumlah;
        this.aturanPakai = aturanPakai;
    }

    public Obat getObat() { return obat; }
    public int getJumlah() { return jumlah; }
    public String getAturanPakai() { return aturanPakai; }
    public double getSubtotal() { return obat.getHarga() * jumlah; }
    public boolean tersedia() { return obat.cukup(jumlah); }
}
