package com.medicare.view;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Admin: pendaftaran pasien, pilih BPJS/Reguler, poli, dokter, dan nomor antrean. */
public class AdminPanel extends JPanel implements Refreshable {
    private final KlinikService service;

    private final JTextField tfNama = new JTextField(18);
    private final JTextField tfAlamat = new JTextField(18);
    private final JTextField tfHp = new JTextField(18);
    private final JTextField tfNik = new JTextField(18);
    private final JTextField tfKeluhan = new JTextField(18);
    private final JRadioButton rbReguler = new JRadioButton("Reguler", true);
    private final JRadioButton rbBpjs = new JRadioButton("BPJS");
    private final JLabel lbBpjs = new JLabel("No. BPJS:");
    private final JTextField tfBpjs = UiUtil.kolomCari(18, "Aktif jika memilih BPJS");
    private final JComboBox<Poli> cbPoli = new JComboBox<>(Poli.values());
    private final JComboBox<Dokter> cbDokter = new JComboBox<>();

    private final DefaultTableModel model = UiUtil.model(
            "No. Antrean", "No. RM", "Nama", "Jenis", "Poli", "Dokter", "Keluhan", "Status");
    private final JTable table = UiUtil.table(model);
    private final JTextField tfCari = UiUtil.kolomCari(26, "Cari nama, No. RM, atau antrean");

    // Kartu statistik BPJS vs Reguler (Langkah 3 peta jalan dosen).
    private final JLabel lbStatBpjs = new JLabel("0");
    private final JLabel lbStatReguler = new JLabel("0");
    private final JLabel lbStatPendapatan = new JLabel("Rp 0");

