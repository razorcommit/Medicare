package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Panel Riwayat Transaksi Kasir dengan:
 * 1. Query INNER JOIN (Nama Pasien & Nama Dokter).
 * 2. Fitur Live Search menggunakan SQL LIKE.
 * 3. Fitur Pembatalan Transaksi (Void) dengan atomic commit & rollback.
 * 4. Panel Ringkasan Statistik (Summary Bar) menggunakan agregasi SQL COUNT & SUM.
 */
public class RiwayatPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final JTextField tfCari = new JTextField(20);
    private final DefaultTableModel model = UiUtil.model(
            "Kode Transaksi", "Waktu", "Pasien", "Poli", "Dokter", "Metode", "Tagihan", "Status");
    private final JTable table = UiUtil.table(model);
    private final JLabel lblSummary = new JLabel("Memuat statistik...");
    private final List<Kunjungan> dataSaatIni = new ArrayList<>();

    public RiwayatPanel(KlinikService service) {
        super(new BorderLayout(8, 8));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel kartu = new JPanel(new BorderLayout(8, 8));
        kartu.setBorder(Tema.kartu("Riwayat Transaksi Kasir"));

        // 1. BAGIAN ATAS: LIVE SEARCH BAR
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Live Search (Kode Trx / Pasien / RM):"));
        top.add(tfCari);
        JButton btnReset = new JButton("Reset / Semua");
        Tema.sekunder(btnReset);
        top.add(btnReset);
        kartu.add(top, BorderLayout.NORTH);

        // DocumentListener untuk Live Search SQL LIKE via DAO
        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { liveSearch(); }
            private void liveSearch() {
                tampil(service.cariRiwayat(tfCari.getText().trim()));
            }
        });

        btnReset.addActionListener(e -> {
            tfCari.setText("");
            refresh();
        });

        // 2. BAGIAN TENGAH: TABEL RIWAYAT TRANSAKSI (INNER JOIN)
        kartu.add(new JScrollPane(table), BorderLayout.CENTER);

        // 3. BAGIAN BAWAH: SUMMARY BAR & TOMBOL VOID / PEMBATALAN
        JPanel bottomBar = new JPanel(new BorderLayout(10, 6));
        bottomBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0xE2E8F0)),
                BorderFactory.createEmptyBorder(8, 8, 4, 8)));

        // Summary Bar (Agregasi COUNT & SUM)
        lblSummary.setFont(Tema.font(Font.BOLD, 13f));
        lblSummary.setForeground(Tema.UTAMA_GELAP);
        bottomBar.add(lblSummary, BorderLayout.WEST);

        // Tombol Void / Pembatalan Transaksi
        JButton btnVoid = Tema.bahaya(new JButton("Batalkan Transaksi (Void)"));
        btnVoid.addActionListener(e -> prosesVoid());
        bottomBar.add(btnVoid, BorderLayout.EAST);

        kartu.add(bottomBar, BorderLayout.SOUTH);
        add(kartu, BorderLayout.CENTER);
        refresh();
    }

    /**
     * Memproses pembatalan (Void) transaksi yang dipilih:
     * - Mengubah status transaksi ke 'BATAL'
     * - Mengembalikan stok obat master ke apotek secara atomik
     */
    private void prosesVoid() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= dataSaatIni.size()) {
            UiUtil.warn(this, "Silakan pilih salah satu transaksi pada tabel yang ingin dibatalkan.");
            return;
        }

        Kunjungan k = dataSaatIni.get(row);
        Pembayaran p = k.getPembayaran();
        if (p == null) return;

        if (p.isBatal()) {
            UiUtil.warn(this, "Transaksi " + p.getKodeTransaksi() + " sudah berstatus BATAL sebelumnya.");
            return;
        }

        int konfirmasi = JOptionPane.showConfirmDialog(
                this,
                "Batalkan transaksi " + p.getKodeTransaksi() + " atas nama pasien " + k.getPasien().getNama() + "?\n"
                + "Total tagihan: " + KlinikService.rupiah(p.getTagihan()) + "\n\n"
                + "Perhatian: Stok obat pada resep ini akan OTOMATIS DIKEMBALIKAN ke persediaan apotek.",
                "Konfirmasi Void Transaksi",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (konfirmasi != JOptionPane.YES_OPTION) return;

        try {
            service.batalkanTransaksi(p.getKodeTransaksi());
            UiUtil.info(this, "Transaksi " + p.getKodeTransaksi() + " berhasil dibatalkan (VOID).\n"
                    + "Stok obat telah dikembalikan ke tabel master apotek.");
            refresh();
        } catch (Exception ex) {
            UiUtil.warn(this, "Gagal membatalkan transaksi: " + ex.getMessage());
        }
    }

    @Override public void refresh() {
        tampil(service.cariRiwayat(tfCari.getText().trim()));
    }

    private void tampil(List<Kunjungan> daftar) {
        dataSaatIni.clear();
        dataSaatIni.addAll(daftar);
        model.setRowCount(0);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

        for (Kunjungan k : daftar) {
            Pembayaran p = k.getPembayaran();
            if (p != null) {
                String statusTeks = p.isBatal() ? "BATAL (Void)" : "SUKSES";
                model.addRow(new Object[]{
                        p.getKodeTransaksi(),
                        p.getWaktu().format(f),
                        k.getPasien().getNama(),
                        k.getPoli().getLabel(),
                        k.getDokterPelayan().getNama(),
                        p.getMetode().toString(),
                        KlinikService.rupiah(p.getTagihan()),
                        statusTeks
                });
            }
        }

        // Perbarui Summary Bar dari agregasi database (COUNT & SUM)
        StatistikTransaksi s = service.getStatistikTransaksi();
        lblSummary.setText(String.format("📊 Total Transaksi Sukses: %d   |   💰 Total Omzet: %s",
                s.getTotalTransaksi(), KlinikService.rupiah(s.getTotalOmzet())));
    }
}
