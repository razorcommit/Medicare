package com.medicare.view;

import com.medicare.dao.PenggunaDAO;
import com.medicare.model.Kunjungan;
import com.medicare.model.Pembayaran;
import com.medicare.model.Pengguna;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.util.List;

/**
 * Form kasir dengan pembatasan tombol berdasarkan peran pengguna yang login.
 * Kasir hanya boleh memproses pembayaran; tombol khusus admin
 * (hapus transaksi, kelola pengguna, cetak laporan) dinonaktifkan untuk kasir
 * dan benar-benar berfungsi untuk admin.
 */
public class FormKasir extends JPanel {
    private final KlinikService service;
    private final Pengguna pengguna;
    private final PenggunaDAO penggunaDAO = new PenggunaDAO();
    private final JButton btnHapusTransaksi = new JButton("Hapus Transaksi (Admin)");
    private final JButton btnKelolaPengguna = new JButton("Kelola Pengguna (Admin)");
    private final JButton btnCetakLaporan = new JButton("Cetak Laporan (Admin)");

    public FormKasir(KlinikService service, Pengguna pengguna) {
        super(new BorderLayout(0, 12));
        this.service = service;
        this.pengguna = pengguna;
        setOpaque(false);

        JPanel kepala = new JPanel(new BorderLayout(12, 0));
        kepala.setOpaque(false);
        JLabel judul = new JLabel("Form Kasir");
        judul.setFont(Tema.font(Font.BOLD, 20f));
        JLabel info = new JLabel("Login sebagai: " + pengguna.getNama()
                + " (" + pengguna.getPeran() + ")");
        info.setFont(Tema.font(Font.BOLD, 13f));
        kepala.add(judul, BorderLayout.WEST);
        kepala.add(info, BorderLayout.EAST);
        add(kepala, BorderLayout.NORTH);

        add(new KasirPanel(service), BorderLayout.CENTER);

        JPanel tombolAdmin = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tombolAdmin.setOpaque(false);
        tombolAdmin.add(new JLabel("Menu khusus admin:"));
        tombolAdmin.add(btnHapusTransaksi);
        tombolAdmin.add(btnKelolaPengguna);
        tombolAdmin.add(btnCetakLaporan);
        add(tombolAdmin, BorderLayout.SOUTH);

        btnHapusTransaksi.addActionListener(e -> hapusTransaksi());
        btnKelolaPengguna.addActionListener(e -> kelolaPengguna());
        btnCetakLaporan.addActionListener(e -> cetakLaporan());

        terapkanPembatasanPeran();
    }

    /** Pembatasan tombol berdasarkan peran pengguna yang login. */
    private void terapkanPembatasanPeran() {
        boolean admin = pengguna.isAdmin();
        btnHapusTransaksi.setEnabled(admin);
        btnKelolaPengguna.setEnabled(admin);
        btnCetakLaporan.setEnabled(admin);
        String alasan = admin ? null : "Hanya admin yang boleh memakai tombol ini";
        btnHapusTransaksi.setToolTipText(alasan);
        btnKelolaPengguna.setToolTipText(alasan);
        btnCetakLaporan.setToolTipText(alasan);
    }

    private boolean pastikanAdmin() {
        if (pengguna.isAdmin()) return true;
        UiUtil.warn(this, "Hanya admin yang boleh memakai menu ini.");
        return false;
    }

