package com.medicare.view;

import com.medicare.service.KlinikService;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Finance: laporan laba rugi dengan pemilih periode, kartu ringkasan, grafik arus kas, dan rincian. */
public class LaporanLabaRugiPanel extends JPanel implements Refreshable {
    private enum Periode { MINGGUAN, BULANAN, TAHUNAN }

    private static final Locale ID = new Locale("id", "ID");
    private static final DateTimeFormatter TANGGAL_PENDEK = DateTimeFormatter.ofPattern("d MMMM", ID);
    private static final DateTimeFormatter TANGGAL_PANJANG = DateTimeFormatter.ofPattern("d MMMM yyyy", ID);
    private static final DateTimeFormatter BULAN = DateTimeFormatter.ofPattern("MMM", ID);

    private final KlinikService service;
    private Periode periode = Periode.MINGGUAN;
    private LocalDate mulai;
    private LocalDate selesai;

    private final JLabel lbPeriode = UiUtil.redup("", 13f);
    private final JLabel lbPemasukan = new JLabel("Rp 0");
    private final JLabel lbPengeluaran = new JLabel("Rp 0");
    private final JLabel lbLaba = new JLabel("Rp 0");
    private final JLabel lbTransaksi = new JLabel("0");
    private final JLabel lbSubPemasukan = UiUtil.redup("", 11.5f);
    private final JLabel lbSubPengeluaran = UiUtil.redup("", 11.5f);
    private final JLabel lbSubLaba = UiUtil.redup("Pemasukan dikurangi pengeluaran", 11.5f);
    private final JLabel lbSubTransaksi = UiUtil.redup("Kunjungan berstatus Selesai", 11.5f);

    private final JLabel rJasaPoli = valueLabel();
    private final JLabel rPenjualanObat = valueLabel();
    private final JLabel rTotalPemasukan = valueLabel();
    private final JLabel rGaji = valueLabel();
    private final JLabel rPembelianObat = valueLabel();
    private final JLabel rOperasional = valueLabel();
    private final JLabel rLainnya = valueLabel();
    private final JLabel rTotalPengeluaran = valueLabel();
    private final JLabel rLabaBersih = new JLabel("Rp 0");

    private final GrafikArusKas grafik = new GrafikArusKas();
    private final SegmenPeriode segmen = new SegmenPeriode();

    public LaporanLabaRugiPanel(KlinikService service) {
        super(new BorderLayout());
        this.service = service;
        setOpaque(false);

        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);
        isi.add(buatKepala(), BorderLayout.NORTH);

        JPanel badan = new JPanel(new BorderLayout(0, 16));
        badan.setOpaque(false);
        badan.add(buatKpi(), BorderLayout.NORTH);
        badan.add(buatBadan(), BorderLayout.CENTER);
        isi.add(badan, BorderLayout.CENTER);
        add(isi, BorderLayout.CENTER);

