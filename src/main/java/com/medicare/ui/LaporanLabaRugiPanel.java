package com.medicare.ui;

import com.medicare.model.KategoriPengeluaran;
import com.medicare.service.FinanceService;
import com.medicare.service.KlinikService;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Finance: laporan laba rugi dengan pemilih periode, kartu ringkasan, grafik arus kas, dan rincian.
 *
 * Aturan laba:
 * - Laba bersih hanya dihitung pada laporan Bulanan/Tahunan DAN bila sudah ada pengeluaran tercatat.
 * - Mingguan: laba bersih disembunyikan sepenuhnya (kartu KPI dan banner ringkasan).
 * - Bulanan/Tahunan tanpa pengeluaran: laba bersih ditampilkan Rp 0.
 * - Mode "Bandingkan" membandingkan dua bulan (Pemasukan / Pengeluaran / Laba Bersih) dengan diagram batang berpasangan.
 */
public class LaporanLabaRugiPanel extends JPanel implements Refreshable {
    private enum Periode { MINGGUAN, BULANAN, TAHUNAN, BANDING }

    private enum Metrik {
        PEMASUKAN("Pemasukan"), PENGELUARAN("Pengeluaran"), LABA_BERSIH("Laba Bersih");
        private final String label;
        Metrik(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Hasil hitung satu bulan untuk mode Bandingkan. */
    private static final class HasilBulan {
        YearMonth bulan;
        double[] harian;
        double total;
        boolean tersedia = true;
        int transaksi;
    }

    private static final Locale ID = new Locale("id", "ID");
    private static final DateTimeFormatter TANGGAL_PENDEK = DateTimeFormatter.ofPattern("d MMMM", ID);
    private static final DateTimeFormatter TANGGAL_PANJANG = DateTimeFormatter.ofPattern("d MMMM yyyy", ID);
    private static final DateTimeFormatter BULAN = DateTimeFormatter.ofPattern("MMM", ID);
    private static final DateTimeFormatter BULAN_TAHUN = DateTimeFormatter.ofPattern("MMMM yyyy", ID);
    private static final Color BIRU_MUDA = new Color(0x8FB6F0);

    private final KlinikService service;
    private Periode periode = Periode.MINGGUAN;
    private LocalDate mulai;
    private LocalDate selesai;

    // ---- mode normal (Mingguan / Bulanan / Tahunan) ----
    private final JLabel lbPeriode = UiUtil.redup("", 13f);
    private final JLabel lbPemasukan = new JLabel("Rp 0");
    private final JLabel lbPengeluaran = new JLabel("Rp 0");
    private final JLabel lbLaba = new JLabel("Rp 0");
    private final JLabel lbJudulLaba = new JLabel("Laba Bersih");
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
    private final JLabel rJudulLaba = UiUtil.label("Laba bersih", 14f, Font.BOLD, Color.WHITE);

    private final GrafikBatang grafik = new GrafikBatang();
    private final JPanel barisKpi = new JPanel();
    private JComponent kartuKpiLaba;
    private JComponent bannerLaba;
    private Boolean labaTerlihat;   // null = belum diatur
    private boolean tampilPemasukan = true;
    private boolean tampilPengeluaran = true;

    // ---- mode Bandingkan ----
    private final JComboBox<Metrik> cbMetrik = new JComboBox<>(Metrik.values());
    private final JComboBox<String> cbBulan1 = new JComboBox<>(namaBulan());
    private final JComboBox<String> cbBulan2 = new JComboBox<>(namaBulan());
    private final JComboBox<Integer> cbTahun1 = new JComboBox<>(daftarTahun());
    private final JComboBox<Integer> cbTahun2 = new JComboBox<>(daftarTahun());
    private final JLabel lbBJudul1 = new JLabel("Bulan 1");
    private final JLabel lbBNilai1 = new JLabel("Rp 0");
    private final JLabel lbBSub1 = UiUtil.redup("", 11.5f);
    private final JLabel lbBJudul2 = new JLabel("Bulan 2");
    private final JLabel lbBNilai2 = new JLabel("Rp 0");
    private final JLabel lbBSub2 = UiUtil.redup("", 11.5f);
    private final JLabel lbBJudulSelisih = new JLabel("Selisih");
    private final JLabel lbBNilaiSelisih = new JLabel("Rp 0");
    private final JLabel lbBSubSelisih = UiUtil.redup("", 11.5f);
    private final JLabel lbBJudulGrafik = UiUtil.label("Perbandingan Pemasukan Harian", 16f, Font.BOLD, Tema.TEKS);
    private final JLabel lbBCatatan = UiUtil.redup("Dalam rupiah", 11.5f);
    private final JLabel lbLegB1 = UiUtil.label("Bulan 1", 12f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbLegB2 = UiUtil.label("Bulan 2", 12f, Font.PLAIN, Tema.REDUP);
    private final GrafikBatang grafikBanding = new GrafikBatang();
    private boolean sedangMengisi;
    private Metrik metrikBanding = Metrik.PEMASUKAN;
    private HasilBulan hasil1;
    private HasilBulan hasil2;

    private final CardLayout kartuLayout = new CardLayout();
    private final JPanel wadahIsi = new JPanel(kartuLayout);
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

        wadahIsi.setOpaque(false);
        wadahIsi.add(badan, "normal");
        wadahIsi.add(buatPanelBanding(), "banding");
        isi.add(wadahIsi, BorderLayout.CENTER);
        add(isi, BorderLayout.CENTER);

        segmen.setPilihan(0);
        segmen.setOnPilih(i -> {
            periode = switch (i) {
                case 0 -> Periode.MINGGUAN;
                case 1 -> Periode.BULANAN;
                case 2 -> Periode.TAHUNAN;
                default -> Periode.BANDING;
            };
            refresh();
        });
        refresh();
    }

    // =====================================================================
    //  Susunan tampilan
    // =====================================================================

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
        segmen.setPreferredSize(new Dimension(400, 44));
        JButton ekspor = Tema.sekunder(new JButton("Ekspor PDF"));
        ekspor.addActionListener(e -> ekspor());
        kanan.add(segmen);
        kanan.add(ekspor);
        kepala.add(kanan, BorderLayout.EAST);
        return kepala;
    }

