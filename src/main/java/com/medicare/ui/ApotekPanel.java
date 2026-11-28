package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Apoteker: lihat resep, cek stok, serahkan obat, update stok, catat penyerahan. */
public class ApotekPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final String namaApoteker;

    private final DefaultTableModel antreanModel = UiUtil.model(
            "No. Antrean", "No. RM", "Nama", "Dokter", "Diagnosis");
    private final JTable antreanTable = UiUtil.table(antreanModel);
    private final DefaultTableModel resepModel = UiUtil.model(
            "Obat", "Jumlah", "Aturan Pakai", "Stok", "Ketersediaan");
    private final JTable resepTable = UiUtil.table(resepModel);
    private final JLabel lbInfo = new JLabel("Pilih resep untuk melihat detail.");
    private final PeringatanStok peringatan = new PeringatanStok();
    private List<Kunjungan> data;

    public ApotekPanel(KlinikService service, String namaApoteker) {
        super(new BorderLayout(8, 8));
        this.service = service;
        this.namaApoteker = namaApoteker;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(Tema.kartu("Resep dari Dokter (Menunggu Apotek)"));
        top.add(new JScrollPane(antreanTable));
        top.setPreferredSize(new Dimension(100, 200));

        JPanel bottom = new JPanel(new BorderLayout(5, 5));
        bottom.setBorder(Tema.kartu("Detail Resep"));
        bottom.add(lbInfo, BorderLayout.NORTH);
        bottom.add(new JScrollPane(resepTable), BorderLayout.CENTER);
        JButton btn = new JButton("Serahkan Obat");
        btn.addActionListener(e -> serahkan());
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bt.add(btn);
        bottom.add(bt, BorderLayout.SOUTH);

        JPanel utara = new JPanel(new BorderLayout(0, 8));
        utara.add(peringatan, BorderLayout.NORTH);
        utara.add(top, BorderLayout.CENTER);
        add(utara, BorderLayout.NORTH);
        add(bottom, BorderLayout.CENTER);

        antreanTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) tampilResep();
        });
        refresh();
    }

    private Kunjungan terpilih() {
        int row = antreanTable.getSelectedRow();
        return (row < 0 || row >= data.size()) ? null : data.get(row);
    }

    private void tampilResep() {
        resepModel.setRowCount(0);
        Kunjungan k = terpilih();
        if (k == null) { lbInfo.setText("Pilih resep untuk melihat detail."); return; }
        Pemeriksaan pe = k.getPemeriksaan();
        lbInfo.setText("  " + k.getPasien().getNama() + " | Alergi: " + pe.getAlergi()
                + " | Diagnosis: " + pe.getDiagnosis() + " | " + k.getDokterPelayan().getNama());
        for (ItemResep i : pe.getResep().getItems()) {
            resepModel.addRow(new Object[]{i.getObat().getNama(), i.getJumlah() + " " + i.getObat().getSatuan(),
                    i.getAturanPakai(), i.getObat().getStok(), i.tersedia() ? "Tersedia" : "TIDAK TERSEDIA"});
        }
    }

    private void serahkan() {
        Kunjungan k = terpilih();
        if (k == null) { UiUtil.warn(this, "Pilih resep terlebih dahulu."); return; }
        try {
            service.serahkanObat(k, namaApoteker);
            StringBuilder pesan = new StringBuilder("Obat diserahkan untuk " + k.getPasien().getNama()
                    + ".\nStatus: " + k.getStatus());
            StringBuilder menipis = new StringBuilder();
            for (ItemResep i : k.getPemeriksaan().getResep().getItems()) {
                Obat o = i.getObat();
                if (o.isMenipis())
                    menipis.append("\n- ").append(o.getNama()).append(": ")
                           .append(o.isHabis() ? "HABIS" : "sisa " + o.getStok() + " " + o.getSatuan());
            }
            if (menipis.length() > 0) {
                pesan.append("\n\nPERINGATAN - stok obat menipis (batas ").append(Obat.BATAS_MENIPIS).append("):")
                     .append(menipis).append("\nSegera tambah stok di tab Stok Obat.");
                JOptionPane.showMessageDialog(this, pesan.toString(), "Stok Obat Menipis", JOptionPane.WARNING_MESSAGE);
            } else {
                UiUtil.info(this, pesan.toString());
            }
        } catch (IllegalStateException ex) {
            // Alur "Obat tidak tersedia": informasikan ke dokter / pasien
            UiUtil.warn(this, ex.getMessage() + "\n\nInformasikan ke " + k.getDokterPelayan().getNama()
                    + " / pasien, atau tambah stok di tab Stok Obat.");
        }
        refresh();
    }

    @Override public void refresh() {
        peringatan.perbarui(service.getObatMenipis());
        data = service.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_APOTEK);
        antreanModel.setRowCount(0);
        for (Kunjungan k : data) {
            antreanModel.addRow(new Object[]{k.getNomorAntrean(), k.getPasien().getNoRekamMedis(),
                    k.getPasien().getNama(), k.getDokterPelayan().getNama(), k.getPemeriksaan().getDiagnosis()});
        }
        tampilResep();
    }
}
