package com.medicare.view;

import com.medicare.model.Obat;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Apoteker: persediaan obat. Tabel di kiri untuk mencari & memilih obat,
 * form "Data Obat" di kanan untuk mengubah data atau menambah stok.
 */
public class StokObatPanel extends JPanel implements Refreshable {
    private static final String[] SATUAN = {
            "tablet", "kapsul", "botol", "tube", "sachet", "ampul", "strip", "box"
    };

    private final KlinikService service;
    private final DefaultTableModel model = UiUtil.model(
            "Nama obat", "Satuan", "Stok", "Batas minimal", "Harga", "Status");
    private final JTable table = UiUtil.table(model);
    private final PeringatanStok peringatan = new PeringatanStok();

    private final JTextField tfCari = UiUtil.kolomCari(18, "Cari nama obat");
    private final JTextField tfNama = new JTextField(20);
    private final JComboBox<String> cbSatuan = new JComboBox<>(SATUAN);
    private final JTextField tfTambahStok = UiUtil.kolomCari(18, "Jumlah masuk");
    private final JTextField tfBatas = new JTextField(20);
    private final JTextField tfHarga = new JTextField(20);

    private final JLabel lblInfoTabel = new JLabel();
    private final JLabel lblMode = new JLabel();
    private final JButton btnSimpan = new JButton("Simpan Stok");
    private final JButton btnBaru = Tema.sekunder(new JButton("Obat Baru"));
    private final JButton btnHapus = Tema.bahaya(new JButton("Hapus Obat"));

    private List<Obat> tampil = new ArrayList<>();
    private Obat dipilih;
    private boolean memuat;

    public StokObatPanel(KlinikService service) {
        super(new BorderLayout(0, 14));
        this.service = service;
        setOpaque(false);

        add(peringatan, BorderLayout.NORTH);
        add(buatIsi(), BorderLayout.CENTER);

        pasangAksi();
        modeBaru();
        refresh();
    }

    // ---------- Susunan tampilan ----------
    private JPanel buatIsi() {
        JPanel kolom = new JPanel(new GridBagLayout());
        kolom.setOpaque(false);

        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;

        g.gridx = 0;
        g.weightx = 0.66;
        g.insets = new Insets(0, 0, 0, 16);
        kolom.add(buatKartuTabel(), g);

        g.gridx = 1;
        g.weightx = 0.34;
        g.insets = new Insets(0, 0, 0, 0);
        kolom.add(buatKartuForm(), g);
        return kolom;
    }

