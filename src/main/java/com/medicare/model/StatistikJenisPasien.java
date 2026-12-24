package com.medicare.model;

/**
 * Hasil agregasi SQL (COUNT &amp; SUM) kunjungan BPJS vs Reguler,
 * untuk kartu statistik di AdminPanel (Langkah 3 peta jalan dosen).
 * Dihitung dari pembayaran yang tidak dibatalkan (status != 'BATAL'),
 * digabung ke kunjungan lalu ke pasien lewat jenis_pasien.
 */
public class StatistikJenisPasien {
    private final int jumlahBpjs;
    private final int jumlahReguler;
    private final double totalPendapatanReguler;

    public StatistikJenisPasien(int jumlahBpjs, int jumlahReguler, double totalPendapatanReguler) {
        this.jumlahBpjs = jumlahBpjs;
        this.jumlahReguler = jumlahReguler;
        this.totalPendapatanReguler = totalPendapatanReguler;
    }

    /** Jumlah kunjungan pasien BPJS yang sudah dibayar (tidak dibatalkan). */
    public int getJumlahBpjs() { return jumlahBpjs; }

    /** Jumlah kunjungan pasien Reguler yang sudah dibayar (tidak dibatalkan). */
    public int getJumlahReguler() { return jumlahReguler; }

    /** Total pendapatan dari pasien Reguler (SUM tagihan, BPJS ditanggung 100% jadi Rp 0). */
    public double getTotalPendapatanReguler() { return totalPendapatanReguler; }
}
