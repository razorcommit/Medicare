package com.medicare.ui;

import com.medicare.model.Dokter;
import com.medicare.model.Poli;
import com.medicare.model.User;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** Admin: tambah dokter baru (lengkap dengan username & password login) dan hapus dokter. */
public class KelolaDokterPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final DefaultTableModel model = UiUtil.model(
            "Nama", "NIK", "No. HP", "Poli", "Jadwal Praktik", "Username", "Status Hari Ini");
    private final JTable table = UiUtil.table(model);
    private List<Dokter> data = new ArrayList<>();

    // field form tambah dokter (dipertahankan antar percobaan supaya input tidak hilang jika ada kesalahan)
    private final JTextField tfNama = new JTextField(20);
    private final JTextField tfNik = new JTextField(20);
    private final JTextField tfHp = new JTextField(20);
    private final JComboBox<Poli> cbPoli = new JComboBox<>(Poli.values());
    private final JTextField tfJadwal = new JTextField(20);
    private final JTextField tfUsername = new JTextField(20);
    private final KolomPassword pfPassword = new KolomPassword(20);
    private final KolomPassword pfKonfirmasi = new KolomPassword(20);

    public KelolaDokterPanel(KlinikService service) {
        super(new BorderLayout(8, 8));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        int[] lebar = {110, 130, 100, 100, 190, 90, 270};
        for (int i = 0; i < lebar.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(lebar[i]);

        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(Tema.kartu("Daftar Dokter & Akun Login"));
        p.add(new JScrollPane(table), BorderLayout.CENTER);

        JButton btnTambah = new JButton("Tambah Dokter...");
        JButton btnHapus = new JButton("Hapus Dokter");
        Tema.bahaya(btnHapus);
        JButton btnReset = new JButton("Reset Password...");
        Tema.sekunder(btnReset);
        btnTambah.addActionListener(e -> tambah());
        btnHapus.addActionListener(e -> hapus());
        btnReset.addActionListener(e -> resetPassword());
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bt.add(btnTambah);
        bt.add(btnHapus);
        bt.add(btnReset);
        p.add(bt, BorderLayout.SOUTH);
        add(p, BorderLayout.CENTER);
        refresh();
    }

    private Dokter terpilih() {
        int row = table.getSelectedRow();
        return (row < 0 || row >= data.size()) ? null : data.get(row);
    }

    // ---------- Tambah ----------
    private void tambah() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        int r = 0;
        baris(form, g, r++, "Nama (mis. dr. Citra):", tfNama);
        baris(form, g, r++, "NIK (16 digit):", tfNik);
        baris(form, g, r++, "No. HP:", tfHp);
        baris(form, g, r++, "Poli:", cbPoli);
        baris(form, g, r++, "Jadwal praktik:", tfJadwal);
        g.gridx = 0; g.gridy = r++; g.gridwidth = 2; g.fill = GridBagConstraints.HORIZONTAL;
        form.add(new JSeparator(), g);
        g.fill = GridBagConstraints.NONE;
        baris(form, g, r++, "Username login:", tfUsername);
        baris(form, g, r++, "Password (min. 6):", pfPassword);
        baris(form, g, r++, "Ulangi password:", pfKonfirmasi);

        while (true) {
            int ok = JOptionPane.showConfirmDialog(this, form, "Tambah Dokter Baru",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) { bersihkanForm(); return; }

            String pass = new String(pfPassword.getPassword());
            if (!pass.equals(new String(pfKonfirmasi.getPassword()))) {
                UiUtil.warn(this, "Konfirmasi password tidak sama.");
                continue;
            }
            try {
                Dokter d = service.tambahDokterBaru(tfNama.getText(), tfNik.getText(), tfHp.getText(),
                        (Poli) cbPoli.getSelectedItem(), tfJadwal.getText(), tfUsername.getText(), pass);
                UiUtil.info(this, d.getNama() + " berhasil ditambahkan.\n\nAkun login dokter:\nUsername: "
                        + service.getAkunDokter(d).getUsername()
                        + "\nPassword: sesuai yang baru Anda masukkan.\n\nSampaikan kepada dokter yang bersangkutan.");
                bersihkanForm();
                refresh();
                return;
            } catch (IllegalArgumentException ex) {
                UiUtil.warn(this, ex.getMessage());
            }
        }
    }

    private void baris(JPanel p, GridBagConstraints g, int row, String label, JComponent c) {
        g.gridx = 0; g.gridy = row; g.gridwidth = 1;
        p.add(new JLabel(label), g);
        g.gridx = 1;
        p.add(c, g);
    }

    private void bersihkanForm() {
        tfNama.setText(""); tfNik.setText(""); tfHp.setText(""); tfJadwal.setText(""); tfUsername.setText("");
        pfPassword.setText(""); pfKonfirmasi.setText("");
        pfPassword.setTampil(false); pfKonfirmasi.setTampil(false);
        cbPoli.setSelectedIndex(0);
    }

    // ---------- Hapus ----------
    private void hapus() {
        Dokter d = terpilih();
        if (d == null) { UiUtil.warn(this, "Pilih dokter yang akan dihapus."); return; }
        int ok = JOptionPane.showConfirmDialog(this,
                "Hapus " + d.getNama() + " (" + d.getPoli() + ")?\nAkun login dokter ini juga akan dihapus.\n"
                        + "Riwayat kunjungan yang sudah ada tetap tersimpan.",
                "Konfirmasi Hapus Dokter", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            service.hapusDokter(d);
            UiUtil.info(this, d.getNama() + " telah dihapus.");
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
        refresh();
    }

    // ---------- Reset password ----------
    private void resetPassword() {
        Dokter d = terpilih();
        if (d == null) { UiUtil.warn(this, "Pilih dokter terlebih dahulu."); return; }
        KolomPassword baru = new KolomPassword(18);
        KolomPassword ulang = new KolomPassword(18);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        baris(form, g, 0, "Password baru (min. 6):", baru);
        baris(form, g, 1, "Ulangi password:", ulang);
        while (true) {
            int ok = JOptionPane.showConfirmDialog(this, form, "Reset Password - " + d.getNama(),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) return;
            String p1 = new String(baru.getPassword());
            if (!p1.equals(new String(ulang.getPassword()))) { UiUtil.warn(this, "Konfirmasi password tidak sama."); continue; }
            try {
                service.resetPasswordDokter(d, p1);
                User u = service.getAkunDokter(d);
                UiUtil.info(this, "Password untuk username \"" + u.getUsername() + "\" telah diganti.");
                return;
            } catch (IllegalArgumentException ex) {
                UiUtil.warn(this, ex.getMessage());
            }
        }
    }

    @Override public void refresh() {
        Dokter dipilih = terpilih();
        data = new ArrayList<>(service.getDaftarDokter());
        model.setRowCount(0);
        for (Dokter d : data) {
            User u = service.getAkunDokter(d);
            model.addRow(new Object[]{d.getNama(), d.getNik(), d.getNoHp(), d.getPoli(), d.getJadwal(),
                    u == null ? "-" : u.getUsername(), service.getStatusHariIni(d)});
        }
        int idx = dipilih == null ? -1 : data.indexOf(dipilih);
        if (idx >= 0) table.setRowSelectionInterval(idx, idx);
    }
}
