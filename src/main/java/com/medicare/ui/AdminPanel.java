package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Admin: pendaftaran pasien, pilih BPJS/Reguler, poli, dokter, dan nomor antrean. */
public class AdminPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("dd MMM HH.mm", new Locale("id", "ID"));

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
            "Tanggal", "No. Antrean", "No. RM", "Nama", "Alamat", "Jenis", "Poli", "Dokter", "Keluhan", "Status");
    private final JTable table = UiUtil.table(model);
    private final JTextField tfCari = UiUtil.kolomCari(26, "Cari nama pasien");
    private final JLabel lbStatistik = UiUtil.label("", 12f, Font.PLAIN, Tema.REDUP);
    private javax.swing.Timer timerOtomatis;
    private String penandaTerakhir;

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
        UiUtil.lebar(table, 120, 100, 85, 125, 140, 70, 85, 95, 120, 160);
        for (JComponent f : new JComponent[]{tfNama, tfAlamat, tfHp, tfNik, tfKeluhan, tfBpjs, cbPoli, cbDokter})
            f.setPreferredSize(new Dimension(280, Tema.TINGGI_KONTROL));
        refresh();
        mulaiPembaruanOtomatis();
    }

    /**
     * Memeriksa database tiap beberapa detik. Bila ada kunjungan baru (mis. dari pendaftaran web),
     * data dimuat ulang dan tabel diperbarui tanpa menekan tombol. Tombol "Muat Ulang" di header tetap ada.
     * Form pendaftaran yang sedang diisi tidak disentuh.
     */
    private void mulaiPembaruanOtomatis() {
        penandaTerakhir = service.penandaPerubahanKunjungan();
        timerOtomatis = new javax.swing.Timer(5000, e -> {
            if (!isDisplayable()) { timerOtomatis.stop(); return; }   // jendela sudah ditutup / logout
            if (!isShowing()) return;                                  // tab lain sedang dibuka
            String penanda = service.penandaPerubahanKunjungan();
            if (penanda == null || penanda.equals(penandaTerakhir)) return;
            if (service.muatUlang()) {
                penandaTerakhir = penanda;
                muatDokter();
                muatTabel();
            }
        });
        timerOtomatis.start();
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

        JPanel top = new JPanel(new BorderLayout(10, 6));
        top.setOpaque(false);
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        kanan.setOpaque(false);
        tfCari.setPreferredSize(new Dimension(260, Tema.TINGGI_KONTROL));
        JButton semua = Tema.sekunder(new JButton("Reset"));
        semua.setToolTipText("Kosongkan pencarian dan tampilkan semua pendaftaran");
        semua.addActionListener(e -> { tfCari.setText(""); refresh(); });
        kanan.add(tfCari);
        kanan.add(semua);
        JPanel pencarian = new JPanel(new BorderLayout(10, 0));
        pencarian.setOpaque(false);
        pencarian.add(kanan, BorderLayout.CENTER);
        top.add(pencarian, BorderLayout.CENTER);
        top.add(lbStatistik, BorderLayout.SOUTH);
        isi.add(top, BorderLayout.NORTH);

        // Live Search memakai DocumentListener -> service -> DAO (LIKE).
        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            private void liveSearch() { tampil(cariNama(tfCari.getText().trim())); }
        });

        isi.add(UiUtil.gulirTabel(table), BorderLayout.CENTER);
        isi.add(UiUtil.redup("Pendaftaran pasien (termasuk dari web) masuk otomatis dan diperiksa tiap 5 detik.", 12f),
                BorderLayout.SOUTH);

        PanelKaca kartu = UiUtil.kartu("Data Pendaftaran & Antrean", isi);
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        return kartu;
    }

    /** Hanya dokter yang bertugas hari ini (dokter berhalangan tidak tampil, dokter pengganti tampil). */
    private void muatDokter() {
        Dokter dipilih = (Dokter) cbDokter.getSelectedItem();
        cbDokter.removeAllItems();
        Poli poli = (Poli) cbPoli.getSelectedItem();
        if (poli != null) service.getDokterBertugas(poli).forEach(cbDokter::addItem);
        if (dipilih != null) {
            // Setelah data dimuat ulang objek Dokter berganti, jadi cocokkan lewat NIK.
            for (int i = 0; i < cbDokter.getItemCount(); i++) {
                if (Objects.equals(cbDokter.getItemAt(i).getNik(), dipilih.getNik())) {
                    cbDokter.setSelectedIndex(i);
                    break;
                }
            }
        }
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
        muatTabel();
    }

    /** Mencari kunjungan hanya berdasarkan nama pasien (tidak membedakan huruf besar/kecil). */
    private List<Kunjungan> cariNama(String kata) {
        String dicari = kata.toLowerCase();
        return service.cari(kata).stream()
                .filter(k -> k.getPasien().getNama().toLowerCase().contains(dicari))
                .toList();
    }

    /** Memuat tabel (mengikuti kata pencarian yang sedang diketik) dan ringkasan statistik. */
    private void muatTabel() {
        String kata = tfCari.getText().trim();
        tampil(kata.isEmpty() ? service.getDaftarKunjungan() : cariNama(kata));
        StatistikKlinik statistik = service.getStatistikKlinik();
        lbStatistik.setText("Kunjungan BPJS: " + statistik.kunjunganBpjs()
                + "   |   Reguler: " + statistik.kunjunganReguler()
                + "   |   Pendapatan Reguler: " + KlinikService.rupiah(statistik.pendapatanReguler()));
    }

    private void tampil(List<Kunjungan> data) {
        List<Object[]> baris = new ArrayList<>();
        for (Kunjungan k : data) {
            Pasien p = k.getPasien();
            String alamat = p.getAlamat() == null || p.getAlamat().isBlank() ? "-" : p.getAlamat();
            baris.add(new Object[]{k.getWaktuDaftar().format(TANGGAL),
                    k.getNomorAntrean(), p.getNoRekamMedis(), p.getNama(), alamat,
                    p.getJenisPasien(), k.getPoli(), k.getDokterPelayan().getNama(), p.getKeluhan(), k.getStatus()});
        }
        if (samaDenganTabel(baris)) return;   // tidak ada perubahan: jangan menyegarkan (hindari kedip)

        int terpilih = table.getSelectedRow();
        Object nomorTerpilih = terpilih < 0 ? null : model.getValueAt(table.convertRowIndexToModel(terpilih), 1);
        model.setRowCount(0);
        for (Object[] b : baris) model.addRow(b);
        if (nomorTerpilih != null) {
            for (int i = 0; i < model.getRowCount(); i++) {
                if (nomorTerpilih.equals(model.getValueAt(i, 1))) {
                    int v = table.convertRowIndexToView(i);
                    table.setRowSelectionInterval(v, v);
                    break;
                }
            }
        }
    }

    private boolean samaDenganTabel(List<Object[]> baris) {
        if (baris.size() != model.getRowCount()) return false;
        for (int r = 0; r < baris.size(); r++) {
            for (int c = 0; c < model.getColumnCount(); c++) {
                if (!Objects.equals(String.valueOf(model.getValueAt(r, c)), String.valueOf(baris.get(r)[c]))) return false;
            }
        }
        return true;
    }
}
