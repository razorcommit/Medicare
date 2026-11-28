package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Dokter: lihat antrean, panggil pasien, input hasil pemeriksaan, diagnosis, dan resep. */
public class DokterPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final Dokter dokter;

    private final DefaultTableModel antreanModel = UiUtil.model(
            "No. Antrean", "Poli", "No. RM", "Nama", "Jenis", "Keluhan", "Dipanggil");
    private final JTable antreanTable = UiUtil.table(antreanModel);
    private List<Kunjungan> antreanSaatIni = new ArrayList<>();
    private Kunjungan aktif; // pasien yang sedang diperiksa

    private final JLabel lbPasien = new JLabel("Belum ada pasien dipanggil.");
    private final JTextField tfTinggi = new JTextField(6);
    private final JTextField tfBerat = new JTextField(6);
    private final JTextField tfTensi = new JTextField(8);
    private final JTextField tfAlergi = new JTextField(20);
    private final JTextField tfRiwayat = new JTextField(20);
    private final JTextField tfDiagnosis = new JTextField(20);

    private final JComboBox<Obat> cbObat = new JComboBox<>();
    private final JSpinner spJumlah = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTextField tfAturan = new JTextField(14);
    private final DefaultTableModel resepModel = UiUtil.model("Obat", "Jumlah", "Aturan Pakai", "Subtotal");
    private final JTable resepTable = UiUtil.table(resepModel);
    private final List<ItemResep> itemResep = new ArrayList<>();

    private final JButton btnSimpan = new JButton("Simpan Pemeriksaan & Resep");
    private final JPanel formPanel = new JPanel(new BorderLayout(8, 8));
    private final JPanel antreanPanel = new JPanel(new BorderLayout(5, 5));

    public DokterPanel(KlinikService service, Dokter dokter) {
        super(new BorderLayout(8, 8));
        this.service = service;
        this.dokter = dokter;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = antreanPanel;
        top.add(new JScrollPane(antreanTable), BorderLayout.CENTER);
        JButton btnPanggil = new JButton("Panggil Pasien");
        btnPanggil.addActionListener(e -> panggil());
        JButton btnMuat = new JButton("Muat Ulang");
        Tema.sekunder(btnMuat);
        btnMuat.addActionListener(e -> refresh());
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bt.add(btnPanggil);
        bt.add(btnMuat);
        top.add(bt, BorderLayout.SOUTH);
        top.setPreferredSize(new Dimension(100, 215));

        formPanel.setBorder(Tema.kartu("Hasil Pemeriksaan"));
        formPanel.add(lbPasien, BorderLayout.NORTH);
        formPanel.add(buildForm(), BorderLayout.CENTER);
        btnSimpan.addActionListener(e -> simpan());
        JPanel bs = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bs.add(btnSimpan);
        formPanel.add(bs, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(formPanel, BorderLayout.CENTER);

        service.getDaftarObat().forEach(cbObat::addItem);
        setFormAktif(false);
        refresh();
    }

    private JComponent buildForm() {
        // kolom kiri: pemeriksaan fisik dan diagnosis
        JPanel kiri = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 0, 4, 12);
        g.anchor = GridBagConstraints.WEST;
        for (JComponent f : new JComponent[]{tfTinggi, tfBerat, tfTensi}) f.setPreferredSize(new Dimension(150, Tema.TINGGI_KONTROL));
        for (JComponent f : new JComponent[]{tfAlergi, tfRiwayat, tfDiagnosis}) f.setPreferredSize(new Dimension(290, Tema.TINGGI_KONTROL));
        int r = 0;
        row(kiri, g, r++, "Tinggi badan (cm):", tfTinggi);
        row(kiri, g, r++, "Berat badan (kg):", tfBerat);
        row(kiri, g, r++, "Tekanan darah (mmHg):", tfTensi);
        row(kiri, g, r++, "Alergi obat:", tfAlergi);
        row(kiri, g, r++, "Riwayat penyakit:", tfRiwayat);
        row(kiri, g, r++, "Diagnosis:", tfDiagnosis);
        JPanel kiriWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        kiriWrap.add(kiri);

        // kolom kanan: resep obat
        JPanel kanan = new JPanel(new GridBagLayout());
        GridBagConstraints k = new GridBagConstraints();
        k.insets = new Insets(0, 0, 8, 0);
        k.anchor = GridBagConstraints.WEST;
        k.gridx = 0; k.weightx = 1; k.fill = GridBagConstraints.HORIZONTAL;
        JLabel judul = new JLabel("Resep obat");
        judul.setFont(Tema.font(Font.BOLD, 13f));
        k.gridy = 0; kanan.add(judul, k);

        cbObat.setPreferredSize(new Dimension(300, Tema.TINGGI_KONTROL));
        tfAturan.setPreferredSize(new Dimension(220, Tema.TINGGI_KONTROL));
        JPanel baris1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        baris1.add(cbObat);
        baris1.add(new JLabel("Jumlah:"));
        baris1.add(spJumlah);
        JButton btnTambah = new JButton("Tambah");
        Tema.sekunder(btnTambah);
        JButton btnHapus = new JButton("Hapus");
        Tema.bahaya(btnHapus);
        btnTambah.addActionListener(e -> tambahObat());
        btnHapus.addActionListener(e -> hapusObat());
        JPanel baris2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        baris2.add(new JLabel("Aturan pakai:"));
        baris2.add(tfAturan);
        baris2.add(btnTambah);
        baris2.add(btnHapus);
        k.gridy = 1; kanan.add(baris1, k);
        k.gridy = 2; kanan.add(baris2, k);
        k.gridy = 3; k.fill = GridBagConstraints.BOTH; k.weighty = 1; k.insets = new Insets(0, 0, 0, 0);
        JScrollPane spResep = new JScrollPane(resepTable);
        spResep.setPreferredSize(new Dimension(300, 170));
        kanan.add(spResep, k);

        JPanel p = new JPanel(new GridLayout(1, 2, 28, 0));
        p.add(kiriWrap);
        p.add(kanan);
        return p;
    }

    private void row(JPanel p, GridBagConstraints g, int row, String label, JComponent c) {
        g.gridx = 0; g.gridy = row; g.gridwidth = 1; g.fill = GridBagConstraints.NONE; g.weightx = 0; g.weighty = 0;
        p.add(new JLabel(label), g);
        g.gridx = 1;
        p.add(c, g);
    }

    private void setFormAktif(boolean on) {
        for (Component c : new Component[]{tfTinggi, tfBerat, tfTensi, tfAlergi, tfRiwayat, tfDiagnosis,
                cbObat, spJumlah, tfAturan, btnSimpan, resepTable}) c.setEnabled(on);
    }

    private void panggil() {
        int row = antreanTable.getSelectedRow();
        if (row < 0) { UiUtil.warn(this, "Pilih pasien dari daftar antrean."); return; }
        Kunjungan k = antreanSaatIni.get(row);
        try {
            service.panggilPasien(k, dokter);
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
            refresh();
            return;
        }
        aktif = k;
        kosongkanForm();
        Pasien p = k.getPasien();
        lbPasien.setText("  Pasien: " + p.getNama() + " | " + p.getNoRekamMedis() + " | " + p.getJenisPasien()
                + " | Keluhan: " + p.getKeluhan());
        setFormAktif(true);
        refresh();
    }

    private void tambahObat() {
        Obat o = (Obat) cbObat.getSelectedItem();
        if (o == null) return;
        int jml = (Integer) spJumlah.getValue();
        String aturan = tfAturan.getText().trim();
        if (aturan.isEmpty()) { UiUtil.warn(this, "Isi aturan pakai (mis. 3x1 sesudah makan)."); return; }
        itemResep.add(new ItemResep(o, jml, aturan));
        muatResep();
        tfAturan.setText("");
    }

    private void hapusObat() {
        int row = resepTable.getSelectedRow();
        if (row < 0) { UiUtil.warn(this, "Pilih obat yang akan dihapus."); return; }
        itemResep.remove(row);
        muatResep();
    }

    private void muatResep() {
        resepModel.setRowCount(0);
        for (ItemResep i : itemResep)
            resepModel.addRow(new Object[]{i.getObat().getNama(), i.getJumlah() + " " + i.getObat().getSatuan(),
                    i.getAturanPakai(), KlinikService.rupiah(i.getSubtotal())});
    }

    private void simpan() {
        if (aktif == null) { UiUtil.warn(this, "Panggil pasien terlebih dahulu."); return; }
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
        String diagnosis = tfDiagnosis.getText().trim();
        if (diagnosis.isEmpty()) { UiUtil.warn(this, "Diagnosis wajib diisi."); return; }

        String alergi = tfAlergi.getText().trim().isEmpty() ? "-" : tfAlergi.getText().trim();
        String riwayat = tfRiwayat.getText().trim().isEmpty() ? "-" : tfRiwayat.getText().trim();
        Resep resep = new Resep();
        itemResep.forEach(resep::tambah);

        try {
            service.simpanPemeriksaan(aktif, new Pemeriksaan(tinggi, berat, tensi, alergi, riwayat, diagnosis, resep), dokter);
        } catch (IllegalStateException ex) {
            // mis. penugasan dokter diubah admin saat form terbuka
            UiUtil.warn(this, ex.getMessage());
            aktif = null;
            kosongkanForm();
            lbPasien.setText("Belum ada pasien dipanggil.");
            setFormAktif(false);
            refresh();
            return;
        }
        UiUtil.info(this, "Pemeriksaan tersimpan. Status: " + aktif.getStatus());
        aktif = null;
        kosongkanForm();
        lbPasien.setText("Belum ada pasien dipanggil.");
        setFormAktif(false);
        refresh();
    }

    private void kosongkanForm() {
        tfTinggi.setText(""); tfBerat.setText(""); tfTensi.setText("");
        tfAlergi.setText(""); tfRiwayat.setText(""); tfDiagnosis.setText(""); tfAturan.setText("");
        itemResep.clear();
        muatResep();
    }

    @Override public void refresh() {
        antreanSaatIni = service.getAntreanDokter(dokter);

        Set<Poli> polis = service.getPoliBertugas(dokter, LocalDate.now());
        String judul = polis.isEmpty()
                ? "Antrean - " + dokter.getNama() + " (tidak bertugas hari ini: " + service.getStatusHariIni(dokter) + ")"
                : "Antrean " + polis.stream().map(Poli::getLabel).collect(Collectors.joining(", "))
                  + " - " + dokter.getNama() + " (" + dokter.getJadwal() + ")";
        antreanPanel.setBorder(Tema.kartu(judul));

        antreanModel.setRowCount(0);
        for (Kunjungan k : antreanSaatIni) {
            Pasien p = k.getPasien();
            String dipanggil = !k.isDipanggil() ? "-"
                    : (k.getDokterPemeriksa() == dokter ? "Ya" : "Oleh " + k.getDokterPemeriksa().getNama());
            antreanModel.addRow(new Object[]{k.getNomorAntrean(), k.getPoli(), p.getNoRekamMedis(), p.getNama(),
                    p.getJenisPasien(), p.getKeluhan(), dipanggil});
        }
        // sinkron jika daftar obat/stok berubah
        int sel = cbObat.getSelectedIndex();
        cbObat.removeAllItems();
        service.getDaftarObat().forEach(cbObat::addItem);
        if (sel >= 0 && sel < cbObat.getItemCount()) cbObat.setSelectedIndex(sel);
    }
}
