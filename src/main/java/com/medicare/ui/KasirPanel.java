package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Kasir: hitung biaya layanan + obat, input pembayaran, cetak bukti, status Selesai. */
public class KasirPanel extends JPanel implements Refreshable {
    private final KlinikService service;
    private final DefaultTableModel model = UiUtil.model(
            "No. Antrean", "No. RM", "Nama", "Jenis", "Poli", "Resep");
    private final JTable table = UiUtil.table(model);
    private final JTextArea rincian = new JTextArea(9, 40);
    private final JComboBox<MetodeBayar> cbMetode = new JComboBox<>(MetodeBayar.values());
    private final JTextField tfJumlah = new JTextField(12);
    private List<Kunjungan> data;

    public KasirPanel(KlinikService service) {
        super(new BorderLayout(8, 8));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(Tema.kartu("Menunggu Pembayaran"));
        top.add(new JScrollPane(table));
        top.setPreferredSize(new Dimension(100, 200));

        rincian.setEditable(false);
        rincian.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JPanel bottom = new JPanel(new BorderLayout(5, 5));
        bottom.setBorder(Tema.kartu("Rincian Biaya & Pembayaran"));
        bottom.add(new JScrollPane(rincian), BorderLayout.CENTER);

        JPanel bayar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bayar.add(new JLabel("Metode:"));
        bayar.add(cbMetode);
        bayar.add(new JLabel("Jumlah dibayar (Rp):"));
        bayar.add(tfJumlah);
        JButton btn = new JButton("Proses Pembayaran");
        btn.addActionListener(e -> proses());
        bayar.add(btn);
        bottom.add(bayar, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(bottom, BorderLayout.CENTER);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) tampilRincian();
        });
        refresh();
    }

    private Kunjungan terpilih() {
        int row = table.getSelectedRow();
        return (row < 0 || row >= data.size()) ? null : data.get(row);
    }

    private void tampilRincian() {
        Kunjungan k = terpilih();
        if (k == null) { rincian.setText("Pilih pasien untuk melihat rincian biaya."); return; }
        StringBuilder sb = new StringBuilder();
        sb.append("Pasien : ").append(k.getPasien().getNama()).append(" (").append(k.getPasien().getJenisPasien()).append(")\n");
        sb.append("Poli   : ").append(k.getPoli()).append(" - ").append(k.getDokterPelayan().getNama()).append("\n");
        sb.append("Diagnosis: ").append(k.getPemeriksaan().getDiagnosis()).append("\n\n");
        sb.append(String.format("%-24s: %s%n", "Biaya layanan (tarif)", KlinikService.rupiah(k.getPoli().getTarif())));
        for (ItemResep i : k.getPemeriksaan().getResep().getItems())
            sb.append(String.format("  %s x%d = %s%n", i.getObat().getNama(), i.getJumlah(),
                    KlinikService.rupiah(i.getSubtotal())));
        sb.append(String.format("%-24s: %s%n", "Biaya obat (harga asli)", KlinikService.rupiah(k.getTotalObatAsli())));
        sb.append(String.format("%-24s: %s%n", "SUBTOTAL", KlinikService.rupiah(k.getSubtotalAsli())));
        if (k.getPasien() instanceof PasienBPJS)
            sb.append(String.format("%-24s: -%s%n",
                    String.format("Potongan BPJS (%.0f%%)", PasienBPJS.PERSEN_DITANGGUNG),
                    KlinikService.rupiah(k.getPotongan())));
        sb.append(String.format("%-24s: %s%n", "TOTAL TAGIHAN", KlinikService.rupiah(k.getTotalTagihan())));
        rincian.setText(sb.toString());
    }

    private void proses() {
        Kunjungan k = terpilih();
        if (k == null) { UiUtil.warn(this, "Pilih pasien terlebih dahulu."); return; }
        double jumlah;
        String txt = tfJumlah.getText().trim().replace(".", "").replace(",", ".");
        if (txt.isEmpty() && k.getTotalTagihan() == 0) txt = "0";
        try {
            jumlah = Double.parseDouble(txt);
        } catch (NumberFormatException ex) {
            UiUtil.warn(this, "Jumlah dibayar harus berupa angka.");
            return;
        }
        try {
            Pembayaran p = service.bayar(k, (MetodeBayar) cbMetode.getSelectedItem(), jumlah);
            int cetak = JOptionPane.showConfirmDialog(this,
                    "Pembayaran berhasil. Kembalian: " + KlinikService.rupiah(p.getKembalian())
                            + "\nCetak bukti transaksi?", "Pembayaran", JOptionPane.YES_NO_OPTION);
            if (cetak == JOptionPane.YES_OPTION) {
                JTextArea ta = new JTextArea(service.buatStruk(k));
                ta.setEditable(false);
                ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
                JOptionPane.showMessageDialog(this, new JScrollPane(ta), "Bukti Transaksi", JOptionPane.PLAIN_MESSAGE);
            }
            tfJumlah.setText("");
        } catch (IllegalArgumentException ex) {
            // Alur "Pembayaran tidak cukup": tampilkan kekurangan, input ulang
            UiUtil.warn(this, ex.getMessage() + "\nSilakan input pembayaran kembali.");
        }
        refresh();
    }

    @Override public void refresh() {
        data = service.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN);
        model.setRowCount(0);
        for (Kunjungan k : data) {
            Pasien p = k.getPasien();
            model.addRow(new Object[]{k.getNomorAntrean(), p.getNoRekamMedis(), p.getNama(), p.getJenisPasien(),
                    k.getPoli(), k.getPemeriksaan().getResep().getItems().size() + " obat"});
        }
        tampilRincian();
    }
}
