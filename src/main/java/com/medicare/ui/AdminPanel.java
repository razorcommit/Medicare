package com.medicare.ui;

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
    private final JTextField tfBpjs = new JTextField(18);
    private final JComboBox<Poli> cbPoli = new JComboBox<>(Poli.values());
    private final JComboBox<Dokter> cbDokter = new JComboBox<>();

    private final DefaultTableModel model = UiUtil.model(
            "No. Antrean", "No. RM", "Nama", "Jenis", "Poli", "Dokter", "Keluhan", "Status");
    private final JTable table = UiUtil.table(model);
    private final JTextField tfCari = new JTextField(15);

    public AdminPanel(KlinikService service) {
        super(new BorderLayout(10, 10));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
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
        UiUtil.lebar(table, 116, 88, 130, 74, 98, 84, 130, 192);
        for (JComponent f : new JComponent[]{tfNama, tfAlamat, tfHp, tfNik, tfKeluhan, tfBpjs, cbPoli, cbDokter})
            f.setPreferredSize(new Dimension(290, Tema.TINGGI_KONTROL));
        refresh();
    }

    private JComponent buildForm() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(Tema.kartu("Pendaftaran Pasien"));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;

        ButtonGroup bg = new ButtonGroup();
        bg.add(rbReguler);
        bg.add(rbBpjs);
        rbReguler.addActionListener(e -> toggleBpjs());
        rbBpjs.addActionListener(e -> toggleBpjs());
        JPanel jenis = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        jenis.add(rbReguler);
        jenis.add(rbBpjs);

        int r = 0;
        addRow(p, g, r++, "Nama:", tfNama);
        addRow(p, g, r++, "Alamat:", tfAlamat);
        addRow(p, g, r++, "No. HP:", tfHp);
        addRow(p, g, r++, "NIK:", tfNik);
        addRow(p, g, r++, "Keluhan:", tfKeluhan);
        addRow(p, g, r++, "Jenis Pembayaran:", jenis);
        g.gridx = 0; g.gridy = r; g.gridwidth = 1; p.add(lbBpjs, g);
        g.gridx = 1; p.add(tfBpjs, g);
        r++;
        addRow(p, g, r++, "Poli:", cbPoli);
        addRow(p, g, r++, "Dokter & Jadwal:", cbDokter);

        JButton btn = new JButton("Simpan Pendaftaran");
        btn.addActionListener(e -> daftar());
        g.gridx = 0; g.gridy = r; g.gridwidth = 2; g.fill = GridBagConstraints.HORIZONTAL;
        p.add(btn, g);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(p, BorderLayout.NORTH);
        return wrap;
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, String label, JComponent c) {
        g.gridx = 0; g.gridy = row; g.gridwidth = 1; g.fill = GridBagConstraints.NONE;
        p.add(new JLabel(label), g);
        g.gridx = 1;
        p.add(c, g);
    }

    private JComponent buildTable() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(Tema.kartu("Data Pendaftaran & Antrean"));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Live Search (nama / No. RM / antrean):"));
        top.add(tfCari);
        JButton semua = new JButton("Reset / Semua");
        Tema.sekunder(semua);

        // Fitur Live Search menggunakan DocumentListener (otomatis query SQL LIKE via Service -> DAO)
        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            private void liveSearch() {
                tampil(service.cari(tfCari.getText().trim()));
            }
        });

        semua.addActionListener(e -> { tfCari.setText(""); refresh(); });
        top.add(semua);
        p.add(top, BorderLayout.NORTH);
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        return p;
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
        lbBpjs.setVisible(bpjs);
        tfBpjs.setVisible(bpjs);
        if (!bpjs) tfBpjs.setText("");
    }

    private void daftar() {
        String nama = tfNama.getText().trim();
        String nik = tfNik.getText().trim();
        String keluhan = tfKeluhan.getText().trim();
        boolean bpjs = rbBpjs.isSelected();
        String noBpjs = tfBpjs.getText().trim();

        if (nama.isEmpty() || nik.isEmpty() || keluhan.isEmpty() || tfAlamat.getText().trim().isEmpty()) {
            UiUtil.warn(this, "Nama, alamat, NIK, dan keluhan wajib diisi.");
            return;
        }
        if (!nik.matches("\\d{16}")) { UiUtil.warn(this, "NIK harus 16 digit angka."); return; }
        String hp = tfHp.getText().trim();
        if (!hp.isEmpty() && !hp.matches("\\d{8,15}")) { UiUtil.warn(this, "No. HP harus 8-15 digit angka."); return; }
        if (bpjs && !noBpjs.matches("\\d{13}")) { UiUtil.warn(this, "Nomor BPJS harus 13 digit angka."); return; }
        Dokter dokter = (Dokter) cbDokter.getSelectedItem();
        if (dokter == null) { UiUtil.warn(this, "Tidak ada dokter yang bertugas di poli ini hari ini."); return; }

        Kunjungan k;
        try {
            k = service.daftarPasien(nama, nik, hp, tfAlamat.getText().trim(), keluhan, bpjs, noBpjs,
                    (Poli) cbPoli.getSelectedItem(), dokter);
        } catch (IllegalArgumentException ex) {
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
        muatDokter(); // jadwal/penggantian dokter bisa berubah dari tab lain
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