    /** Admin: pilih transaksi dari riwayat lalu batalkan (void) dengan konfirmasi. */
    private void hapusTransaksi() {
        if (!pastikanAdmin()) return;
        List<Kunjungan> riwayat = service.getRiwayatTransaksi().stream()
                .filter(k -> k.getPembayaran() != null && !k.getPembayaran().isBatal())
                .toList();
        if (riwayat.isEmpty()) {
            UiUtil.warn(this, "Belum ada transaksi aktif yang bisa dihapus/dibatalkan.");
            return;
        }
        String[] pilihan = riwayat.stream().map(k -> {
            Pembayaran p = k.getPembayaran();
            return p.getKodeTransaksi() + " | " + k.getPasien().getNama()
                    + " | " + KlinikService.rupiah(p.getTagihan());
        }).toArray(String[]::new);
        Object terpilih = JOptionPane.showInputDialog(this,
                "Pilih transaksi yang akan dihapus (dibatalkan/void, stok obat dikembalikan):",
                "Hapus Transaksi", JOptionPane.QUESTION_MESSAGE, null, pilihan, pilihan[0]);
        if (terpilih == null) return;
        String kode = riwayat.get(java.util.Arrays.asList(pilihan).indexOf(terpilih))
                .getPembayaran().getKodeTransaksi();
        int jawab = JOptionPane.showConfirmDialog(this,
                "Yakin menghapus/membatalkan transaksi " + kode + "?",
                "Konfirmasi Hapus Transaksi", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (jawab != JOptionPane.YES_OPTION) return;
        try {
            service.batalkanTransaksi(kode);
            UiUtil.info(this, "Transaksi " + kode + " berhasil dibatalkan dan stok obat dikembalikan.");
        } catch (RuntimeException ex) {
            UiUtil.warn(this, "Gagal menghapus transaksi: " + ex.getMessage());
        }
    }

    /** Admin: daftar pengguna dari tabel pengguna, tambah dan hapus pengguna. */
    private void kelolaPengguna() {
        if (!pastikanAdmin()) return;
        DefaultTableModel model = new DefaultTableModel(
                new String[]{"ID", "Username", "Nama", "Peran"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabel = new JTable(model);
        Runnable muatUlang = () -> {
            model.setRowCount(0);
            for (Pengguna p : penggunaDAO.daftarSemua())
                model.addRow(new Object[]{p.getId(), p.getUsername(), p.getNama(), p.getPeran()});
        };
        muatUlang.run();

        JButton btnTambah = new JButton("Tambah Pengguna");
        JButton btnHapus = new JButton("Hapus Pengguna Terpilih");
        btnTambah.addActionListener(e -> {
            JTextField tfUser = new JTextField();
            JTextField tfNama = new JTextField();
            JPasswordField tfPass = new JPasswordField();
            JComboBox<String> cbPeran = new JComboBox<>(new String[]{"kasir", "admin"});
            Object[] form = {"Username:", tfUser, "Nama:", tfNama,
                    "Password:", tfPass, "Peran:", cbPeran};
            if (JOptionPane.showConfirmDialog(this, form, "Tambah Pengguna",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            try {
                if (tfUser.getText().isBlank() || tfNama.getText().isBlank()
                        || tfPass.getPassword().length < 6)
                    throw new IllegalArgumentException(
                            "Username dan nama wajib diisi, password minimal 6 karakter.");
                penggunaDAO.tambah(tfUser.getText(), new String(tfPass.getPassword()),
                        tfNama.getText(), String.valueOf(cbPeran.getSelectedItem()));
                muatUlang.run();
                UiUtil.info(this, "Pengguna " + tfUser.getText().trim() + " berhasil ditambahkan.");
            } catch (RuntimeException ex) {
                UiUtil.warn(this, ex.getMessage());
            }
        });
        btnHapus.addActionListener(e -> {
            int baris = tabel.getSelectedRow();
            if (baris < 0) { UiUtil.warn(this, "Pilih pengguna yang akan dihapus dulu."); return; }
            int id = (int) model.getValueAt(baris, 0);
            String username = String.valueOf(model.getValueAt(baris, 1));
            if (id == pengguna.getId()) {
                UiUtil.warn(this, "Tidak bisa menghapus akun yang sedang login.");
                return;
            }
            int jawab = JOptionPane.showConfirmDialog(this,
                    "Yakin menghapus pengguna " + username + "?",
                    "Konfirmasi Hapus Pengguna", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (jawab != JOptionPane.YES_OPTION) return;
            try {
                penggunaDAO.hapus(id);
                muatUlang.run();
                UiUtil.info(this, "Pengguna " + username + " berhasil dihapus.");
            } catch (RuntimeException ex) {
                UiUtil.warn(this, ex.getMessage());
            }
        });

        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tombol.add(btnTambah);
        tombol.add(btnHapus);
        JPanel isi = new JPanel(new BorderLayout(0, 10));
        isi.add(new JScrollPane(tabel), BorderLayout.CENTER);
        isi.add(tombol, BorderLayout.SOUTH);
        isi.setPreferredSize(new Dimension(560, 340));
        JOptionPane.showMessageDialog(this, isi, "Kelola Pengguna",
                JOptionPane.PLAIN_MESSAGE);
    }

    /** Admin: cetak/ekspor laporan transaksi ke PDF atau CSV. */
    private void cetakLaporan() {
        if (!pastikanAdmin()) return;
        String[] format = {"PDF", "CSV"};
        Object terpilih = JOptionPane.showInputDialog(this,
                "Pilih format laporan transaksi:", "Cetak Laporan",
                JOptionPane.QUESTION_MESSAGE, null, format, format[0]);
        if (terpilih == null) return;
        boolean pdf = "PDF".equals(terpilih);
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Simpan Laporan " + terpilih);
        fc.setSelectedFile(new File("laporan-transaksi-medicore." + (pdf ? "pdf" : "csv")));
        fc.setFileFilter(new FileNameExtensionFilter(
                pdf ? "Dokumen PDF (*.pdf)" : "Berkas CSV (*.csv)", pdf ? "pdf" : "csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File berkas = fc.getSelectedFile();
        String ekstensi = pdf ? ".pdf" : ".csv";
        if (!berkas.getName().toLowerCase().endsWith(ekstensi))
            berkas = new File(berkas.getParentFile(), berkas.getName() + ekstensi);
        try {
            LocalDate mulai = LocalDate.now().minusYears(5);
            LocalDate akhir = LocalDate.now();
            if (pdf) service.eksporLaporanPdf(mulai, akhir, berkas);
            else service.eksporLaporanCsv(mulai, akhir, berkas);
            UiUtil.info(this, "Laporan disimpan ke:\n" + berkas.getAbsolutePath());
        } catch (Exception ex) {
            UiUtil.warn(this, "Gagal mencetak laporan: " + ex.getMessage());
        }
    }
}
