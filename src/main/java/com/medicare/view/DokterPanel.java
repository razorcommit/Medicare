package com.medicare.view;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Dokter: antrean di kiri, form diagnosis & resep pasien terpilih di kanan. */
public class DokterPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final Dokter dokter;

    private final JPanel daftarAntrean = new JPanel();
    private final JLabel lbJumlah = UiUtil.redup("", 12.5f);
    private List<Kunjungan> antreanSaatIni = new ArrayList<>();
    private Kunjungan aktif;

    private final JLabel lbNama = UiUtil.judul("Pilih pasien");
    private final JLabel lbSub = UiUtil.redup("Pilih pasien dari antrean di kiri.", 12.5f);
    private final JLabel lbAlergi = new JLabel("Alergi obat: -");
    private final JTextField tfDiagnosis = new JTextField(24);
    private final JTextArea taCatatan = new JTextArea(4, 24);
    private final JLabel lbDiagnosis = UiUtil.label("Diagnosa", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbCatatan = UiUtil.label("Catatan pemeriksaan", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbResep = UiUtil.label("Resep obat", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbObat = UiUtil.redup("Obat", 12f);
    private final JLabel lbJumlahObat = UiUtil.redup("Jumlah", 12f);
    private final JLabel lbAturan = UiUtil.redup("Aturan pakai", 12f);

    private final JComboBox<Obat> cbObat = new JComboBox<>();
    private final JSpinner spJumlah = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTextField tfAturan = new JTextField(14);
    private final DefaultTableModel resepModel = UiUtil.model("Obat", "Jumlah", "Aturan pakai", "Hapus");
    private final JTable resepTable = UiUtil.table(resepModel);
    private final List<ItemResep> itemResep = new ArrayList<>();

    private final JButton btnSimpan = new JButton("Simpan dan Kirim ke Apotek");
    private final JButton btnKosong = Tema.sekunder(new JButton("Kosongkan"));
    private final JPanel isiKanan = new JPanel(new BorderLayout());

    // Hasil pemeriksaan fisik (dikembalikan dari tampilan lama).
    private final JTextField tfTinggi = new JTextField(6);
    private final JTextField tfBerat = new JTextField(6);
    private final JTextField tfTensi = new JTextField(8);
    private final JTextField tfAlergi = new JTextField(16);
    private final JTextField tfRiwayat = new JTextField(24);
    private final JLabel lbRiwayat = UiUtil.label("Riwayat penyakit", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbTinggi = UiUtil.label("Tinggi badan (cm)", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbBerat = UiUtil.label("Berat badan (kg)", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbTensi = UiUtil.label("Tekanan darah (mmHg)", 13f, Font.PLAIN, Tema.REDUP);
    private final JLabel lbAlergiObat = UiUtil.label("Alergi obat", 13f, Font.PLAIN, Tema.REDUP);

    public DokterPanel(KlinikService service, Dokter dokter) {
        super(new BorderLayout(16, 0));
        this.service = service;
        this.dokter = dokter;
        setOpaque(false);

        daftarAntrean.setOpaque(false);
        daftarAntrean.setLayout(new BoxLayout(daftarAntrean, BoxLayout.Y_AXIS));

        add(buatKartuAntrean(), BorderLayout.WEST);
        add(buatKartuPemeriksaan(), BorderLayout.CENTER);

        resepTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = resepTable.rowAtPoint(e.getPoint());
                int col = resepTable.columnAtPoint(e.getPoint());
                if (row >= 0 && col == 3 && row < itemResep.size()) {
                    itemResep.remove(row);
                    muatResep();
                }
            }
        });

        service.getDaftarObat().forEach(cbObat::addItem);
        setFormAktif(false);
        refresh();
    }

    private JComponent buatKartuAntrean() {
        JPanel isi = new JPanel(new BorderLayout(0, 12));
        isi.setOpaque(false);
        JPanel kepala = new JPanel(new BorderLayout(0, 3));
        kepala.setOpaque(false);
        kepala.add(UiUtil.judul("Antrean Pemeriksaan"), BorderLayout.NORTH);
        kepala.add(lbJumlah, BorderLayout.SOUTH);
        isi.add(kepala, BorderLayout.NORTH);

        JScrollPane gulir = new JScrollPane(daftarAntrean);
        gulir.setBorder(BorderFactory.createEmptyBorder());
        gulir.getViewport().setOpaque(false);
        gulir.setOpaque(false);
        gulir.getVerticalScrollBar().setUnitIncrement(22);
        isi.add(gulir, BorderLayout.CENTER);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(isi);
        kartu.setPreferredSize(new Dimension(330, 600));
        return kartu;
    }

    private JComponent buatKartuPemeriksaan() {
        JPanel detail = new JPanel(new GridBagLayout());
        detail.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        JPanel kepala = new JPanel(new BorderLayout(12, 0));
        kepala.setOpaque(false);
        JPanel nama = new JPanel(new GridBagLayout());
        nama.setOpaque(false);
        GridBagConstraints ng = new GridBagConstraints();
        ng.gridx = 0; ng.gridy = 0; ng.weightx = 1; ng.anchor = GridBagConstraints.WEST;
        nama.add(lbNama, ng);
        ng.gridy = 1;
        ng.insets = new Insets(3, 0, 0, 0);
        nama.add(lbSub, ng);
        kepala.add(nama, BorderLayout.CENTER);

        PanelKaca alergi = new PanelKaca(new BorderLayout());
        alergi.solid(new Color(0xE7EFFC));
        alergi.setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
        lbAlergi.setFont(Tema.font(Font.PLAIN, 12.5f));
        lbAlergi.setForeground(Tema.REDUP);
        alergi.add(lbAlergi);
        kepala.add(alergi, BorderLayout.EAST);

        g.gridy = 0;
        g.insets = new Insets(0, 0, 12, 0);
        detail.add(kepala, g);

        JPanel barisVital = new JPanel(new GridBagLayout());
        barisVital.setOpaque(false);
        GridBagConstraints vg = new GridBagConstraints();
        vg.anchor = GridBagConstraints.WEST;
        vg.fill = GridBagConstraints.HORIZONTAL;
        JLabel[] labelVital = {lbTinggi, lbBerat, lbTensi, lbAlergiObat};
        JTextField[] isianVital = {tfTinggi, tfBerat, tfTensi, tfAlergi};
        double[] bobot = {1, 1, 1.2, 2};
        for (int i = 0; i < labelVital.length; i++) {
            vg.gridx = i;
            vg.weightx = bobot[i];
            vg.insets = new Insets(0, 0, 4, i < labelVital.length - 1 ? 12 : 0);
            vg.gridy = 0;
            barisVital.add(labelVital[i], vg);
            vg.insets = new Insets(0, 0, 0, i < labelVital.length - 1 ? 12 : 0);
            vg.gridy = 1;
            isianVital[i].setPreferredSize(new Dimension(90, Tema.TINGGI_KONTROL));
            barisVital.add(isianVital[i], vg);
        }
        g.gridy = 1;
        g.insets = new Insets(0, 0, 10, 0);
        detail.add(barisVital, g);

        g.gridy = 2;
        g.insets = new Insets(0, 0, 4, 0);
        detail.add(lbRiwayat, g);
        g.gridy = 3;
        g.insets = new Insets(0, 0, 10, 0);
        tfRiwayat.setPreferredSize(new Dimension(200, Tema.TINGGI_KONTROL));
        detail.add(tfRiwayat, g);

        g.gridy = 4;
        g.insets = new Insets(0, 0, 4, 0);
        detail.add(lbDiagnosis, g);
        g.gridy = 5;
        g.insets = new Insets(0, 0, 10, 0);
        tfDiagnosis.setPreferredSize(new Dimension(200, Tema.TINGGI_KONTROL));
        detail.add(tfDiagnosis, g);

        g.gridy = 6;
        g.insets = new Insets(0, 0, 4, 0);
        detail.add(lbCatatan, g);
        g.gridy = 7;
        g.insets = new Insets(0, 0, 10, 0);
        taCatatan.setLineWrap(true);
        taCatatan.setWrapStyleWord(true);
        taCatatan.setFont(Tema.font(Font.PLAIN, 13f));
        JScrollPane catatan = new JScrollPane(taCatatan);
        catatan.setBorder(BorderFactory.createLineBorder(Tema.BORDER_KUAT));
        catatan.setPreferredSize(new Dimension(200, 84));
        detail.add(catatan, g);

        g.gridy = 8;
        g.insets = new Insets(0, 0, 5, 0);
        detail.add(lbResep, g);

        JPanel barisObat = new JPanel(new GridBagLayout());
        barisObat.setOpaque(false);
        GridBagConstraints og = new GridBagConstraints();
        og.anchor = GridBagConstraints.WEST;
        og.gridx = 0; og.gridy = 0; og.insets = new Insets(0, 0, 5, 12);
        barisObat.add(lbObat, og);
        og.gridx = 1; og.insets = new Insets(0, 0, 5, 12);
        barisObat.add(lbJumlahObat, og);
        og.gridx = 2; og.insets = new Insets(0, 0, 5, 0);
        barisObat.add(lbAturan, og);

        og.gridy = 1; og.gridx = 0; og.weightx = 1; og.fill = GridBagConstraints.HORIZONTAL; og.insets = new Insets(0, 0, 0, 12);
        cbObat.setPreferredSize(new Dimension(260, Tema.TINGGI_KONTROL));
        barisObat.add(cbObat, og);
        og.gridx = 1; og.weightx = 0; og.fill = GridBagConstraints.NONE;
        spJumlah.setPreferredSize(new Dimension(80, Tema.TINGGI_KONTROL));
        barisObat.add(spJumlah, og);
        og.gridx = 2;
        tfAturan.setPreferredSize(new Dimension(170, Tema.TINGGI_KONTROL));
        barisObat.add(tfAturan, og);
        og.gridx = 3;
        JButton tambah = Tema.sekunder(new JButton("Tambah Obat"));
        tambah.addActionListener(e -> tambahObat());
        barisObat.add(tambah, og);

        g.gridy = 9;
        g.insets = new Insets(0, 0, 8, 0);
        detail.add(barisObat, g);

        resepTable.setRowHeight(34);
        UiUtil.lebar(resepTable, 260, 90, 180, 80);
        UiUtil.kanan(resepTable, 1);
        resepTable.getColumnModel().getColumn(3).setCellRenderer(new HapusRenderer());
        JScrollPane spResep = UiUtil.gulirTabel(resepTable);
        spResep.setPreferredSize(new Dimension(200, 130));
        g.gridy = 10;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new Insets(0, 0, 8, 0);
        detail.add(spResep, g);

        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        tombol.setOpaque(false);
        btnKosong.addActionListener(e -> kosongkanForm());
        btnSimpan.addActionListener(e -> simpan());
        tombol.add(btnKosong);
        tombol.add(btnSimpan);
        g.gridy = 11;
        g.weighty = 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 0, 0);
        detail.add(tombol, g);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(detail);
        return kartu;
    }

    private void setFormAktif(boolean on) {
        for (JComponent c : new JComponent[]{tfTinggi, tfBerat, tfTensi, tfAlergi, tfRiwayat, tfDiagnosis, taCatatan, cbObat, spJumlah, tfAturan,
                btnSimpan, btnKosong, resepTable}) c.setEnabled(on);
    }

    private void pilih(Kunjungan k) {
        try {
            service.panggilPasien(k, dokter);
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
            refresh();
            return;
        }
        aktif = k;
        kosongkanForm();
        setFormAktif(true);
        Pasien p = k.getPasien();
        lbNama.setText(p.getNama());
        lbSub.setText(k.getNomorAntrean() + " · " + p.getNoRekamMedis() + " · " + p.getJenisPasien()
                + " · Keluhan: " + p.getKeluhan());
        lbAlergi.setText("Alergi obat: [data pasien]");
        renderAntrean();
    }

    private void renderAntrean() {
        daftarAntrean.removeAll();
        int jumlah = antreanSaatIni.size();
        Set<Poli> polis = service.getPoliBertugas(dokter, LocalDate.now());
        String poli = polis.isEmpty() ? "Tidak bertugas hari ini"
                : polis.stream().map(Poli::getLabel).collect(Collectors.joining(", "));
        lbJumlah.setText(poli + " · " + jumlah + " pasien menunggu");

        for (Kunjungan k : antreanSaatIni) {
            boolean terpilih = aktif != null && aktif.getNomorAntrean().equals(k.getNomorAntrean());
            daftarAntrean.add(new KartuAntrean(k, terpilih));
            daftarAntrean.add(Box.createVerticalStrut(10));
        }
        if (antreanSaatIni.isEmpty()) {
            JLabel kosong = UiUtil.redup("Belum ada pasien menunggu.", 12.5f);
            kosong.setBorder(BorderFactory.createEmptyBorder(10, 6, 0, 6));
            daftarAntrean.add(kosong);
        }
        daftarAntrean.revalidate();
        daftarAntrean.repaint();
    }

    private final class KartuAntrean extends JPanel {
        private final Kunjungan k;
        private final boolean terpilih;

        KartuAntrean(Kunjungan k, boolean terpilih) {
            this.k = k;
            this.terpilih = terpilih;
            setOpaque(false);
            setLayout(new GridBagLayout());
            setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
            GridBagConstraints g = new GridBagConstraints();
            g.gridx = 0; g.gridy = 0; g.anchor = GridBagConstraints.WEST;
            JLabel atas = UiUtil.label(k.getNomorAntrean() + " · " + k.getPasien().getNama(), 13.5f, Font.BOLD,
                    terpilih ? Color.WHITE : Tema.TEKS);
            JLabel bawah = UiUtil.label(k.getPasien().getJenisPasien() + " · " + k.getPasien().getKeluhan(), 11.5f,
                    Font.PLAIN, terpilih ? new Color(0xDCE8FB) : Tema.REDUP);
            g.gridy = 0; add(atas, g);
            g.gridy = 1; g.insets = new Insets(3, 0, 0, 0); add(bawah, g);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { pilih(k); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(terpilih ? Tema.UTAMA : new Color(255, 255, 255, 235));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            if (!terpilih) {
                g2.setColor(Tema.BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private void tambahObat() {
        if (aktif == null) { UiUtil.warn(this, "Pilih pasien terlebih dahulu."); return; }
        Obat o = (Obat) cbObat.getSelectedItem();
        if (o == null) return;
        int jml = (Integer) spJumlah.getValue();
        String aturan = tfAturan.getText().trim();
        if (aturan.isEmpty()) { UiUtil.warn(this, "Isi aturan pakai (mis. 3x1 sesudah makan)."); return; }
        itemResep.add(new ItemResep(o, jml, aturan));
        muatResep();
        tfAturan.setText("");
    }

    private void muatResep() {
        resepModel.setRowCount(0);
        for (ItemResep i : itemResep)
            resepModel.addRow(new Object[]{i.getObat().getNama(), i.getJumlah() + " " + i.getObat().getSatuan(),
                    i.getAturanPakai(), "Hapus"});
    }

    private void simpan() {
        if (aktif == null) { UiUtil.warn(this, "Pilih pasien dari antrean terlebih dahulu."); return; }
        String diagnosis = tfDiagnosis.getText().trim();
        if (diagnosis.isEmpty()) { UiUtil.warn(this, "Diagnosis wajib diisi."); return; }
        double tinggi, berat;
        try {
            tinggi = Double.parseDouble(tfTinggi.getText().trim().replace(',', '.'));
            berat = Double.parseDouble(tfBerat.getText().trim().replace(',', '.'));
        } catch (NumberFormatException ex) {
            UiUtil.warn(this, "Tinggi dan berat badan harus berupa angka.");
            return;
        }
        if (tinggi <= 0 || berat <= 0) { UiUtil.warn(this, "Tinggi dan berat badan harus lebih dari 0."); return; }
        String tensi = tfTensi.getText().trim();
        if (!tensi.matches("\\d{2,3}/\\d{2,3}")) { UiUtil.warn(this, "Tekanan darah format 120/80."); return; }
        String riwayat = tfRiwayat.getText().trim();
        String catatan = taCatatan.getText().trim();
        // Riwayat penyakit dan catatan disimpan di satu kolom riwayat pada Pemeriksaan.
        if (!riwayat.isEmpty() && !catatan.isEmpty()) catatan = riwayat + " | Catatan: " + catatan;
        else if (!riwayat.isEmpty()) catatan = riwayat;
        Resep resep = new Resep();
        itemResep.forEach(resep::tambah);
        try {
            service.simpanPemeriksaan(aktif,
                    new Pemeriksaan(tinggi, berat, tensi,
                            tfAlergi.getText().trim().isEmpty() ? "-" : tfAlergi.getText().trim(),
                            catatan.isEmpty() ? "-" : catatan, diagnosis, resep), dokter);
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
            aktif = null;
            bersihkanDetail();
            refresh();
            return;
        }
        UiUtil.info(this, "Pemeriksaan tersimpan dan resep dikirim ke apotek.");
        aktif = null;
        bersihkanDetail();
        refresh();
    }

    private void kosongkanForm() {
        tfTinggi.setText("");
        tfBerat.setText("");
        tfTensi.setText("");
        tfAlergi.setText("");
        tfRiwayat.setText("");
        tfDiagnosis.setText("");
        taCatatan.setText("");
        tfAturan.setText("");
        itemResep.clear();
        muatResep();
    }

    private void bersihkanDetail() {
        kosongkanForm();
        setFormAktif(false);
        lbNama.setText("Pilih pasien");
        lbSub.setText("Pilih pasien dari antrean di kiri.");
        lbAlergi.setText("Alergi obat: -");
        renderAntrean();
    }

    @Override public void refresh() {
        antreanSaatIni = service.getAntreanDokter(dokter);
        int sel = cbObat.getSelectedIndex();
        cbObat.removeAllItems();
        service.getDaftarObat().forEach(cbObat::addItem);
        if (sel >= 0 && sel < cbObat.getItemCount()) cbObat.setSelectedIndex(sel);
        if (aktif != null) {
            boolean masih = false;
            for (Kunjungan k : antreanSaatIni)
                if (k.getNomorAntrean().equals(aktif.getNomorAntrean())) { aktif = k; masih = true; break; }
            if (!masih) { aktif = null; bersihkanDetail(); }
        }
        renderAntrean();
        if (aktif == null) bersihkanDetail();
    }

    private static final class HapusRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean fokus, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, fokus, r, c);
            l.setText("Hapus");
            l.setFont(Tema.font(Font.BOLD, 12f));
            l.setForeground(Tema.UTAMA);
            l.setBackground(sel ? Tema.UTAMA_LEMBUT : Tema.TABEL);
            l.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            return l;
        }
    }
}
