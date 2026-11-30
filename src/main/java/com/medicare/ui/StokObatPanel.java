package com.medicare.ui;

import com.medicare.model.Obat;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public class StokObatPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final DefaultTableModel model = UiUtil.model("Kode", "Nama Obat", "Satuan", "Harga", "Stok", "Status");
    private final JTable table = UiUtil.table(model);
    private final PeringatanStok peringatan = new PeringatanStok();

    public StokObatPanel(KlinikService service) {
        super(new BorderLayout(8, 8));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel kartu = new JPanel(new BorderLayout());
        kartu.setBorder(Tema.kartu("Persediaan Obat"));
        kartu.add(new JScrollPane(table));
        add(peringatan, BorderLayout.NORTH);
        add(kartu, BorderLayout.CENTER);
        table.getColumnModel().getColumn(5).setCellRenderer(new StatusStok());
        JButton btn = new JButton("Tambah Stok");
        btn.addActionListener(e -> tambah());
        JButton btnBaru = Tema.sekunder(new JButton("Tambah Obat Baru..."));
        btnBaru.addActionListener(e -> tambahObatBaru());
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bt.add(btn);
        bt.add(btnBaru);
        JButton btnHapus = Tema.bahaya(new JButton("Hapus Obat"));
        btnHapus.addActionListener(e -> hapus());
        bt.add(btnHapus);
        add(bt, BorderLayout.SOUTH);
        refresh();
    }

    private void tambah() {
        int row = table.getSelectedRow();
        if (row < 0) { UiUtil.warn(this, "Pilih obat terlebih dahulu."); return; }
        Obat o = service.getDaftarObat().get(row);
        String in = JOptionPane.showInputDialog(this, "Tambah stok " + o.getNama() + " (jumlah):", "Tambah Stok",
                JOptionPane.QUESTION_MESSAGE);
        if (in == null) return;
        try {
            service.tambahStok(o, Integer.parseInt(in.trim()));
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, "Masukkan angka bulat lebih dari 0.");
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
        refresh();
    }

    /** Kolom Status: Aman (hijau), Menipis (kuning tua), Habis (merah). */
    private static final class StatusStok extends javax.swing.table.DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            super.getTableCellRendererComponent(t, v, sel, false, r, c);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            setFont(Tema.font(Font.BOLD, 12.5f));
            setBackground(sel ? Tema.UTAMA_LEMBUT : Tema.SURFACE);
            String s = String.valueOf(v);
            setForeground(s.equals("Habis") ? Tema.BAHAYA : s.equals("Menipis") ? new Color(0xB45309) : new Color(0x16A34A));
            setText(s.equals("Aman") ? "Aman" : s.equals("Habis") ? "● Habis" : "▲ Menipis");
            return this;
        }
    }

    private void hapus() {
        int row = table.getSelectedRow();
        if (row < 0) { UiUtil.warn(this, "Pilih obat yang akan dihapus."); return; }
        Obat o = service.getDaftarObat().get(row);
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
        refresh();
    }

    private void tambahObatBaru() {
        JTextField tfNama = new JTextField(20);
        JComboBox<String> cbSatuan = new JComboBox<>(new String[]{"tablet", "kapsul", "botol", "tube", "sachet", "ampul", "strip", "box"});
        cbSatuan.setEditable(true);
        JTextField tfHarga = new JTextField(20);
        JTextField tfStok = new JTextField("0", 20);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        baris(form, g, 0, "Nama obat:", tfNama);
        baris(form, g, 1, "Satuan:", cbSatuan);
        baris(form, g, 2, "Harga per satuan (Rp):", tfHarga);
        baris(form, g, 3, "Stok awal:", tfStok);

        while (true) {
            int ok = JOptionPane.showConfirmDialog(this, form, "Tambah Obat Baru",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) return;
            double harga;
            int stok;
            try {
                harga = Double.parseDouble(tfHarga.getText().trim().replace(".", "").replace(",", "."));
            } catch (NumberFormatException ex) {
                UiUtil.warn(this, "Harga harus berupa angka, mis. 1500."); continue;
            }
            try {
                stok = Integer.parseInt(tfStok.getText().trim());
            } catch (NumberFormatException ex) {
                UiUtil.warn(this, "Stok awal harus berupa angka bulat, mis. 100."); continue;
            }
            try {
                Obat o = service.tambahObatBaru(tfNama.getText(), String.valueOf(cbSatuan.getEditor().getItem()), harga, stok);
                refresh();
                int idx = service.getDaftarObat().indexOf(o);
                if (idx >= 0) { table.setRowSelectionInterval(idx, idx); table.scrollRectToVisible(table.getCellRect(idx, 0, true)); }
                UiUtil.info(this, o.getNama() + " ditambahkan dengan kode " + o.getKode() + ".");
                return;
            } catch (IllegalArgumentException | IllegalStateException ex) {
                UiUtil.warn(this, ex.getMessage());
            }
        }
    }

    private static void baris(JPanel p, GridBagConstraints g, int row, String label, JComponent c) {
        g.gridx = 0; g.gridy = row;
        p.add(new JLabel(label), g);
        g.gridx = 1;
        p.add(c, g);
    }

    @Override public void refresh() {
        int sel = table.getSelectedRow();
        model.setRowCount(0);
        for (Obat o : service.getDaftarObat())
            model.addRow(new Object[]{o.getKode(), o.getNama(), o.getSatuan(),
                    KlinikService.rupiah(o.getHarga()), o.getStok(), o.getStatusStok()});
        peringatan.perbarui(service.getObatMenipis());
        if (sel >= 0 && sel < model.getRowCount()) table.setRowSelectionInterval(sel, sel);
    }
}
