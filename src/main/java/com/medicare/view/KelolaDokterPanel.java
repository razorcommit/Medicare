package com.medicare.view;

import com.medicare.model.Dokter;
import com.medicare.model.Poli;
import com.medicare.model.User;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/** Admin: daftar dokter di kiri dan form tambah/ubah/hapus dokter di kanan. */
public class KelolaDokterPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final DefaultTableModel model = UiUtil.model("Nama", "NIK", "No. HP", "Poli", "Jadwal");
    private final JTable table = UiUtil.table(model);
    private List<Dokter> data = new ArrayList<>();
    private Dokter dipilih;
    private boolean memuat;

    private final JTextField tfNama = new JTextField(20);
    private final JTextField tfNik = new JTextField(20);
    private final JTextField tfHp = new JTextField(20);
    private final JComboBox<Poli> cbPoli = new JComboBox<>(Poli.values());
    private final JTextField tfJadwal = new JTextField(20);
    private final JButton btnTambah = new JButton("Tambah Dokter");
    private final JButton btnUbah = Tema.sekunder(new JButton("Ubah Dokter"));
    private final JButton btnHapus = Tema.sekunder(new JButton("Hapus Dokter"));
    private final JLabel lblMode = UiUtil.redup("Isi data dokter baru, lalu klik Tambah.", 12f);

    public KelolaDokterPanel(KlinikService service) {
        super(new BorderLayout(16, 0));
        this.service = service;
        setOpaque(false);

        add(buatKartuTabel(), BorderLayout.CENTER);
        add(buatKartuForm(), BorderLayout.EAST);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (memuat || e.getValueIsAdjusting()) return;
            int row = table.getSelectedRow();
            if (row >= 0 && row < data.size()) isiForm(data.get(row));
        });
        btnTambah.addActionListener(e -> tambah());
        btnUbah.addActionListener(e -> ubah());
        btnHapus.addActionListener(e -> hapus());
        modeBaru();
        refresh();
    }

    private JComponent buatKartuTabel() {
        JPanel isi = new JPanel(new BorderLayout(0, 12));
        isi.setOpaque(false);
        table.setRowHeight(38);
        UiUtil.lebar(table, 160, 160, 140, 120, 230);
        isi.add(UiUtil.gulirTabel(table), BorderLayout.CENTER);
        isi.add(UiUtil.redup("Pilih satu baris untuk mengubah atau menghapus data dokter.", 12f), BorderLayout.SOUTH);
        return UiUtil.kartu("Daftar Dokter", isi);
    }

    private JComponent buatKartuForm() {
        JPanel isi = new JPanel(new GridBagLayout());
        isi.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;
        int r = 0;
        UiUtil.barisForm(isi, g, r++, "Nama:", tfNama, 220);
        UiUtil.barisForm(isi, g, r++, "NIK:", tfNik, 220);
        UiUtil.barisForm(isi, g, r++, "No. HP:", tfHp, 220);
        UiUtil.barisForm(isi, g, r++, "Poli:", cbPoli, 220);
        UiUtil.barisForm(isi, g, r++, "Jadwal:", tfJadwal, 220);

        JPanel tombol = new JPanel(new GridLayout(1, 3, 8, 0));
        tombol.setOpaque(false);
        tombol.add(btnTambah);
        tombol.add(btnUbah);
        tombol.add(btnHapus);
        g.gridx = 0;
        g.gridy = r++;
        g.gridwidth = 2;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 0, 12, 0);
        isi.add(tombol, g);

        g.gridy = r++;
        g.insets = new Insets(0, 0, 6, 0);
        isi.add(lblMode, g);

        JLabel reset = new JLabel("Reset password akun dokter");
        reset.setFont(Tema.font(Font.BOLD, 12f));
        reset.setForeground(Tema.UTAMA);
        reset.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        reset.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { resetPassword(); }
        });
        g.gridy = r++;
        g.insets = new Insets(0, 0, 10, 0);
        isi.add(reset, g);

        g.gridy = r;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new Insets(0, 0, 0, 0);
        isi.add(Box.createGlue(), g);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(UiUtil.judul("Data Dokter"), BorderLayout.NORTH);
        kartu.add(isi);
        kartu.setPreferredSize(new Dimension(390, 480));
        return kartu;
    }

    private void isiForm(Dokter d) {
        dipilih = d;
        tfNama.setText(d.getNama());
        tfNik.setText(d.getNik());
        tfNik.setEnabled(false);
        tfHp.setText(d.getNoHp());
        cbPoli.setSelectedItem(d.getPoli());
        tfJadwal.setText(d.getJadwal());
        lblMode.setText("Mengubah data " + d.getNama() + " (NIK tidak dapat diubah).");
        btnUbah.setEnabled(true);
        btnHapus.setEnabled(true);
        btnTambah.setText("Tambah Baru");
    }

    private void modeBaru() {
        dipilih = null;
        memuat = true;
        table.clearSelection();
        memuat = false;
        tfNama.setText("");
        tfNik.setText("");
        tfNik.setEnabled(true);
        tfHp.setText("");
        cbPoli.setSelectedIndex(0);
        tfJadwal.setText("");
        lblMode.setText("Isi data dokter baru, lalu klik Tambah.");
        btnUbah.setEnabled(false);
        btnHapus.setEnabled(false);
        btnTambah.setText("Tambah");
    }

    private void tambah() {
        if (dipilih != null) { modeBaru(); return; }
        String nama = tfNama.getText().trim();
        String username = usernameOtomatis(nama);
        try {
            Dokter d = service.tambahDokterBaru(nama, tfNik.getText().trim(), tfHp.getText().trim(),
                    (Poli) cbPoli.getSelectedItem(), tfJadwal.getText().trim(), username, "dokter123");
            UiUtil.info(this, d.getNama() + " berhasil ditambahkan.\n\nAkun login dokter:\nUsername: "
                    + username + "\nPassword awal: dokter123\n\nMinta dokter mengganti password setelah login.");
            refresh();
            int idx = data.indexOf(d);
            if (idx >= 0) table.setRowSelectionInterval(idx, idx);
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
    }

    private void ubah() {
        if (dipilih == null) { UiUtil.warn(this, "Pilih dokter yang akan diubah."); return; }
        try {
            service.ubahDokter(dipilih, tfNama.getText(), tfHp.getText(),
                    (Poli) cbPoli.getSelectedItem(), tfJadwal.getText());
            UiUtil.info(this, "Data " + dipilih.getNama() + " berhasil diperbarui.");
            refresh();
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
    }

    private void hapus() {
        if (dipilih == null) { UiUtil.warn(this, "Pilih dokter yang akan dihapus."); return; }
        Dokter d = dipilih;
        int ok = JOptionPane.showConfirmDialog(this,
                "Hapus " + d.getNama() + " (" + d.getPoli() + ")?\nAkun login dokter ini juga akan dihapus.\n"
                        + "Riwayat kunjungan yang sudah ada tetap tersimpan.",
                "Konfirmasi Hapus Dokter", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            service.hapusDokter(d);
            UiUtil.info(this, d.getNama() + " telah dihapus.");
            modeBaru();
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
        refresh();
    }

    private void resetPassword() {
        if (dipilih == null) { UiUtil.warn(this, "Pilih dokter terlebih dahulu."); return; }
        KolomPassword baru = new KolomPassword(18, "Password baru (min. 6)");
        KolomPassword ulang = new KolomPassword(18, "Ulangi password");
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;
        UiUtil.barisForm(form, g, 0, "Password baru:", baru, 200);
        UiUtil.barisForm(form, g, 1, "Ulangi password:", ulang, 200);
        while (true) {
            int ok = JOptionPane.showConfirmDialog(this, form, "Reset Password - " + dipilih.getNama(),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) return;
            String p1 = new String(baru.getPassword());
            if (!p1.equals(new String(ulang.getPassword()))) { UiUtil.warn(this, "Konfirmasi password tidak sama."); continue; }
            try {
                service.resetPasswordDokter(dipilih, p1);
                User u = service.getAkunDokter(dipilih);
                UiUtil.info(this, "Password untuk username \"" + (u == null ? "-" : u.getUsername()) + "\" telah diganti.");
                return;
            } catch (IllegalArgumentException ex) {
                UiUtil.warn(this, ex.getMessage());
            }
        }
    }

    private String usernameOtomatis(String nama) {
        String dasar = nama == null ? "" : nama.toLowerCase().replaceAll("[^a-z0-9]", "");
        if (dasar.isBlank()) dasar = "dokter";
        if (dasar.length() > 24) dasar = dasar.substring(0, 24);
        String calon = dasar;
        int n = 1;
        while (usernameDipakai(calon)) calon = dasar + (++n);
        return calon;
    }

    private boolean usernameDipakai(String username) {
        return service.isUsernameDipakai(username);
    }

    private static String samarkan(String teks) {
        if (teks == null || teks.length() < 8) return teks == null ? "" : teks;
        return teks.substring(0, 4) + "••••••" + teks.substring(teks.length() - 4);
    }

    @Override public void refresh() {
        String nikDipilih = dipilih == null ? null : dipilih.getNik();
        data = new ArrayList<>(service.getDaftarDokter());
        memuat = true;
        model.setRowCount(0);
        for (Dokter d : data) {
            model.addRow(new Object[]{d.getNama(), samarkan(d.getNik()), samarkan(d.getNoHp()),
                    d.getPoli(), d.getJadwal()});
        }
        int idx = -1;
        for (int i = 0; i < data.size(); i++) if (data.get(i).getNik().equals(nikDipilih)) { idx = i; break; }
        if (idx >= 0) table.setRowSelectionInterval(idx, idx);
        memuat = false;
        dipilih = null;
        if (idx >= 0) isiForm(data.get(idx)); else modeBaru();
    }
}