    private JComponent buatKpi() {
        barisKpi.setOpaque(false);
        kartuKpiPemasukan = kartuKpi("Total Pemasukan", lbPemasukan, lbSubPemasukan, false);
        kartuKpiPengeluaran = kartuKpi("Total Pengeluaran", lbPengeluaran, lbSubPengeluaran, false);
        kartuKpiLaba = kartuKpi(lbJudulLaba, lbLaba, lbSubLaba, true);
        kartuKpiTransaksi = kartuKpi("Transaksi Selesai", lbTransaksi, lbSubTransaksi, false);
        aturKpi(true);
        barisKpi.setPreferredSize(new Dimension(100, 112));
        return barisKpi;
    }

    private JComponent kartuKpiPemasukan, kartuKpiPengeluaran, kartuKpiTransaksi;

    /** Laba bersih tidak ditampilkan di laporan Mingguan: kartunya dan banner di ringkasan disembunyikan. */
    private void aturKpi(boolean labaTampil) {
        if (labaTerlihat != null && labaTerlihat == labaTampil) return;
        labaTerlihat = labaTampil;
        barisKpi.removeAll();
        barisKpi.setLayout(new GridLayout(1, labaTampil ? 4 : 3, 14, 0));
        barisKpi.add(kartuKpiPemasukan);
        barisKpi.add(kartuKpiPengeluaran);
        if (labaTampil) barisKpi.add(kartuKpiLaba);
        barisKpi.add(kartuKpiTransaksi);
        if (bannerLaba != null) bannerLaba.setVisible(labaTampil);
        barisKpi.revalidate();
        barisKpi.repaint();
    }

    private JComponent kartuKpi(String judul, JLabel nilai, JLabel sub, boolean biru) {
        return kartuKpi(new JLabel(judul), nilai, sub, biru);
    }

    private JComponent kartuKpi(JLabel label, JLabel nilai, JLabel sub, boolean biru) {
        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 3));
        if (biru) kartu.solid(Tema.UTAMA);
        kartu.setBorder(BorderFactory.createEmptyBorder(14, 20, 12, 20));

