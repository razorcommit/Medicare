package com.medicare.view;

import com.medicare.model.KategoriPengeluaran;
import com.medicare.model.Pengeluaran;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Finance: catatan pengeluaran operasional klinik dan form penambahannya. */
public class PengeluaranPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("dd MMM", new Locale("id", "ID"));

    private final KlinikService service;
    private final KolomTanggal dari = new KolomTanggal("dd/mm/yyyy");
    private final KolomTanggal sampai = new KolomTanggal("dd/mm/yyyy");
    private final DefaultTableModel model = UiUtil.model("Tanggal", "Kategori", "Keterangan", "Jumlah");
    private final JTable table = UiUtil.table(model);
    private final JLabel lblTotal = new JLabel("Rp 0");
    private final JLabel lblBanner = UiUtil.label("Total pengeluaran minggu ini", 13f, Font.PLAIN,
            new Color(0xCFE0FF));
    private final List<Pengeluaran> dataSaatIni = new ArrayList<>();

    private final KolomTanggal tglForm = new KolomTanggal("dd/mm/yyyy");
    private final JComboBox<KategoriPengeluaran> cbKategori = new JComboBox<>(KategoriPengeluaran.values());
    private final JTextField tfKeterangan = new JTextField(18);
    private final JTextField tfJumlah = new JTextField(18);

    public PengeluaranPanel(KlinikService service) {
        super(new GridBagLayout());
        this.service = service;
        setOpaque(false);

        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.gridx = 0;
        g.weightx = 1.60;
        g.insets = new Insets(0, 0, 0, 16);
        add(buatKartuTabel(), g);
        g.gridx = 1;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        add(buatKartuForm(), g);

        LocalDate hariIni = LocalDate.now();
        dari.setTanggal(hariIni.minusDays(6));
        sampai.setTanggal(hariIni);
        tglForm.setTanggal(hariIni);
        for (KolomTanggal k : new KolomTanggal[]{dari, sampai}) {
            k.addActionListener(e -> refresh());
            k.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusLost(java.awt.event.FocusEvent e) { refresh(); }
            });
        }
        refresh();
    }

    private JComponent buatKartuTabel() {
        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);

        JPanel kepala = new JPanel(new BorderLayout(16, 6));
        kepala.setOpaque(false);
        kepala.add(UiUtil.judul("Catatan Pengeluaran"), BorderLayout.WEST);
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        filter.setOpaque(false);
        dari.setPreferredSize(new Dimension(132, Tema.TINGGI_KONTROL));
        sampai.setPreferredSize(new Dimension(132, Tema.TINGGI_KONTROL));
        filter.add(dari);
        filter.add(sampai);
        kepala.add(filter, BorderLayout.EAST);
        isi.add(kepala, BorderLayout.NORTH);

        JPanel badan = new JPanel(new BorderLayout(0, 14));
        badan.setOpaque(false);

        PanelKaca total = new PanelKaca(new BorderLayout());
        total.solid(Tema.UTAMA);
        total.setBorder(BorderFactory.createEmptyBorder(15, 18, 15, 18));
        total.setPreferredSize(new Dimension(100, 64));
        lblTotal.setFont(Tema.font(Font.BOLD, 24f));
        lblTotal.setForeground(Color.WHITE);
        total.add(lblBanner, BorderLayout.WEST);
        total.add(lblTotal, BorderLayout.EAST);
        badan.add(total, BorderLayout.NORTH);

        table.setRowHeight(40);
        UiUtil.lebar(table, 100, 150, 300, 130);
        table.getColumnModel().getColumn(1).setCellRenderer(UiUtil.lencana());
        UiUtil.kanan(table, 3);
        badan.add(UiUtil.gulirTabel(table), BorderLayout.CENTER);
        badan.add(UiUtil.redup("Pengeluaran yang tersimpan langsung masuk ke Laporan Laba Rugi.", 11.5f),
                BorderLayout.SOUTH);
        isi.add(badan, BorderLayout.CENTER);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(22, 24, 18, 24));
        kartu.add(isi);
        return kartu;
    }

    private JComponent buatKartuForm() {
        JPanel isi = new JPanel(new BorderLayout(0, 14));
        isi.setOpaque(false);
        isi.add(UiUtil.judul("Catat Pengeluaran"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;
        UiUtil.barisForm(form, g, 0, "Tanggal:", tglForm, 200);
        UiUtil.barisForm(form, g, 1, "Kategori:", cbKategori, 200);
        UiUtil.barisForm(form, g, 2, "Keterangan:", tfKeterangan, 200);
        UiUtil.barisForm(form, g, 3, "Jumlah (Rp):", tfJumlah, 200);

        JPanel tombol = new JPanel(new GridBagLayout());
        tombol.setOpaque(false);
        GridBagConstraints tg = new GridBagConstraints();
        tg.gridy = 0;
        tg.fill = GridBagConstraints.HORIZONTAL;
        tg.gridx = 0;
        tg.weightx = 1.5;
        tg.insets = new Insets(4, 0, 0, 10);
        JButton simpan = new JButton("Simpan Pengeluaran");
        simpan.addActionListener(e -> simpan());
        tombol.add(simpan, tg);
        tg.gridx = 1;
        tg.weightx = 1;
        tg.insets = new Insets(4, 0, 0, 0);
        JButton kosong = Tema.sekunder(new JButton("Kosongkan"));
        kosong.addActionListener(e -> kosongkan());
        tombol.add(kosong, tg);

        g.gridx = 0;
        g.gridy = 4;
        g.gridwidth = 2;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(2, 0, 16, 0);
        form.add(tombol, g);

        PanelKaca info = new PanelKaca(new BorderLayout());
        info.solid(new Color(0xE7EFFC));
        info.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        info.add(UiUtil.redup("Pengeluaran yang disimpan langsung masuk ke Laporan Laba Rugi.", 12f));
        g.gridy = 5;
        g.insets = new Insets(0, 0, 0, 0);
        form.add(info, g);

        g.gridy = 6;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        form.add(Box.createGlue(), g);

        isi.add(form, BorderLayout.CENTER);
        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(22, 22, 18, 22));
        kartu.add(isi);
        return kartu;
    }

    private void simpan() {
        LocalDate tanggal = tglForm.getTanggal();
        if (tanggal == null) {
            tglForm.tandaiTidakValid();
            UiUtil.warn(this, "Tanggal pengeluaran wajib diisi dengan format dd/MM/yyyy.");
            return;
        }
        double jumlah = parseUang(tfJumlah.getText());
        if (jumlah <= 0) {
            UiUtil.warn(this, "Jumlah pengeluaran harus lebih dari 0.");
            return;
        }
        try {
            service.tambahPengeluaran(tanggal, (KategoriPengeluaran) cbKategori.getSelectedItem(),
                    tfKeterangan.getText().trim(), jumlah);
            UiUtil.info(this, "Pengeluaran sebesar " + KlinikService.rupiah(jumlah) + " berhasil disimpan.");
            tglForm.setTanggal(LocalDate.now());
            tfKeterangan.setText("");
            tfJumlah.setText("");
            refresh();
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
    }

    private void kosongkan() {
        tglForm.setTanggal(LocalDate.now());
        cbKategori.setSelectedIndex(0);
        tfKeterangan.setText("");
        tfJumlah.setText("");
        tfKeterangan.requestFocusInWindow();
    }

    private static double parseUang(String teks) {
        String angka = teks == null ? "" : teks.replaceAll("[^0-9]", "");
        if (angka.isEmpty()) return 0;
        try {
            return Double.parseDouble(angka);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override public void refresh() {
        LocalDate awal = dari.getTanggal();
        LocalDate akhir = sampai.getTanggal();
        if (!dari.getText().trim().isEmpty() && awal == null) dari.tandaiTidakValid();
        if (!sampai.getText().trim().isEmpty() && akhir == null) sampai.tandaiTidakValid();
        if (awal != null && akhir != null && awal.isAfter(akhir)) {
            dari.tandaiTidakValid();
            sampai.tandaiTidakValid();
            awal = null;
            akhir = null;
        }

        dataSaatIni.clear();
        for (Pengeluaran p : service.getDaftarPengeluaran()) {
            if (awal != null && p.getTanggal().isBefore(awal)) continue;
            if (akhir != null && p.getTanggal().isAfter(akhir)) continue;
            dataSaatIni.add(p);
        }

        model.setRowCount(0);
        double total = 0;
        for (Pengeluaran p : dataSaatIni) {
            model.addRow(new Object[]{p.getTanggal().format(TANGGAL), p.getKategori().getLabel(),
                    p.getKeterangan(), KlinikService.rupiah(p.getJumlah())});
            total += p.getJumlah();
        }
        lblTotal.setText(UiUtil.rupiahRingkas(total));

        long hari = awal == null || akhir == null ? 0 : ChronoUnit.DAYS.between(awal, akhir) + 1;
        String keterangan = hari <= 0 ? "periode ini" : hari <= 7 ? "minggu ini" : "periode ini";
        lblBanner.setText("Total pengeluaran " + keterangan);
    }
}