    private JPanel buatKartuTabel() {
        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 14));
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));

        JLabel judul = new JLabel("Stok Obat");
        judul.setFont(Tema.font(Font.BOLD, 20f));
        judul.setForeground(Tema.TEKS);

        tfCari.setPreferredSize(new Dimension(250, Tema.TINGGI_KONTROL));
        tfCari.setToolTipText("Ketik nama obat untuk menyaring tabel");

        JPanel kepala = new JPanel(new BorderLayout(14, 0));
        kepala.setOpaque(false);
        kepala.add(judul, BorderLayout.WEST);
        kepala.add(tfCari, BorderLayout.EAST);
        kartu.add(kepala, BorderLayout.NORTH);

        table.setRowHeight(33);
        UiUtil.lebar(table, 240, 90, 70, 120, 110, 100);
        UiUtil.kanan(table, 2, 3, 4);
        table.getTableHeader().setDefaultRenderer(new HeaderStok());
        table.getColumnModel().getColumn(5).setCellRenderer(new LencanaStok());

        JScrollPane gulir = new JScrollPane(table);
        gulir.setBorder(BorderFactory.createEmptyBorder());
        gulir.getViewport().setBackground(Tema.TABEL);
        // Batasi tinggi awal agar seluruh kartu (termasuk tombol form) muat di jendela;
        // tabel tetap bisa digulir sendiri bila obatnya banyak.
        gulir.setPreferredSize(new Dimension(400, 240));
        kartu.add(gulir, BorderLayout.CENTER);

        lblInfoTabel.setFont(Tema.font(Font.PLAIN, 12f));
        lblInfoTabel.setForeground(Tema.REDUP);
        btnHapus.setToolTipText("Hapus obat yang dipilih dari persediaan");

        JPanel kaki = new JPanel(new BorderLayout(12, 0));
        kaki.setOpaque(false);
        kaki.add(lblInfoTabel, BorderLayout.WEST);
        JPanel kananKaki = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        kananKaki.setOpaque(false);
        kananKaki.add(btnHapus);
        kaki.add(kananKaki, BorderLayout.EAST);
        kartu.add(kaki, BorderLayout.SOUTH);
        return kartu;
    }

    private JPanel buatKartuForm() {
        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 14));
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));

        JLabel judul = new JLabel("Data Obat");
        judul.setFont(Tema.font(Font.BOLD, 20f));
        judul.setForeground(Tema.TEKS);
        lblMode.setFont(Tema.font(Font.PLAIN, 11.5f));
        lblMode.setForeground(Tema.REDUP);

        JPanel kepala = new JPanel(new BorderLayout(0, 4));
        kepala.setOpaque(false);
        kepala.add(judul, BorderLayout.NORTH);
        kepala.add(lblMode, BorderLayout.SOUTH);
        kartu.add(kepala, BorderLayout.NORTH);

        cbSatuan.setEditable(true);
        kartu.add(buatForm(), BorderLayout.CENTER);
        return kartu;
    }

    private JPanel buatForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);

        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        int r = 0;
        baris(form, g, r++, "Nama obat:", tfNama);
        baris(form, g, r++, "Satuan:", cbSatuan);
        baris(form, g, r++, "Tambah stok:", tfTambahStok);
        baris(form, g, r++, "Batas minimal:", tfBatas);
        baris(form, g, r++, "Harga:", tfHarga);

        JPanel tombol = new JPanel(new GridLayout(1, 2, 10, 0));
        tombol.setOpaque(false);
        tombol.add(btnSimpan);
        tombol.add(btnBaru);
        g.gridx = 0;
        g.gridy = r++;
        g.gridwidth = 2;
        g.weightx = 1;
        g.weighty = 0;
        g.insets = new Insets(6, 0, 0, 0);
        g.fill = GridBagConstraints.HORIZONTAL;
        form.add(tombol, g);

        // Dorong isian ke atas bila kartu lebih tinggi dari form.
        g.gridy = r;
        g.gridwidth = 1;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        form.add(Box.createGlue(), g);
        return form;
    }

    private static void baris(JPanel form, GridBagConstraints g, int baris, String label, JComponent isian) {
        g.gridy = baris;
        g.gridwidth = 1;
        g.weightx = 0;
        g.weighty = 0;
        g.insets = new Insets(0, 0, 14, 14);
        JLabel l = new JLabel(label);
        l.setFont(Tema.font(Font.PLAIN, 13f));
        l.setForeground(Tema.REDUP);
        form.add(l, g);

        g.gridx = 1;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 14, 0);
        isian.setPreferredSize(new Dimension(180, Tema.TINGGI_KONTROL));
        form.add(isian, g);
        g.gridx = 0;
    }

    // ---------- Aksi ----------
    private void pasangAksi() {
        tfCari.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { tampilkanTabel(); }
            @Override public void removeUpdate(DocumentEvent e) { tampilkanTabel(); }
            @Override public void changedUpdate(DocumentEvent e) { tampilkanTabel(); }
        });

        table.getSelectionModel().addListSelectionListener(e -> {
            if (memuat || e.getValueIsAdjusting()) return;
            int row = table.getSelectedRow();
            if (row >= 0 && row < tampil.size()) isiForm(tampil.get(row));
        });

        btnSimpan.addActionListener(e -> simpan());
        btnBaru.addActionListener(e -> { modeBaru(); refresh(); });
        btnHapus.addActionListener(e -> hapus());
    }

    private void isiForm(Obat o) {
        dipilih = o;
        tfNama.setText(o.getNama());
        cbSatuan.setSelectedItem(o.getSatuan());
        tfTambahStok.setText("");
        tfBatas.setText(String.valueOf(o.getBatasMinimal()));
        tfHarga.setText(angka(o.getHarga()));
        lblMode.setText("Mengubah " + o.getKode() + " • stok " + o.getStok() + " " + o.getSatuan());
        btnHapus.setEnabled(true);
    }

    private void modeBaru() {
        dipilih = null;
        memuat = true;
        table.clearSelection();
        memuat = false;
        tfNama.setText("");
        cbSatuan.setSelectedItem("tablet");
        tfTambahStok.setText("");
        tfBatas.setText(String.valueOf(Obat.BATAS_MENIPIS));
        tfHarga.setText("");
        lblMode.setText("Obat baru • isi data lalu klik Simpan Stok");
        btnHapus.setEnabled(false);
        tfNama.requestFocusInWindow();
    }

    private void simpan() {
        String nama = tfNama.getText();
        Object isiSatuan = cbSatuan.getEditor().getItem();
        String satuan = isiSatuan == null ? "" : isiSatuan.toString().trim();
        if (satuan.isEmpty() && cbSatuan.getSelectedItem() != null) {
            satuan = cbSatuan.getSelectedItem().toString().trim();
        }
        int batas;
        int tambah;
        double harga;
        try {
            batas = bulat(tfBatas.getText(), "Batas minimal harus berupa angka bulat, mis. 20.");
            tambah = tfTambahStok.getText().trim().isEmpty()
                    ? 0 : bulat(tfTambahStok.getText(), "Tambah stok harus berupa angka bulat.");
            harga = harga(tfHarga.getText());
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
            return;
        }

        try {
            if (dipilih == null) {
                Obat baru = service.tambahObatBaru(nama, satuan, harga, tambah, batas);
                UiUtil.info(this, baru.getNama() + " ditambahkan dengan kode " + baru.getKode() + ".");
                segarkanDanPilih(baru);
            } else {
                Obat o = dipilih;
                service.ubahObat(o, nama, satuan, harga, batas);
                if (tambah > 0) service.tambahStok(o, tambah);
                String pesan = "Data " + o.getNama() + " berhasil disimpan."
                        + (tambah > 0 ? "\nStok sekarang " + o.getStok() + " " + o.getSatuan() + "." : "");
                UiUtil.info(this, pesan);
                segarkanDanPilih(o);
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
    }

    private void segarkanDanPilih(Obat o) {
        dipilih = o;
        refresh();
        if (dipilih != null) isiForm(dipilih);
    }

    private void hapus() {
        if (dipilih == null) { UiUtil.warn(this, "Pilih obat yang akan dihapus."); return; }
        Obat o = dipilih;
        int ok = JOptionPane.showConfirmDialog(this,
                "Hapus \"" + o.getNama() + "\" (" + o.getKode() + ") dari daftar obat?\n"
                        + "Sisa stok " + o.getStok() + " " + o.getSatuan() + " ikut terhapus. "
                        + "Riwayat resep dan transaksi yang lama tidak berubah.",
                "Konfirmasi Hapus Obat", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            service.hapusObat(o);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
            return;
        }
        modeBaru();
        refresh();
        UiUtil.info(this, o.getNama() + " telah dihapus dari persediaan.");
    }

    // ---------- Tabel ----------
    private void tampilkanTabel() {
        String kunci = tfCari.getText() == null ? "" : tfCari.getText().trim().toLowerCase();
        List<Obat> hasil = new ArrayList<>();
        for (Obat o : service.getDaftarObat()) {
            if (kunci.isEmpty() || o.getNama().toLowerCase().contains(kunci) || o.getKode().toLowerCase().contains(kunci)) {
                hasil.add(o);
            }
        }
        tampil = hasil;

        memuat = true;
        model.setRowCount(0);
        for (Obat o : tampil) {
            model.addRow(new Object[]{o.getNama(), o.getSatuan(), o.getStok(), o.getBatasMinimal(),
                    KlinikService.rupiah(o.getHarga()), o.getStatusStok()});
        }
        if (dipilih != null) {
            int idx = tampil.indexOf(dipilih);
            if (idx >= 0) {
                table.setRowSelectionInterval(idx, idx);
                table.scrollRectToVisible(table.getCellRect(idx, 0, true));
            }
        }
        memuat = false;

        lblInfoTabel.setText(kunci.isEmpty()
                ? tampil.size() + " jenis obat dalam persediaan"
                : tampil.size() + " obat cocok dengan pencarian");
    }

    @Override public void refresh() {
        if (dipilih != null && !service.getDaftarObat().contains(dipilih)) dipilih = null;
        tampilkanTabel();
        peringatan.perbarui(service.getObatMenipis());
        if (dipilih == null) {
            btnHapus.setEnabled(false);
        } else {
            lblMode.setText("Mengubah " + dipilih.getKode() + " • stok " + dipilih.getStok() + " " + dipilih.getSatuan());
            btnHapus.setEnabled(true);
        }
    }

    // ---------- Bantuan angka ----------
    private static int bulat(String teks, String pesan) {
        try {
            return Integer.parseInt(teks.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(pesan);
        }
    }

    private static double harga(String teks) {
        String s = teks == null ? "" : teks.replaceAll("[^0-9.,]", "");
        if (s.isEmpty()) throw new IllegalArgumentException("Harga wajib diisi, mis. 1500.");
        if (s.contains(",")) s = s.replace(".", "").replace(",", ".");
        else s = s.replace(".", "");
        try {
            double v = Double.parseDouble(s);
            if (v <= 0) throw new IllegalArgumentException("Harga harus lebih dari 0.");
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Harga harus berupa angka, mis. 1500.");
        }
    }

    private static String angka(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    /** Judul kolom tampil apa adanya (tidak dihuruf-besarkan) agar "Batas minimal" tidak terpotong. */
    private static final class HeaderStok extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean fokus, int baris, int kolom) {
            super.getTableCellRendererComponent(t, v, false, false, baris, kolom);
            setText(v == null ? "" : v.toString());
            setFont(Tema.font(Font.BOLD, 12f));
            setForeground(Tema.REDUP);
            setBackground(new Color(0xE4EDFC));
            setOpaque(true);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.BORDER),
                    BorderFactory.createEmptyBorder(0, 12, 0, 12)));
            return this;
        }
    }

    /** Lencana status: Cukup bergaris, Menipis terisi biru, Habis terisi merah. */
    private static final class LencanaStok extends JPanel implements TableCellRenderer {
        private String status = "Cukup";
        private boolean terpilih;

        LencanaStok() { setOpaque(true); }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean fokus, int baris, int kolom) {
            status = String.valueOf(v);
            terpilih = sel;
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            g2.setColor(terpilih ? Tema.UTAMA_LEMBUT : Tema.TABEL);
            g2.fillRect(0, 0, getWidth(), getHeight());

            g2.setFont(Tema.font(Font.BOLD, 11.5f));
            FontMetrics fm = g2.getFontMetrics();
            int tinggi = 24, x = 12, y = (getHeight() - tinggi) / 2;
            int lebar = fm.stringWidth(status) + 24;
            RoundRectangle2D.Float pil = new RoundRectangle2D.Float(x + .5f, y + .5f, lebar - 1, tinggi - 1, tinggi, tinggi);

            boolean menipis = status.equals("Menipis");
            boolean habis = status.equals("Habis");
            if (menipis || habis) {
                g2.setColor(habis ? Tema.BAHAYA : Tema.UTAMA);
                g2.fill(pil);
                g2.setColor(Color.WHITE);
            } else {
                g2.setColor(Tema.SURFACE);
                g2.fill(pil);
                g2.setColor(Tema.UTAMA);
                g2.setStroke(new BasicStroke(1.4f));
                g2.draw(pil);
            }

            int ty = y + (tinggi - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(status, x + 12, ty);
            g2.dispose();
        }
    }
}