        label.setFont(Tema.font(Font.PLAIN, 12.5f));
        label.setForeground(biru ? new Color(0xCFE0FF) : Tema.REDUP);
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
        JLabel sub = UiUtil.redup("Dalam rupiah. Klik legenda untuk menampilkan/menyembunyikan.", 11.5f);
        judul.setAlignmentX(Component.LEFT_ALIGNMENT);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        kiri.add(judul);
        kiri.add(Box.createVerticalStrut(2));
        kiri.add(sub);
        kepala.add(kiri, BorderLayout.WEST);
        kepala.add(legendaFilter(), BorderLayout.EAST);
        isi.add(kepala, BorderLayout.NORTH);

        grafik.setNama("Pemasukan", "Pengeluaran");
        grafik.setPreferredSize(new Dimension(400, 340));
        isi.add(grafik, BorderLayout.CENTER);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
        kartu.add(isi);
        return kartu;
    }

    /** Legenda yang bisa diklik sebagai filter pemasukan / pengeluaran. */
    private JComponent legendaFilter() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        p.setOpaque(false);
        p.add(itemFilter(Tema.UTAMA, "Pemasukan", () -> tampilPemasukan, aktif -> {
            if (!aktif && !tampilPengeluaran) return;       // minimal satu seri tetap tampil
            tampilPemasukan = aktif;
            perbaruiGrafik();
        }));
        p.add(itemFilter(BIRU_MUDA, "Pengeluaran", () -> tampilPengeluaran, aktif -> {
            if (!aktif && !tampilPemasukan) return;
            tampilPengeluaran = aktif;
            perbaruiGrafik();
        }));
        return p;
    }

    private JComponent itemFilter(Color warna, String teks,
                                  java.util.function.BooleanSupplier aktif, Consumer<Boolean> saatKlik) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        p.setOpaque(false);
        p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JLabel label = UiUtil.label(teks, 12f, Font.PLAIN, Tema.REDUP);
        JComponent kotak = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(warna);
                if (aktif.getAsBoolean()) {
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                } else {
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 6, 6);
                }
                g2.dispose();
            }
        };
        kotak.setPreferredSize(new Dimension(12, 12));
        p.add(kotak);
        p.add(label);
        MouseAdapter klik = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                saatKlik.accept(!aktif.getAsBoolean());
                label.setForeground(aktif.getAsBoolean() ? Tema.REDUP : new Color(0x9AAAC7));
                p.repaint();
            }
        };
        p.addMouseListener(klik);
        kotak.addMouseListener(klik);
        label.addMouseListener(klik);
        return p;
    }

    private JComponent itemLegenda(Color warna, JLabel label) {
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
        kotak.setPreferredSize(new Dimension(12, 12));
        p.add(kotak);
        p.add(label);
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
        bannerLaba = laba;
        laba.solid(Tema.UTAMA);
        laba.setBorder(BorderFactory.createEmptyBorder(13, 16, 13, 16));
        laba.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        laba.setAlignmentX(Component.LEFT_ALIGNMENT);
        rLabaBersih.setFont(Tema.font(Font.BOLD, 20f));
        rLabaBersih.setForeground(Color.WHITE);
        laba.add(rJudulLaba, BorderLayout.WEST);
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

    // ---------------------------------------------------------------------
    //  Panel mode Bandingkan
    // ---------------------------------------------------------------------

    private JComponent buatPanelBanding() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setOpaque(false);
        p.add(buatFilterBanding(), BorderLayout.NORTH);

        JPanel bawah = new JPanel(new BorderLayout(0, 16));
        bawah.setOpaque(false);

        JPanel kpi = new JPanel(new GridLayout(1, 3, 14, 0));
        kpi.setOpaque(false);
        kpi.add(kartuKpi(lbBJudul1, lbBNilai1, lbBSub1, false));
        kpi.add(kartuKpi(lbBJudul2, lbBNilai2, lbBSub2, false));
        kpi.add(kartuKpi(lbBJudulSelisih, lbBNilaiSelisih, lbBSubSelisih, true));
        kpi.setPreferredSize(new Dimension(100, 112));
        bawah.add(kpi, BorderLayout.NORTH);

        JPanel isi = new JPanel(new BorderLayout(0, 8));
        isi.setOpaque(false);
        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        JPanel kiri = new JPanel();
        kiri.setOpaque(false);
        kiri.setLayout(new BoxLayout(kiri, BoxLayout.Y_AXIS));
        lbBJudulGrafik.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbBCatatan.setAlignmentX(Component.LEFT_ALIGNMENT);
        kiri.add(lbBJudulGrafik);
        kiri.add(Box.createVerticalStrut(2));
        kiri.add(lbBCatatan);
        kepala.add(kiri, BorderLayout.WEST);
        JPanel legenda = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        legenda.setOpaque(false);
        legenda.add(itemLegenda(Tema.UTAMA, lbLegB1));
        legenda.add(itemLegenda(BIRU_MUDA, lbLegB2));
        kepala.add(legenda, BorderLayout.EAST);
        isi.add(kepala, BorderLayout.NORTH);
        grafikBanding.setPreferredSize(new Dimension(400, 300));
        isi.add(grafikBanding, BorderLayout.CENTER);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
        kartu.add(isi);
        bawah.add(kartu, BorderLayout.CENTER);
        p.add(bawah, BorderLayout.CENTER);
        return p;
    }

    private JComponent buatFilterBanding() {
        YearMonth sekarang = YearMonth.now();
        YearMonth b1 = sekarang.minusMonths(1);
        pilihBulan(cbBulan1, cbTahun1, b1);
        pilihBulan(cbBulan2, cbTahun2, sekarang);

        Dimension ukBulan = new Dimension(130, Tema.TINGGI_KONTROL);
        Dimension ukTahun = new Dimension(90, Tema.TINGGI_KONTROL);
        cbMetrik.setPreferredSize(new Dimension(150, Tema.TINGGI_KONTROL));
        cbBulan1.setPreferredSize(ukBulan);
        cbBulan2.setPreferredSize(ukBulan);
        cbTahun1.setPreferredSize(ukTahun);
        cbTahun2.setPreferredSize(ukTahun);

        ActionListener saatUbah = e -> { if (!sedangMengisi) refreshBanding(); };
        cbMetrik.addActionListener(saatUbah);
        cbBulan1.addActionListener(saatUbah);
        cbBulan2.addActionListener(saatUbah);
        cbTahun1.addActionListener(saatUbah);
        cbTahun2.addActionListener(saatUbah);

        JPanel baris = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        baris.setOpaque(false);
        baris.add(UiUtil.label("Tampilkan", 12.5f, Font.PLAIN, Tema.REDUP));
        baris.add(cbMetrik);
        baris.add(Box.createHorizontalStrut(14));
        baris.add(UiUtil.label("Bulan 1", 12.5f, Font.PLAIN, Tema.REDUP));
        baris.add(cbBulan1);
        baris.add(cbTahun1);
        baris.add(Box.createHorizontalStrut(14));
        baris.add(UiUtil.label("Bulan 2", 12.5f, Font.PLAIN, Tema.REDUP));
        baris.add(cbBulan2);
        baris.add(cbTahun2);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        kartu.add(baris, BorderLayout.CENTER);
        return kartu;
    }

    private static void pilihBulan(JComboBox<String> cbBulan, JComboBox<Integer> cbTahun, YearMonth ym) {
        cbBulan.setSelectedIndex(ym.getMonthValue() - 1);
        cbTahun.setSelectedItem(ym.getYear());
    }

    private static String[] namaBulan() {
        String[] nama = new String[12];
        for (int i = 1; i <= 12; i++) nama[i - 1] = Month.of(i).getDisplayName(TextStyle.FULL, ID);
        return nama;
    }

    private static Integer[] daftarTahun() {
        int sekarang = LocalDate.now().getYear();
        Integer[] tahun = new Integer[6];
        for (int i = 0; i < tahun.length; i++) tahun[i] = sekarang - (tahun.length - 2) + i;
        return tahun;
    }

    private YearMonth bulanTerpilih(JComboBox<String> cbBulan, JComboBox<Integer> cbTahun) {
        Integer tahun = (Integer) cbTahun.getSelectedItem();
        int bulan = Math.max(0, cbBulan.getSelectedIndex()) + 1;
        return YearMonth.of(tahun == null ? LocalDate.now().getYear() : tahun, bulan);
    }

    private static String ringkas(double v) {
        return v < 0 ? "−" + UiUtil.rupiahRingkas(-v) : UiUtil.rupiahRingkas(v);   // rugi: −Rp 775.000
    }

    // =====================================================================
    //  Pembaruan data
    // =====================================================================

    @Override public void refresh() {
        if (periode == Periode.BANDING) {
            kartuLayout.show(wadahIsi, "banding");
            refreshBanding();
            return;
        }
        kartuLayout.show(wadahIsi, "normal");
        hitungPeriode();
        lbPeriode.setText(teksPeriode());

        double pemasukan = service.getTotalPemasukan(mulai, selesai);
        double pengeluaran = service.getTotalPengeluaran(mulai, selesai);
        int transaksi = service.getJumlahTransaksi(mulai, selesai);

        lbPemasukan.setText(ringkas(pemasukan));
        lbPengeluaran.setText(ringkas(pengeluaran));
        lbTransaksi.setText(String.valueOf(transaksi));

        // Laba bersih hanya untuk Bulanan/Tahunan dan hanya bila pengeluaran sudah tercatat.
        // Selain itu laba bersih ditampilkan Rp 0.
        boolean mingguan = periode == Periode.MINGGUAN;
        boolean labaBersih = FinanceService.labaTersedia(mingguan, pengeluaran);
        aturKpi(!mingguan);
        lbJudulLaba.setText("Laba Bersih");
        rJudulLaba.setText("Laba bersih");
        double nilaiLaba = FinanceService.labaBersih(pemasukan, pengeluaran, mingguan);
        lbLaba.setText(ringkas(nilaiLaba));
        rLabaBersih.setText(ringkas(nilaiLaba));
        lbSubLaba.setText(labaBersih ? "Pemasukan dikurangi pengeluaran"
                : "Belum ada pengeluaran tercatat");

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
        Map<KategoriPengeluaran, Double> perKategori = service.getPengeluaranPerKategori(mulai, selesai);
        rGaji.setText(ringkas(perKategori.getOrDefault(KategoriPengeluaran.GAJI, 0.0)));
        rPembelianObat.setText(ringkas(perKategori.getOrDefault(KategoriPengeluaran.PEMBELIAN_OBAT, 0.0)));
        rOperasional.setText(ringkas(perKategori.getOrDefault(KategoriPengeluaran.OPERASIONAL, 0.0)));
        rLainnya.setText(ringkas(perKategori.getOrDefault(KategoriPengeluaran.LAINNYA, 0.0)));
        rTotalPengeluaran.setText(ringkas(pengeluaran));

        perbaruiGrafik();
    }

    private void refreshBanding() {
        metrikBanding = (Metrik) cbMetrik.getSelectedItem();
        if (metrikBanding == null) metrikBanding = Metrik.PEMASUKAN;
        YearMonth b1 = bulanTerpilih(cbBulan1, cbTahun1);
        YearMonth b2 = bulanTerpilih(cbBulan2, cbTahun2);
        hasil1 = hitungBulan(b1, metrikBanding);
        hasil2 = hitungBulan(b2, metrikBanding);

        String n1 = b1.format(BULAN_TAHUN);
        String n2 = b2.format(BULAN_TAHUN);
        String m = metrikBanding.toString();
        lbPeriode.setText("Membandingkan " + n1 + " dengan " + n2);

        lbBJudul1.setText(m + " " + n1);
        lbBJudul2.setText(m + " " + n2);
        isiKartuBulan(lbBNilai1, lbBSub1, hasil1);
        isiKartuBulan(lbBNilai2, lbBSub2, hasil2);

        lbBJudulSelisih.setText("Selisih " + n2 + " vs " + n1);
        if (!hasil1.tersedia || !hasil2.tersedia) {
            lbBNilaiSelisih.setText("—");
            lbBSubSelisih.setText("Butuh data kedua bulan");
        } else {
            double selisih = hasil2.total - hasil1.total;
            lbBNilaiSelisih.setText((selisih >= 0 ? "+" : "−") + ringkas(Math.abs(selisih)));
            if (hasil1.total == 0) {
                lbBSubSelisih.setText("Bulan pembanding belum ada data");
            } else {
                double persen = FinanceService.persenPerubahan(hasil2.total, hasil1.total);
                lbBSubSelisih.setText((persen >= 0 ? "▲ " : "▼ ")
                        + String.format(ID, "%.0f", Math.abs(persen)) + "% dibanding " + n1);
            }
        }

        lbBJudulGrafik.setText("Perbandingan " + m + " Harian");
        lbBCatatan.setText(metrikBanding == Metrik.LABA_BERSIH
                ? "Laba bersih per hari = pemasukan − pengeluaran. Bulan tanpa pengeluaran tidak ditampilkan."
                : "Dalam rupiah, per tanggal");
        lbLegB1.setText(n1);
        lbLegB2.setText(n2);

        int hari = Math.max(hasil1.harian.length, hasil2.harian.length);
        String[] label = new String[hari];
        double[] a = new double[hari];
        double[] b = new double[hari];
        for (int i = 0; i < hari; i++) {
            label[i] = String.valueOf(i + 1);
            if (i < hasil1.harian.length) a[i] = hasil1.harian[i];
            if (i < hasil2.harian.length) b[i] = hasil2.harian[i];
        }
        grafikBanding.setNama(n1, n2);
        grafikBanding.setData(label, a, b);
    }

    private void isiKartuBulan(JLabel nilai, JLabel sub, HasilBulan h) {
        if (!h.tersedia) {
            nilai.setText(ringkas(0));
            sub.setText("Belum ada pengeluaran tercatat");
        } else {
            nilai.setText(ringkas(h.total));
            sub.setText(h.transaksi + " transaksi selesai");
        }
    }

    private HasilBulan hitungBulan(YearMonth ym, Metrik metrik) {
        LocalDate awal = ym.atDay(1);
        LocalDate akhir = ym.atEndOfMonth();
        Map<LocalDate, Double> masuk = service.getPemasukanHarian(awal, akhir);
        Map<LocalDate, Double> keluar = service.getPengeluaranHarian(awal, akhir);
        HasilBulan h = new HasilBulan();
        h.bulan = ym;
        h.harian = new double[ym.lengthOfMonth()];
        h.transaksi = service.getJumlahTransaksi(awal, akhir);
        double totalMasuk = 0, totalKeluar = 0;
        for (int i = 0; i < h.harian.length; i++) {
            LocalDate d = awal.plusDays(i);
            double mk = masuk.getOrDefault(d, 0.0);
            double kl = keluar.getOrDefault(d, 0.0);
            totalMasuk += mk;
            totalKeluar += kl;
            h.harian[i] = switch (metrik) {
                case PEMASUKAN -> mk;
                case PENGELUARAN -> kl;
                case LABA_BERSIH -> mk - kl;
            };
        }
        switch (metrik) {
            case PEMASUKAN -> h.total = totalMasuk;
            case PENGELUARAN -> h.total = totalKeluar;
            case LABA_BERSIH -> {
                // Laba bersih baru ada bila pengeluaran bulan itu sudah tercatat.
                h.tersedia = FinanceService.labaTersedia(false, totalKeluar);
                h.total = FinanceService.labaBersih(totalMasuk, totalKeluar, false);
                if (!h.tersedia) java.util.Arrays.fill(h.harian, 0.0);
            }
        }
        return h;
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
            case BANDING -> { }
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
        double persen = FinanceService.persenPerubahan(sekarang, lalu);
        String angka = String.format(ID, "%.0f", Math.abs(persen));
        String panah = persen >= 0 ? "▲" : "▼";
        return panah + " " + angka + "% dibanding " + satuan + " lalu";
    }

    private void perbaruiGrafik() {
        if (mulai == null) return;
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
        grafik.setTampil(tampilPemasukan, tampilPengeluaran);
        grafik.setData(label.toArray(new String[0]),
                nilaiMasuk.stream().mapToDouble(Double::doubleValue).toArray(),
                nilaiKeluar.stream().mapToDouble(Double::doubleValue).toArray());
    }

    // =====================================================================
    //  Ekspor
    // =====================================================================

    private void ekspor() {
        if (periode == Periode.BANDING) {
            eksporBanding();
            return;
        }
        double pemasukan = service.getTotalPemasukan(mulai, selesai);
        double pengeluaran = service.getTotalPengeluaran(mulai, selesai);
        boolean mingguan = periode == Periode.MINGGUAN;

        List<String> baris = new ArrayList<>();
        baris.add("Periode: " + teksPeriode());
        baris.add("");
        baris.add("Total Pemasukan    : " + KlinikService.rupiah(pemasukan));
        baris.add("Total Pengeluaran  : " + KlinikService.rupiah(pengeluaran));
        if (!mingguan)
            baris.add("Laba Bersih        : " + KlinikService.rupiah(
                    FinanceService.labaBersih(pemasukan, pengeluaran, false)));
        baris.add("Transaksi Selesai  : " + service.getJumlahTransaksi(mulai, selesai));
        baris.add("");
        baris.add("RINGKASAN LABA RUGI");
        baris.add("Jasa poli            : " + KlinikService.rupiah(service.getPendapatanLayanan(mulai, selesai)));
        baris.add("Penjualan obat       : " + KlinikService.rupiah(service.getPendapatanObat(mulai, selesai)));
        baris.add("Total pemasukan      : " + KlinikService.rupiah(pemasukan));
        Map<KategoriPengeluaran, Double> perKategori = service.getPengeluaranPerKategori(mulai, selesai);
        for (KategoriPengeluaran k : KategoriPengeluaran.values())
            baris.add(String.format("%-20s : %s", k.getLabel(), KlinikService.rupiah(perKategori.getOrDefault(k, 0.0))));
        baris.add("Total pengeluaran    : " + KlinikService.rupiah(pengeluaran));
        if (!mingguan)
            baris.add("Laba bersih          : " + KlinikService.rupiah(
                    FinanceService.labaBersih(pemasukan, pengeluaran, false)));
        EksporPdf.simpan(this, "laporan-laba-rugi.pdf", "Laporan Laba Rugi Medicare", baris);
    }

    private void eksporBanding() {
        if (hasil1 == null || hasil2 == null) refreshBanding();
        String n1 = hasil1.bulan.format(BULAN_TAHUN);
        String n2 = hasil2.bulan.format(BULAN_TAHUN);
        List<String> baris = new ArrayList<>();
        baris.add("Perbandingan " + metrikBanding + ": " + n1 + " dan " + n2);
        baris.add("");
        baris.add(String.format("%-16s : %s", n1, teksTotal(hasil1)));
        baris.add(String.format("%-16s : %s", n2, teksTotal(hasil2)));
        if (hasil1.tersedia && hasil2.tersedia) {
            double selisih = hasil2.total - hasil1.total;
            baris.add(String.format("%-16s : %s%s", "Selisih", selisih >= 0 ? "+" : "-",
                    KlinikService.rupiah(Math.abs(selisih))));
        }
        baris.add("");
        baris.add("RINCIAN PER TANGGAL (" + metrikBanding + ")");
        int hari = Math.max(hasil1.harian.length, hasil2.harian.length);
        for (int i = 0; i < hari; i++) {
            double a = i < hasil1.harian.length ? hasil1.harian[i] : 0;
            double b = i < hasil2.harian.length ? hasil2.harian[i] : 0;
            if (a == 0 && b == 0) continue;
            baris.add(String.format("Tgl %2d : %s  |  %s", i + 1,
                    KlinikService.rupiah(a), KlinikService.rupiah(b)));
        }
        EksporPdf.simpan(this, "perbandingan-laba-rugi.pdf", "Perbandingan Bulanan Medicare", baris);
    }

    private static String teksTotal(HasilBulan h) {
        return h.tersedia ? KlinikService.rupiah(h.total) : KlinikService.rupiah(0) + " (belum ada pengeluaran tercatat)";
    }

    // =====================================================================
    //  Komponen grafik dan segmen
    // =====================================================================

    /**
     * Grafik batang berpasangan (dua seri) per label. Dipakai untuk pemasukan/pengeluaran
     * dan untuk perbandingan dua bulan. Mendukung nilai negatif dan seri yang bisa disembunyikan.
     */
    private static final class GrafikBatang extends JComponent {
        private static final int KIRI = 8, KANAN = 8, ATAS = 16, BAWAH = 32;

        private String[] label = new String[0];
        private double[] a = new double[0];
        private double[] b = new double[0];
        private String namaA = "Seri 1";
        private String namaB = "Seri 2";
        private boolean tampilA = true;
        private boolean tampilB = true;

        GrafikBatang() {
            setToolTipText("");   // mendaftarkan komponen ke ToolTipManager
        }

        void setNama(String a, String b) { this.namaA = a; this.namaB = b; }

        void setTampil(boolean a, boolean b) {
            this.tampilA = a;
            this.tampilB = b;
            repaint();
        }

        void setData(String[] label, double[] a, double[] b) {
            this.label = label;
            this.a = a;
            this.b = b;
            repaint();
        }

        @Override public String getToolTipText(MouseEvent e) {
            int w = getWidth();
            int lebarPlot = w - KIRI - KANAN;
            if (label.length == 0 || lebarPlot <= 0) return null;
            int i = (int) ((e.getX() - KIRI) / (lebarPlot / (double) label.length));
            if (i < 0 || i >= label.length) return null;
            StringBuilder sb = new StringBuilder("<html><b>").append(label[i]).append("</b>");
            if (tampilA) sb.append("<br>").append(namaA).append(": ").append(KlinikService.rupiah(a[i]));
            if (tampilB) sb.append("<br>").append(namaB).append(": ").append(KlinikService.rupiah(b[i]));
            return sb.append("</html>").toString();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int lebarPlot = w - KIRI - KANAN;
            int tinggiPlot = h - ATAS - BAWAH;
            if (lebarPlot <= 0 || tinggiPlot <= 0 || label.length == 0) {
                g2.dispose();
                return;
            }
            double maks = 0, min = 0;
            for (int i = 0; i < label.length; i++) {
                if (tampilA) { maks = Math.max(maks, a[i]); min = Math.min(min, a[i]); }
                if (tampilB) { maks = Math.max(maks, b[i]); min = Math.min(min, b[i]); }
            }
            if (maks == 0 && min == 0) maks = 1;
            double rentang = maks - min;
            double y0 = ATAS + tinggiPlot * maks / rentang;   // posisi garis nol

            g2.setColor(new Color(0xE2EAF8));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(KIRI, (int) Math.round(y0), w - KANAN, (int) Math.round(y0));

            int seri = (tampilA ? 1 : 0) + (tampilB ? 1 : 0);
            double lebarGrup = lebarPlot / (double) label.length;
            double lebarBar = Math.max(4, Math.min(18, lebarGrup * (seri == 1 ? 0.34 : 0.24)));
            double jarak = Math.max(2, Math.min(8, lebarGrup * 0.10));
            for (int i = 0; i < label.length; i++) {
                double tengah = KIRI + lebarGrup * (i + 0.5);
                if (seri == 2) {
                    gambarBar(g2, tengah - lebarBar - jarak / 2, lebarBar, a[i], y0, tinggiPlot, rentang, Tema.UTAMA);
                    gambarBar(g2, tengah + jarak / 2, lebarBar, b[i], y0, tinggiPlot, rentang, BIRU_MUDA);
                } else if (tampilA) {
                    gambarBar(g2, tengah - lebarBar / 2, lebarBar, a[i], y0, tinggiPlot, rentang, Tema.UTAMA);
                } else if (tampilB) {
                    gambarBar(g2, tengah - lebarBar / 2, lebarBar, b[i], y0, tinggiPlot, rentang, BIRU_MUDA);
                }

                g2.setColor(Tema.REDUP);
                g2.setFont(Tema.font(Font.PLAIN, 10.5f));
                FontMetrics fm = g2.getFontMetrics();
                String t = label[i];
                int tx = (int) Math.round(tengah - fm.stringWidth(t) / 2.0);
                g2.drawString(t, tx, h - 10);
            }
            g2.dispose();
        }

        private static void gambarBar(Graphics2D g2, double x, double lebar, double nilai,
                                      double y0, int tinggiPlot, double rentang, Color warna) {
            double tinggi = tinggiPlot * Math.abs(nilai) / rentang;
            if (tinggi < 0.5) return;
            g2.setColor(warna);
            double y = nilai >= 0 ? y0 - tinggi : y0;
            g2.fill(new RoundRectangle2D.Double(x, y, lebar, tinggi, 6, 6));
        }
    }

    /** Kontrol segmen Mingguan / Bulanan / Tahunan / Bandingkan yang meniru pil pada rancangan. */
    private static final class SegmenPeriode extends JComponent {
        private final String[] label = {"Mingguan", "Bulanan", "Tahunan", "Bandingkan"};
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
