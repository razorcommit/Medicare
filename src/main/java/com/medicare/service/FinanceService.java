package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.PengeluaranDAO;
import com.medicare.model.KategoriPengeluaran;
import com.medicare.model.Kunjungan;
import com.medicare.model.Pembayaran;
import com.medicare.model.Pengeluaran;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Logika laporan keuangan: pemasukan transaksi dan pencatatan pengeluaran operasional. */
public class FinanceService {
    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final PengeluaranDAO pengeluaranDAO = new PengeluaranDAO();

    FinanceService(KonteksKlinik konteks) {
        this.konteks = konteks;
        this.data = konteks.data;
    }

    /** Laba bersih hanya berlaku untuk periode non-mingguan dan bila pengeluaran sudah tercatat. */
    public static boolean labaTersedia(boolean periodeMingguan, double pengeluaran) {
        return !periodeMingguan && pengeluaran > 0;
    }

    /** Laba bersih = pemasukan - pengeluaran; Rp 0 bila aturan di atas tidak terpenuhi. */
    public static double labaBersih(double pemasukan, double pengeluaran, boolean periodeMingguan) {
        return labaTersedia(periodeMingguan, pengeluaran) ? pemasukan - pengeluaran : 0;
    }

    /** Persentase perubahan terhadap nilai pembanding; 0 bila pembanding 0. */
    public static double persenPerubahan(double sekarang, double lalu) {
        return lalu == 0 ? 0 : (sekarang - lalu) / Math.abs(lalu) * 100;
    }

    /** Semua pengeluaran, terbaru lebih dulu. */
    public List<Pengeluaran> getDaftarPengeluaran() {
        List<Pengeluaran> r = new ArrayList<>(data.daftarPengeluaran);
        r.sort(Comparator.comparing(Pengeluaran::getTanggal).reversed()
                .thenComparing(Comparator.comparing(Pengeluaran::getId).reversed()));
        return Collections.unmodifiableList(r);
    }

    public List<Pengeluaran> getPengeluaranAntara(LocalDate dari, LocalDate sampai) {
        List<Pengeluaran> r = new ArrayList<>();
        for (Pengeluaran p : getDaftarPengeluaran()) {
            if (!p.getTanggal().isBefore(dari) && !p.getTanggal().isAfter(sampai)) r.add(p);
        }
        return r;
    }

    public Pengeluaran tambahPengeluaran(LocalDate tanggal, KategoriPengeluaran kategori,
                                         String keterangan, double jumlah) {
        if (tanggal == null) throw new IllegalArgumentException("Tanggal pengeluaran wajib diisi.");
        if (kategori == null) throw new IllegalArgumentException("Kategori pengeluaran wajib dipilih.");
        if (Double.isNaN(jumlah) || Double.isInfinite(jumlah) || jumlah <= 0)
            throw new IllegalArgumentException("Jumlah pengeluaran harus lebih dari 0.");
        Pengeluaran p = new Pengeluaran(tanggal, kategori, keterangan == null ? "" : keterangan.trim(), jumlah);
        if (konteks.menggunakanDatabase()) {
            try {
                pengeluaranDAO.tambah(p);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Pengeluaran gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        data.daftarPengeluaran.add(p);
        konteks.simpanBerkas();
        return p;
    }

    /** Menambah pengeluaran dari isian teks form; pembacaan nominal dan validasi dilakukan di sini. */
    public Pengeluaran tambahPengeluaran(LocalDate tanggal, KategoriPengeluaran kategori,
                                         String keterangan, String jumlahTeks) {
        return tambahPengeluaran(tanggal, kategori, keterangan, Uang.baca(jumlahTeks));
    }

    public double getTotalPengeluaran(LocalDate dari, LocalDate sampai) {
        double total = 0;
        for (Pengeluaran p : getPengeluaranAntara(dari, sampai)) total += p.getJumlah();
        return total;
    }

    /** Total uang yang benar-benar masuk dari transaksi sukses pada periode tertentu (sebelum potongan BPJS). */
    public double getTotalPemasukan(LocalDate dari, LocalDate sampai) {
        double total = 0;
        for (Kunjungan k : kunjunganSukses(dari, sampai)) total += k.getPembayaran().getTagihan();
        return total;
    }

    /** Jumlah kunjungan yang sudah selesai dibayar pada periode tertentu. */
    public int getJumlahTransaksi(LocalDate dari, LocalDate sampai) {
        return kunjunganSukses(dari, sampai).size();
    }

    /** Porsi pendapatan layanan (jasa poli) pada periode tertentu. */
    public double getPendapatanLayanan(LocalDate dari, LocalDate sampai) {
        double total = 0;
        for (Kunjungan k : kunjunganSukses(dari, sampai))
            total += Math.min(k.getPembayaran().getTagihan(), k.getPoli().getTarif());
        return total;
    }

    /** Porsi pendapatan obat pada periode tertentu. */
    public double getPendapatanObat(LocalDate dari, LocalDate sampai) {
        double total = 0;
        for (Kunjungan k : kunjunganSukses(dari, sampai))
            total += Math.max(0, k.getPembayaran().getTagihan() - k.getPoli().getTarif());
        return total;
    }

    private List<Kunjungan> kunjunganSukses(LocalDate dari, LocalDate sampai) {
        List<Kunjungan> hasil = new ArrayList<>();
        for (Kunjungan k : data.daftarKunjungan) {
            Pembayaran p = k.getPembayaran();
            if (p == null || p.isBatal()) continue;
            LocalDate tgl = p.getWaktu().toLocalDate();
            if (tgl.isBefore(dari) || tgl.isAfter(sampai)) continue;
            hasil.add(k);
        }
        return hasil;
    }

    public Map<LocalDate, Double> pemasukanHarian(LocalDate dari, LocalDate sampai) {
        Map<LocalDate, Double> hasil = new LinkedHashMap<>();
        for (LocalDate d = dari; !d.isAfter(sampai); d = d.plusDays(1)) hasil.put(d, 0.0);
        for (Kunjungan k : data.daftarKunjungan) {
            Pembayaran p = k.getPembayaran();
            if (p == null || p.isBatal()) continue;
            LocalDate tgl = p.getWaktu().toLocalDate();
            if (tgl.isBefore(dari) || tgl.isAfter(sampai)) continue;
            hasil.merge(tgl, p.getTagihan(), Double::sum);
        }
        return hasil;
    }

    public Map<LocalDate, Double> pengeluaranHarian(LocalDate dari, LocalDate sampai) {
        Map<LocalDate, Double> hasil = new LinkedHashMap<>();
        for (LocalDate d = dari; !d.isAfter(sampai); d = d.plusDays(1)) hasil.put(d, 0.0);
        for (Pengeluaran p : getPengeluaranAntara(dari, sampai)) hasil.merge(p.getTanggal(), p.getJumlah(), Double::sum);
        return hasil;
    }

    /** Total pemasukan per kategori untuk ringkasan laba rugi. */
    public Map<KategoriPengeluaran, Double> pengeluaranPerKategori(LocalDate dari, LocalDate sampai) {
        Map<KategoriPengeluaran, Double> hasil = new EnumMap<>(KategoriPengeluaran.class);
        for (KategoriPengeluaran k : KategoriPengeluaran.values()) hasil.put(k, 0.0);
        for (Pengeluaran p : getPengeluaranAntara(dari, sampai))
            hasil.merge(p.getKategori(), p.getJumlah(), Double::sum);
        return hasil;
    }
}
