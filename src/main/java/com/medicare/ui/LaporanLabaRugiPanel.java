package com.medicare.ui;

import com.medicare.model.Kunjungan;
import com.medicare.model.LabaRugiData;
import com.medicare.model.Pembayaran;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Panel Laporan Laba Rugi (Profit & Loss Statement) khusus role ADMIN.
 * Menampilkan ringkasan pendapatan layanan, penjualan obat, HPP modal, dan laba bersih
 * berdasarkan agregasi database SQL.
 */
public class LaporanLabaRugiPanel extends JPanel implements Refreshable {
    private final KlinikService service;

    private final JLabel lblTotalTrx = new JLabel("0");
    private final JLabel lblTotalOmzet = new JLabel("Rp 0");
    private final JLabel lblPendapatanLayanan = new JLabel("Rp 0");
    private final JLabel lblPendapatanObat = new JLabel("Rp 0");
    private final JLabel lblHppObat = new JLabel("Rp 0");
    private final JLabel lblLabaBersih = new JLabel("Rp 0");

    private final DefaultTableModel model = UiUtil.model(
            "Kode Trx", "Waktu", "Pasien", "Poli", "Layanan", "Obat", "Total Tagihan", "Status");
    private final JTable table = UiUtil.table(model);

    public LaporanLabaRugiPanel(KlinikService service) {
        super(new BorderLayout(12, 12));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // 1. BAGIAN ATAS: KARTU-KARTU STATISTIK LABA RUGI
        JPanel kpiContainer = new JPanel(new GridLayout(2, 3, 10, 10));
        kpiContainer.add(buatKartuKpi("Total Transaksi Sukses", lblTotalTrx, new Color(0x3B82F6)));
        kpiContainer.add(buatKartuKpi("Total Omzet / Pendapatan Kotor", lblTotalOmzet, new Color(0x0284C7)));
        kpiContainer.add(buatKartuKpi("Pendapatan Layanan Medis", lblPendapatanLayanan, new Color(0x0D9488)));
        kpiContainer.add(buatKartuKpi("Pendapatan Penjualan Obat", lblPendapatanObat, new Color(0x8B5CF6)));
        kpiContainer.add(buatKartuKpi("HPP / Modal Pembelian Obat", lblHppObat, new Color(0xEA580C)));
        kpiContainer.add(buatKartuKpi("Laba Bersih Klinik", lblLabaBersih, new Color(0x16A34A)));

        // 2. BAGIAN TENGAH: TABEL DETAIL PENDAPATAN
        JPanel tabelCard = new JPanel(new BorderLayout(8, 8));
        tabelCard.setBorder(Tema.kartu("Rincian Transaksi Pendapatan & Laba"));
        tabelCard.add(new JScrollPane(table), BorderLayout.CENTER);

        // 3. BAGIAN BAWAH: TOMBOL REFRESH
        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton btnRefresh = new JButton("Perbarui Laporan");
        btnRefresh.addActionListener(e -> refresh());
        bottomBar.add(btnRefresh);

        add(kpiContainer, BorderLayout.NORTH);
        add(tabelCard, BorderLayout.CENTER);
        add(bottomBar, BorderLayout.SOUTH);

        refresh();
    }

    private JPanel buatKartuKpi(String judul, JLabel labelNilai, Color warnaAksen) {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 5, 0, 0, warnaAksen),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(0xE2E8F0)),
                        BorderFactory.createEmptyBorder(10, 14, 10, 14)
                )
        ));

        JLabel title = new JLabel(judul);
        title.setFont(Tema.font(Font.PLAIN, 12f));
        title.setForeground(Tema.REDUP);

        labelNilai.setFont(Tema.font(Font.BOLD, 17f));
        labelNilai.setForeground(Tema.TEKS);

        card.add(title, BorderLayout.NORTH);
        card.add(labelNilai, BorderLayout.CENTER);
        return card;
    }

    @Override public void refresh() {
        // Ambil data agregasi Laba Rugi dari Service & DAO
        LabaRugiData data = service.getLaporanLabaRugi();
        lblTotalTrx.setText(data.getTotalTransaksi() + " Transaksi");
        lblTotalOmzet.setText(KlinikService.rupiah(data.getTotalOmzet()));
        lblPendapatanLayanan.setText(KlinikService.rupiah(data.getPendapatanLayanan()));
        lblPendapatanObat.setText(KlinikService.rupiah(data.getPendapatanObat()));
        lblHppObat.setText(KlinikService.rupiah(data.getHppObat()));
        lblLabaBersih.setText(KlinikService.rupiah(data.getLabaBersih()));

        // Tampilkan tabel transaksi
        model.setRowCount(0);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
        List<Kunjungan> riwayat = service.getRiwayatTransaksi();

        for (Kunjungan k : riwayat) {
            Pembayaran p = k.getPembayaran();
            if (p != null) {
                double tarifLayanan = Math.min(p.getTagihan(), k.getPoli().getTarif());
                double tarifObat = Math.max(0, p.getTagihan() - tarifLayanan);
                String status = p.isBatal() ? "BATAL (Void)" : "SUKSES";

                model.addRow(new Object[]{
                        p.getKodeTransaksi(),
                        p.getWaktu().format(f),
                        k.getPasien().getNama(),
                        k.getPoli().getLabel(),
                        KlinikService.rupiah(tarifLayanan),
                        KlinikService.rupiah(tarifObat),
                        KlinikService.rupiah(p.getTagihan()),
                        status
                });
            }
        }
    }
}