    public AdminPanel(KlinikService service) {
        super(new BorderLayout());
        this.service = service;
        setOpaque(false);
        add(buildForm(), BorderLayout.WEST);
        add(buildTable(), BorderLayout.CENTER);

        cbPoli.addActionListener(e -> muatDokter());
        cbDokter.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean sel, boolean focus) {
                String teks = value == null ? "" : value.toString();
                if (value instanceof Dokter d && cbPoli.getSelectedItem() != d.getPoli())
                    teks = d.getNama() + " (pengganti dari " + d.getPoli() + ") - " + d.getJadwal();
                return super.getListCellRendererComponent(list, teks, index, sel, focus);
            }
        });
        muatDokter();
        toggleBpjs();
        UiUtil.lebar(table, 104, 90, 130, 78, 96, 88, 128, 175);
        for (JComponent f : new JComponent[]{tfNama, tfAlamat, tfHp, tfNik, tfKeluhan, tfBpjs, cbPoli, cbDokter})
            f.setPreferredSize(new Dimension(280, Tema.TINGGI_KONTROL));
        refresh();
    }

    private JComponent buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;

        ButtonGroup bg = new ButtonGroup();
        bg.add(rbReguler);
        bg.add(rbBpjs);
        rbReguler.addActionListener(e -> toggleBpjs());
        rbBpjs.addActionListener(e -> toggleBpjs());
        JPanel jenis = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        jenis.setOpaque(false);
        jenis.add(rbReguler);
        jenis.add(rbBpjs);

        int r = 0;
        UiUtil.barisForm(form, g, r++, "Nama:", tfNama, 280);
        UiUtil.barisForm(form, g, r++, "Alamat:", tfAlamat, 280);
        UiUtil.barisForm(form, g, r++, "No. HP:", tfHp, 280);
        UiUtil.barisForm(form, g, r++, "NIK:", tfNik, 280);
        UiUtil.barisForm(form, g, r++, "Keluhan:", tfKeluhan, 280);
        UiUtil.barisForm(form, g, r++, "Jenis Pembayaran:", jenis, 280);
        g.gridx = 0; g.gridy = r; g.gridwidth = 1; g.weightx = 0; g.weighty = 0;
        g.fill = GridBagConstraints.NONE; g.insets = new Insets(0, 0, 14, 14);
        form.add(lbBpjs, g);
        g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL; g.insets = new Insets(0, 0, 14, 0);
        form.add(tfBpjs, g);
        r++;
        UiUtil.barisForm(form, g, r++, "Poli:", cbPoli, 280);
        UiUtil.barisForm(form, g, r++, "Dokter & Jadwal:", cbDokter, 280);

        JButton btn = new JButton("Simpan Pendaftaran");
        btn.addActionListener(e -> daftar());
        g.gridx = 0; g.gridy = r; g.gridwidth = 2; g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1; g.weighty = 0; g.insets = new Insets(10, 0, 0, 0);
        form.add(btn, g);
        g.gridy = r + 1; g.weighty = 1; g.fill = GridBagConstraints.BOTH; g.insets = new Insets(0, 0, 0, 0);
        form.add(Box.createGlue(), g);

        PanelKaca kartu = UiUtil.kartu("Pendaftaran Pasien", form);
        kartu.setPreferredSize(new Dimension(408, 600));
        return kartu;
    }

    private JComponent buildTable() {
        JPanel isi = new JPanel(new BorderLayout(0, 12));
        isi.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JLabel cari = UiUtil.label("Live Search (nama / No. RM / antrean):", 13f, Font.PLAIN, Tema.REDUP);
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        kanan.setOpaque(false);
        tfCari.setPreferredSize(new Dimension(260, Tema.TINGGI_KONTROL));
        JButton semua = Tema.sekunder(new JButton("Reset / Semua"));
        semua.addActionListener(e -> { tfCari.setText(""); refresh(); });
        kanan.add(tfCari);
        kanan.add(semua);
        top.add(cari, BorderLayout.WEST);
        top.add(kanan, BorderLayout.CENTER);

        JPanel atas = new JPanel(new BorderLayout(0, 12));
        atas.setOpaque(false);
        atas.add(barStatistik(), BorderLayout.NORTH);
        atas.add(top, BorderLayout.CENTER);
        isi.add(atas, BorderLayout.NORTH);

        // Live Search memakai DocumentListener -> service -> DAO (LIKE).
        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            private void liveSearch() { tampil(service.cari(tfCari.getText().trim())); }
        });

        isi.add(UiUtil.gulirTabel(table), BorderLayout.CENTER);
        isi.add(UiUtil.redup("Pendaftaran pasien yang masuk akan tampil di sini secara otomatis.", 12f),
                BorderLayout.SOUTH);

        PanelKaca kartu = UiUtil.kartu("Data Pendaftaran & Antrean", isi);
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        return kartu;
    }

    /** Bar 3 kartu statistik: kunjungan BPJS, kunjungan Reguler, dan pendapatan Reguler. */
    private JComponent barStatistik() {
        JPanel bar = new JPanel(new GridLayout(1, 3, 12, 0));
        bar.setOpaque(false);
        bar.add(kartuStatistik("Kunjungan BPJS", lbStatBpjs));
        bar.add(kartuStatistik("Kunjungan Reguler", lbStatReguler));
        bar.add(kartuStatistik("Pendapatan Reguler", lbStatPendapatan));
        return bar;
    }

    private JComponent kartuStatistik(String judul, JLabel nilai) {
        JPanel kartu = new JPanel(new BorderLayout(0, 2));
        kartu.setOpaque(false);
        kartu.setBackground(Tema.ISI_KARTU);
        kartu.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        kartu.add(UiUtil.label(judul, 12f, Font.PLAIN, Tema.REDUP), BorderLayout.NORTH);
        nilai.setFont(Tema.font(Font.BOLD, 20f));
        nilai.setForeground(Tema.TEKS);
        kartu.add(nilai, BorderLayout.CENTER);
        return kartu;
    }

    /** Isi kartu statistik dari agregasi SQL COUNT & SUM (TransaksiDAO). */
    private void muatStatistik() {
        try {
            StatistikJenisPasien s = service.getStatistikJenisPasien();
            lbStatBpjs.setText(String.valueOf(s.getJumlahBpjs()));
            lbStatReguler.setText(String.valueOf(s.getJumlahReguler()));
            lbStatPendapatan.setText(KlinikService.rupiah(s.getTotalPendapatanReguler()));
        } catch (RuntimeException e) {
            lbStatBpjs.setText("-");
            lbStatReguler.setText("-");
            lbStatPendapatan.setText("-");
        }
    }

    /** Hanya dokter yang bertugas hari ini (dokter berhalangan tidak tampil, dokter pengganti tampil). */
    private void muatDokter() {
        Object dipilih = cbDokter.getSelectedItem();
        cbDokter.removeAllItems();
        Poli poli = (Poli) cbPoli.getSelectedItem();
        if (poli != null) service.getDokterBertugas(poli).forEach(cbDokter::addItem);
        if (dipilih != null) cbDokter.setSelectedItem(dipilih);
    }

    private void toggleBpjs() {
        boolean bpjs = rbBpjs.isSelected();
        lbBpjs.setForeground(bpjs ? Tema.REDUP : new Color(0x9AA9C2));
        tfBpjs.setEnabled(bpjs);
        if (!bpjs) tfBpjs.setText("");
        tfBpjs.repaint();
    }

    private void daftar() {
        String nama = tfNama.getText().trim();
        String nik = tfNik.getText().trim();
        String keluhan = tfKeluhan.getText().trim();
        boolean bpjs = rbBpjs.isSelected();
        String noBpjs = tfBpjs.getText().trim();
        String hp = tfHp.getText().trim();
        Dokter dokter = (Dokter) cbDokter.getSelectedItem();
        if (dokter == null) { UiUtil.warn(this, "Tidak ada dokter yang bertugas di poli ini hari ini."); return; }

        Kunjungan k;
        try {
            k = service.daftarPasien(nama, nik, hp, tfAlamat.getText().trim(), keluhan, bpjs, noBpjs,
                    (Poli) cbPoli.getSelectedItem(), dokter);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
            muatDokter();
            return;
        }
        refresh();
        UiUtil.info(this, "Pendaftaran berhasil.\nNo. Rekam Medis: " + k.getPasien().getNoRekamMedis()
                + "\nNo. Antrean: " + k.getNomorAntrean()
                + "\nPoli: " + k.getPoli() + "\nDokter: " + dokter.getNama()
                + "\nJenis: " + k.getPasien().getJenisPasien());
        tfNama.setText(""); tfAlamat.setText(""); tfHp.setText(""); tfNik.setText("");
        tfKeluhan.setText(""); tfBpjs.setText("");
    }

    @Override public void refresh() {
        muatDokter();
        muatStatistik();
        tampil(service.getDaftarKunjungan());
    }

    private void tampil(List<Kunjungan> data) {
        model.setRowCount(0);
        for (Kunjungan k : data) {
            Pasien p = k.getPasien();
            model.addRow(new Object[]{k.getNomorAntrean(), p.getNoRekamMedis(), p.getNama(),
                    p.getJenisPasien(), k.getPoli(), k.getDokterPelayan().getNama(), p.getKeluhan(), k.getStatus()});
        }
    }
}