        segmen.setPilihan(0);
        segmen.setOnPilih(i -> {
            periode = i == 0 ? Periode.MINGGUAN : i == 1 ? Periode.BULANAN : Periode.TAHUNAN;
            refresh();
        });
        refresh();
    }

    private JComponent buatKepala() {
        JPanel kepala = new JPanel(new BorderLayout(16, 6));
        kepala.setOpaque(false);

        JPanel kiri = new JPanel();
        kiri.setOpaque(false);
        kiri.setLayout(new BoxLayout(kiri, BoxLayout.Y_AXIS));
        JLabel judul = UiUtil.label("Laporan Laba Rugi", 23f, Font.BOLD, Tema.TEKS);
        judul.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbPeriode.setAlignmentX(Component.LEFT_ALIGNMENT);
        kiri.add(judul);
        kiri.add(Box.createVerticalStrut(4));
        kiri.add(lbPeriode);
        kepala.add(kiri, BorderLayout.WEST);

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        kanan.setOpaque(false);
        segmen.setPreferredSize(new Dimension(292, 44));
        JButton ekspor = Tema.sekunder(new JButton("Ekspor PDF"));
        ekspor.addActionListener(e -> ekspor());
        kanan.add(segmen);
        kanan.add(ekspor);
        kepala.add(kanan, BorderLayout.EAST);
        return kepala;
    }

    private JComponent buatKpi() {
        JPanel baris = new JPanel(new GridLayout(1, 4, 14, 0));
        baris.setOpaque(false);
        baris.add(kartuKpi("Total Pemasukan", lbPemasukan, lbSubPemasukan, false));
        baris.add(kartuKpi("Total Pengeluaran", lbPengeluaran, lbSubPengeluaran, false));
        baris.add(kartuKpi("Laba Bersih", lbLaba, lbSubLaba, true));
        baris.add(kartuKpi("Transaksi Selesai", lbTransaksi, lbSubTransaksi, false));
        baris.setPreferredSize(new Dimension(100, 112));
        return baris;
    }

    private JComponent kartuKpi(String judul, JLabel nilai, JLabel sub, boolean biru) {
        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 3));
        if (biru) kartu.solid(Tema.UTAMA);
        kartu.setBorder(BorderFactory.createEmptyBorder(14, 20, 12, 20));

        JLabel label = UiUtil.label(judul, 12.5f, Font.PLAIN, biru ? new Color(0xCFE0FF) : Tema.REDUP);
        nilai.setFont(Tema.font(Font.BOLD, 26f));
        nilai.setForeground(biru ? Color.WHITE : Tema.TEKS);
        if (biru) sub.setForeground(new Color(0xD7E5FF));
        sub.setFont(Tema.font(Font.PLAIN, 11.5f));

        JPanel tengah = new JPanel(new BorderLayout(0, 2));
        tengah.setOpaque(false);
        tengah.add(nilai, BorderLayout.NORTH);
        tengah.add(sub, BorderLayout.CENTER);

        kartu.add(label, BorderLayout.NORTH);
        kartu.add(tengah, BorderLayout.CENTER);
        return kartu;
    }

    private JComponent buatBadan() {
        JPanel badan = new JPanel(new GridBagLayout());
        badan.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.gridx = 0;
        g.weightx = 1.75;
        g.insets = new Insets(0, 0, 0, 16);
        badan.add(buatKartuGrafik(), g);
        g.gridx = 1;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        badan.add(buatKartuRingkasan(), g);
        return badan;
    }

    private JComponent buatKartuGrafik() {
        JPanel isi = new JPanel(new BorderLayout(0, 8));
        isi.setOpaque(false);

        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        JPanel kiri = new JPanel();
        kiri.setOpaque(false);
        kiri.setLayout(new BoxLayout(kiri, BoxLayout.Y_AXIS));
        JLabel judul = UiUtil.label("Arus Kas Harian", 16f, Font.BOLD, Tema.TEKS);
        JLabel sub = UiUtil.redup("Dalam rupiah", 11.5f);
        judul.setAlignmentX(Component.LEFT_ALIGNMENT);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        kiri.add(judul);
        kiri.add(Box.createVerticalStrut(2));
        kiri.add(sub);
        kepala.add(kiri, BorderLayout.WEST);
        kepala.add(legenda(), BorderLayout.EAST);
        isi.add(kepala, BorderLayout.NORTH);

        grafik.setPreferredSize(new Dimension(400, 340));
        isi.add(grafik, BorderLayout.CENTER);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
        kartu.add(isi);
        return kartu;
    }

    private JComponent legenda() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        p.setOpaque(false);
        p.add(itemLegenda(Tema.UTAMA, "Pemasukan"));
        p.add(itemLegenda(new Color(0x8FB6F0), "Pengeluaran"));
        return p;
    }

    private JComponent itemLegenda(Color warna, String teks) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        p.setOpaque(false);
        JComponent kotak = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(warna);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.dispose();
            }
        };
        kotak.setPreferredSize(new Dimension(10, 10));
        p.add(kotak);
        p.add(UiUtil.label(teks, 12f, Font.PLAIN, Tema.REDUP));
        return p;
    }

    private JComponent buatKartuRingkasan() {
        JPanel isi = new JPanel();
        isi.setOpaque(false);
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));

        JLabel judul = UiUtil.label("Ringkasan Laba Rugi", 16f, Font.BOLD, Tema.TEKS);
        judul.setAlignmentX(Component.LEFT_ALIGNMENT);
        isi.add(judul);
        isi.add(Box.createVerticalStrut(12));

        isi.add(baris("Jasa poli", rJasaPoli, false, false));
        isi.add(baris("Penjualan obat", rPenjualanObat, false, false));
        isi.add(baris("Total pemasukan", rTotalPemasukan, true, true));
        isi.add(baris("Gaji tenaga medis", rGaji, false, false));
        isi.add(baris("Pembelian obat", rPembelianObat, false, false));
        isi.add(baris("Operasional", rOperasional, false, false));
        isi.add(baris("Lainnya", rLainnya, false, false));
        isi.add(baris("Total pengeluaran", rTotalPengeluaran, true, true));
        isi.add(Box.createVerticalStrut(12));
        isi.add(Box.createVerticalGlue());

        PanelKaca laba = new PanelKaca(new BorderLayout());
        laba.solid(Tema.UTAMA);
        laba.setBorder(BorderFactory.createEmptyBorder(13, 16, 13, 16));
        laba.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        laba.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel teks = UiUtil.label("Laba bersih", 14f, Font.BOLD, Color.WHITE);
        rLabaBersih.setFont(Tema.font(Font.BOLD, 20f));
        rLabaBersih.setForeground(Color.WHITE);
        laba.add(teks, BorderLayout.WEST);
        laba.add(rLabaBersih, BorderLayout.EAST);
        isi.add(laba);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        kartu.add(isi);
        return kartu;
    }

    private JComponent baris(String teks, JLabel nilai, boolean tebal, boolean garisAtas) {
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, tebal ? 42 : 34));
        p.setBorder(BorderFactory.createCompoundBorder(
                garisAtas ? BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0xD7E3F7))
                        : BorderFactory.createEmptyBorder(),
                BorderFactory.createEmptyBorder(tebal ? 8 : 4, 0, tebal ? 6 : 3, 0)));
        JLabel label = UiUtil.label(teks, tebal ? 13.5f : 13f, tebal ? Font.BOLD : Font.PLAIN,
                tebal ? Tema.TEKS : Tema.REDUP);
        nilai.setFont(Tema.font(tebal ? Font.BOLD : Font.PLAIN, 13f));
        nilai.setForeground(Tema.TEKS);
        p.add(label, BorderLayout.WEST);
        p.add(nilai, BorderLayout.EAST);
        return p;
    }

    private static JLabel valueLabel() {
        JLabel l = new JLabel("Rp 0");
        l.setFont(Tema.font(Font.PLAIN, 13f));
        l.setForeground(Tema.TEKS);
        return l;
    }

    private static String ringkas(double v) { return UiUtil.rupiahRingkas(v); }

    @Override public void refresh() {
        hitungPeriode();
        lbPeriode.setText(teksPeriode());

        double pemasukan = service.getTotalPemasukan(mulai, selesai);
        double pengeluaran = service.getTotalPengeluaran(mulai, selesai);
        double laba = pemasukan - pengeluaran;
        int transaksi = service.getJumlahTransaksi(mulai, selesai);

        lbPemasukan.setText(ringkas(pemasukan));
        lbPengeluaran.setText(ringkas(pengeluaran));
        lbLaba.setText(ringkas(laba));
        lbTransaksi.setText(String.valueOf(transaksi));

        long panjang = ChronoUnit.DAYS.between(mulai, selesai) + 1;
        LocalDate akhirLalu = mulai.minusDays(1);
        LocalDate mulaiLalu = akhirLalu.minusDays(panjang - 1);
        double pemasukanLalu = service.getTotalPemasukan(mulaiLalu, akhirLalu);
        double pengeluaranLalu = service.getTotalPengeluaran(mulaiLalu, akhirLalu);
        lbSubPemasukan.setText(teksPerbandingan(pemasukan, pemasukanLalu, "pemasukan"));
        lbSubPengeluaran.setText(teksPerbandingan(pengeluaran, pengeluaranLalu, "pengeluaran"));

        rJasaPoli.setText(ringkas(service.getPendapatanLayanan(mulai, selesai)));
        rPenjualanObat.setText(ringkas(service.getPendapatanObat(mulai, selesai)));
        rTotalPemasukan.setText(ringkas(pemasukan));
        Map<com.medicare.model.KategoriPengeluaran, Double> perKategori =
                service.getPengeluaranPerKategori(mulai, selesai);
        rGaji.setText(ringkas(perKategori.getOrDefault(
                com.medicare.model.KategoriPengeluaran.GAJI, 0.0)));
        rPembelianObat.setText(ringkas(perKategori.getOrDefault(
                com.medicare.model.KategoriPengeluaran.PEMBELIAN_OBAT, 0.0)));
        rOperasional.setText(ringkas(perKategori.getOrDefault(
                com.medicare.model.KategoriPengeluaran.OPERASIONAL, 0.0)));
        rLainnya.setText(ringkas(perKategori.getOrDefault(
                com.medicare.model.KategoriPengeluaran.LAINNYA, 0.0)));
        rTotalPengeluaran.setText(ringkas(pengeluaran));
        rLabaBersih.setText(ringkas(laba));

        perbaruiGrafik();
    }

    private void hitungPeriode() {
        LocalDate hariIni = LocalDate.now();
        switch (periode) {
            case MINGGUAN -> {
                mulai = hariIni.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                selesai = mulai.plusDays(6);
            }
            case BULANAN -> {
                mulai = hariIni.withDayOfMonth(1);
                selesai = hariIni.with(TemporalAdjusters.lastDayOfMonth());
            }
            case TAHUNAN -> {
                mulai = hariIni.withDayOfYear(1);
                selesai = hariIni.with(TemporalAdjusters.lastDayOfYear());
            }
        }
    }

    private String teksPeriode() {
        if (mulai.getYear() == selesai.getYear())
            return mulai.format(TANGGAL_PENDEK) + " sampai " + selesai.format(TANGGAL_PANJANG);
        return mulai.format(TANGGAL_PANJANG) + " sampai " + selesai.format(TANGGAL_PANJANG);
    }

    private String teksPerbandingan(double sekarang, double lalu, String jenis) {
        String satuan = periode == Periode.MINGGUAN ? "minggu" : periode == Periode.BULANAN ? "bulan" : "tahun";
        if (lalu <= 0 && sekarang <= 0) return "Belum ada data pembanding";
        if (lalu <= 0) return "Baru tercatat periode ini";
        double persen = (sekarang - lalu) / lalu * 100;
        String angka = String.format(ID, "%.0f", Math.abs(persen));
        String panah = persen >= 0 ? "▲" : "▼";
        return panah + " " + angka + "% dibanding " + satuan + " lalu";
    }

    private void perbaruiGrafik() {
        Map<LocalDate, Double> masuk = service.getPemasukanHarian(mulai, selesai);
        Map<LocalDate, Double> keluar = service.getPengeluaranHarian(mulai, selesai);
        List<String> label = new ArrayList<>();
        List<Double> nilaiMasuk = new ArrayList<>();
        List<Double> nilaiKeluar = new ArrayList<>();

        if (periode == Periode.MINGGUAN) {
            String[] hari = {"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"};
            for (int i = 0; i < 7; i++) {
                LocalDate d = mulai.plusDays(i);
                label.add(hari[i]);
                nilaiMasuk.add(masuk.getOrDefault(d, 0.0));
                nilaiKeluar.add(keluar.getOrDefault(d, 0.0));
            }
        } else if (periode == Periode.BULANAN) {
            int jumlahHari = (int) (ChronoUnit.DAYS.between(mulai, selesai) + 1);
            for (int i = 0; i < jumlahHari; i++) {
                LocalDate d = mulai.plusDays(i);
                label.add(String.valueOf(d.getDayOfMonth()));
                nilaiMasuk.add(masuk.getOrDefault(d, 0.0));
                nilaiKeluar.add(keluar.getOrDefault(d, 0.0));
            }
        } else {
            for (int bulan = 1; bulan <= 12; bulan++) {
                LocalDate awal = LocalDate.of(mulai.getYear(), bulan, 1);
                LocalDate akhir = awal.with(TemporalAdjusters.lastDayOfMonth());
                double m = 0, k = 0;
                for (LocalDate d = awal; !d.isAfter(akhir); d = d.plusDays(1)) {
                    m += masuk.getOrDefault(d, 0.0);
                    k += keluar.getOrDefault(d, 0.0);
                }
                label.add(awal.format(BULAN));
                nilaiMasuk.add(m);
                nilaiKeluar.add(k);
            }
        }
        grafik.setData(label.toArray(new String[0]),
                nilaiMasuk.stream().mapToDouble(Double::doubleValue).toArray(),
                nilaiKeluar.stream().mapToDouble(Double::doubleValue).toArray());
    }

    private void ekspor() {
        List<String> baris = new ArrayList<>();
        baris.add("Periode: " + teksPeriode());
        baris.add("");
        baris.add("Total Pemasukan    : " + KlinikService.rupiah(service.getTotalPemasukan(mulai, selesai)));
        baris.add("Total Pengeluaran  : " + KlinikService.rupiah(service.getTotalPengeluaran(mulai, selesai)));
        baris.add("Laba Bersih        : " + KlinikService.rupiah(
                service.getTotalPemasukan(mulai, selesai) - service.getTotalPengeluaran(mulai, selesai)));
        baris.add("Transaksi Selesai  : " + service.getJumlahTransaksi(mulai, selesai));
        baris.add("");
        baris.add("RINGKASAN LABA RUGI");
        baris.add("Jasa poli            : " + KlinikService.rupiah(service.getPendapatanLayanan(mulai, selesai)));
        baris.add("Penjualan obat       : " + KlinikService.rupiah(service.getPendapatanObat(mulai, selesai)));
        baris.add("Total pemasukan      : " + KlinikService.rupiah(service.getTotalPemasukan(mulai, selesai)));
        Map<com.medicare.model.KategoriPengeluaran, Double> perKategori =
                service.getPengeluaranPerKategori(mulai, selesai);
        for (com.medicare.model.KategoriPengeluaran k : com.medicare.model.KategoriPengeluaran.values())
            baris.add(String.format("%-20s : %s", k.getLabel(), KlinikService.rupiah(perKategori.getOrDefault(k, 0.0))));
        baris.add("Total pengeluaran    : " + KlinikService.rupiah(service.getTotalPengeluaran(mulai, selesai)));
        baris.add("Laba bersih          : " + KlinikService.rupiah(
                service.getTotalPemasukan(mulai, selesai) - service.getTotalPengeluaran(mulai, selesai)));
        EksporPdf.simpan(this, "laporan-laba-rugi.pdf", "Laporan Laba Rugi Medicare", baris);
    }

    /** Grafik batang berpasangan: pemasukan (biru tua) dan pengeluaran (biru muda) per hari/bulan. */
    private static final class GrafikArusKas extends JComponent {
        private String[] label = new String[0];
        private double[] masuk = new double[0];
        private double[] keluar = new double[0];

        void setData(String[] label, double[] masuk, double[] keluar) {
            this.label = label;
            this.masuk = masuk;
            this.keluar = keluar;
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int kiri = 8, kanan = 8, atas = 16, bawah = 32;
            int lebarPlot = w - kiri - kanan;
            int tinggiPlot = h - atas - bawah;
            if (lebarPlot <= 0 || tinggiPlot <= 0 || label.length == 0) {
                g2.dispose();
                return;
            }
            double maks = 1;
            for (double v : masuk) maks = Math.max(maks, v);
            for (double v : keluar) maks = Math.max(maks, v);

            g2.setColor(new Color(0xE2EAF8));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(kiri, atas + tinggiPlot, w - kanan, atas + tinggiPlot);

            double lebarGrup = lebarPlot / (double) label.length;
            double lebarBar = Math.max(4, Math.min(18, lebarGrup * 0.24));
            double jarak = Math.max(2, Math.min(8, lebarGrup * 0.10));
            for (int i = 0; i < label.length; i++) {
                double tengah = kiri + lebarGrup * (i + 0.5);
                double x1 = tengah - lebarBar - jarak / 2;
                double x2 = tengah + jarak / 2;
                double h1 = tinggiPlot * masuk[i] / maks;
                double h2 = tinggiPlot * keluar[i] / maks;
                g2.setColor(Tema.UTAMA);
                g2.fill(new RoundRectangle2D.Double(x1, atas + tinggiPlot - h1, lebarBar, h1, 6, 6));
                g2.setColor(new Color(0x8FB6F0));
                g2.fill(new RoundRectangle2D.Double(x2, atas + tinggiPlot - h2, lebarBar, h2, 6, 6));

                g2.setColor(Tema.REDUP);
                g2.setFont(Tema.font(Font.PLAIN, 10.5f));
                FontMetrics fm = g2.getFontMetrics();
                String t = label[i];
                int tx = (int) Math.round(tengah - fm.stringWidth(t) / 2.0);
                g2.drawString(t, tx, h - 10);
            }
            g2.dispose();
        }
    }

    /** Kontrol segmen Mingguan / Bulanan / Tahunan yang meniru pil pada rancangan. */
    private static final class SegmenPeriode extends JComponent {
        private final String[] label = {"Mingguan", "Bulanan", "Tahunan"};
        private int pilihan;
        private java.util.function.IntConsumer onPilih;

        SegmenPeriode() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setOpaque(false);
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    int lebar = getWidth() - 8;
                    int idx = Math.max(0, Math.min(label.length - 1, (e.getX() - 4) * label.length / Math.max(1, lebar)));
                    if (idx != pilihan) {
                        pilihan = idx;
                        repaint();
                        if (onPilih != null) onPilih.accept(idx);
                    }
                }
            });
        }

        void setPilihan(int pilihan) { this.pilihan = pilihan; repaint(); }
        void setOnPilih(java.util.function.IntConsumer onPilih) { this.onPilih = onPilih; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            RoundRectangle2D.Float wadah = new RoundRectangle2D.Float(.5f, .5f, w - 1, h - 1, h, h);
            g2.setColor(new Color(255, 255, 255, 150));
            g2.fill(wadah);
            g2.setColor(Tema.GLASS_TEPI);
            g2.draw(wadah);

            int lebar = (w - 8) / label.length;
            for (int i = 0; i < label.length; i++) {
                int x = 4 + i * lebar;
                if (i == pilihan) {
                    RoundRectangle2D.Float aktif = new RoundRectangle2D.Float(x + .5f, 3.5f, lebar - 1, h - 7, h - 7, h - 7);
                    g2.setColor(Color.WHITE);
                    g2.fill(aktif);
                    g2.setColor(Tema.BORDER);
                    g2.draw(aktif);
                }
                g2.setFont(Tema.font(i == pilihan ? Font.BOLD : Font.PLAIN, 12.5f));
                g2.setColor(i == pilihan ? Tema.TEKS : Tema.REDUP);
                FontMetrics fm = g2.getFontMetrics();
                int tx = x + (lebar - fm.stringWidth(label[i])) / 2;
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(label[i], tx, ty);
            }
            g2.dispose();
        }
    }
}
