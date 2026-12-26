package com.medicare.ui;

import com.medicare.model.Kunjungan;
import com.medicare.model.Pembayaran;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Finance: seluruh transaksi kasir dengan filter tanggal, pencarian, ringkasan, dan ekspor. */
public class FinanceRiwayatPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("dd MMM HH.mm", new Locale("id", "ID"));
    private static final DateTimeFormatter TANGGAL_PANJANG = DateTimeFormatter.ofPattern("dd MMMM yyyy", new Locale("id", "ID"));

    private final KlinikService service;
    private final JTextField tfCari = UiUtil.kolomCari(26, "Cari nama, No. RM, atau kasir");
    private final KolomTanggal dari = new KolomTanggal("dd/mm/yyyy");
    private final KolomTanggal sampai = new KolomTanggal("dd/mm/yyyy");
    private final DefaultTableModel model = UiUtil.model(
            "Tanggal", "No. Antrean", "Pasien", "Alamat", "Poli", "Jenis", "Kasir", "Total", "Status");
    private final JTable table = UiUtil.table(model);
    private final JLabel lblJumlah = new JLabel("0");
    private final JLabel lblTotal = new JLabel("Rp 0");
    private final List<Kunjungan> dataSaatIni = new ArrayList<>();

    public FinanceRiwayatPanel(KlinikService service) {
        super(new BorderLayout());
        this.service = service;
        setOpaque(false);

        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 16));
        kartu.setBorder(BorderFactory.createEmptyBorder(22, 24, 18, 24));

        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);
        isi.add(buatKepala(), BorderLayout.NORTH);
        isi.add(buatRingkasan(), BorderLayout.CENTER);

        JPanel tengah = new JPanel(new BorderLayout(0, 14));
        tengah.setOpaque(false);
        tengah.add(isi, BorderLayout.NORTH);
        tengah.add(buatTabel(), BorderLayout.CENTER);
        tengah.add(UiUtil.redup("Finance melihat transaksi dari semua kasir.", 11.5f), BorderLayout.SOUTH);
        kartu.add(tengah);
        add(kartu, BorderLayout.CENTER);

        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
        });
        for (KolomTanggal k : new KolomTanggal[]{dari, sampai}) {
            k.addActionListener(e -> refresh());
            k.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusLost(java.awt.event.FocusEvent e) { refresh(); }
            });
        }
        refresh();
    }

    private JComponent buatKepala() {
        JPanel kepala = new JPanel(new BorderLayout(16, 8));
        kepala.setOpaque(false);
        kepala.add(UiUtil.judul("Semua Transaksi"), BorderLayout.WEST);

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        kanan.setOpaque(false);
        tfCari.setPreferredSize(new Dimension(240, Tema.TINGGI_KONTROL));
        dari.setPreferredSize(new Dimension(132, Tema.TINGGI_KONTROL));
        sampai.setPreferredSize(new Dimension(132, Tema.TINGGI_KONTROL));
        JButton ekspor = Tema.sekunder(new JButton("Ekspor PDF"));
        ekspor.addActionListener(e -> ekspor());
        kanan.add(tfCari);
        kanan.add(dari);
        kanan.add(sampai);
        kanan.add(ekspor);
        kepala.add(kanan, BorderLayout.EAST);
        return kepala;
    }

    private JComponent buatRingkasan() {
        JPanel baris = new JPanel(new GridLayout(1, 2, 16, 0));
        baris.setOpaque(false);
        baris.add(kartuRingkasan("Jumlah transaksi", lblJumlah, false));
        baris.add(kartuRingkasan("Total pemasukan", lblTotal, true));
        baris.setPreferredSize(new Dimension(100, 88));
        return baris;
    }

    private JComponent kartuRingkasan(String judul, JLabel nilai, boolean biru) {
        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 5));
        kartu.solid(biru ? Tema.UTAMA : new Color(0xE7EFFC));
        kartu.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        JLabel label = UiUtil.label(judul, 12.5f, Font.PLAIN, biru ? new Color(0xCFE0FF) : Tema.REDUP);
        nilai.setFont(Tema.font(Font.BOLD, 27f));
        nilai.setForeground(biru ? Color.WHITE : Tema.TEKS);
        kartu.add(label, BorderLayout.NORTH);
        kartu.add(nilai, BorderLayout.CENTER);
        return kartu;
    }

    private JComponent buatTabel() {
        table.setRowHeight(40);
        UiUtil.lebar(table, 120, 105, 170, 190, 120, 100, 110, 130, 90);
        table.getColumnModel().getColumn(5).setCellRenderer(UiUtil.lencana());
        UiUtil.kanan(table, 7);
        return UiUtil.gulirTabel(table);
    }

    @Override public void refresh() {
        List<Kunjungan> hasil = service.cariRiwayat(tfCari.getText().trim());
        LocalDate awal = dari.getTanggal();
        LocalDate akhir = sampai.getTanggal();
        if (!dari.getText().trim().isEmpty() && awal == null) dari.tandaiTidakValid();
        if (!sampai.getText().trim().isEmpty() && akhir == null) sampai.tandaiTidakValid();
        if (awal != null && akhir != null && awal.isAfter(akhir)) {
            dari.tandaiTidakValid();
            sampai.tandaiTidakValid();
            awal = null;
            akhir = null;
        }

        dataSaatIni.clear();
        for (Kunjungan k : hasil) {
            Pembayaran p = k.getPembayaran();
            if (p == null) continue;
            LocalDate t = p.getWaktu().toLocalDate();
            if (awal != null && t.isBefore(awal)) continue;
            if (akhir != null && t.isAfter(akhir)) continue;
            dataSaatIni.add(k);
        }
        dataSaatIni.sort(Comparator.comparing((Kunjungan k) -> k.getPembayaran().getWaktu()).reversed());
        tampil();
        hitungRingkasan();
    }

    private void tampil() {
        model.setRowCount(0);
        for (Kunjungan k : dataSaatIni) {
            Pembayaran p = k.getPembayaran();
            if (p == null) continue;
            String alamat = k.getPasien().getAlamat();
            if (alamat == null || alamat.isBlank()) alamat = "-";
            model.addRow(new Object[]{
                    p.getWaktu().format(TANGGAL),
                    k.getNomorAntrean(),
                    k.getPasien().getNama(),
                    alamat,
                    k.getPoli().getLabel(),
                    k.getPasien().getJenisPasien(),
                    "Kasir Klinik",
                    KlinikService.rupiah(p.getTagihan()),
                    p.isBatal() ? "BATAL" : "SUKSES"
            });
        }
    }

    private void hitungRingkasan() {
        int jumlah = 0;
        double total = 0;
        for (Kunjungan k : dataSaatIni) {
            Pembayaran p = k.getPembayaran();
            if (p == null || p.isBatal()) continue;
            jumlah++;
            total += p.getTagihan();
        }
        lblJumlah.setText(String.valueOf(jumlah));
        lblTotal.setText(KlinikService.rupiah(total));
    }

    private void ekspor() {
        List<String> baris = new ArrayList<>();
        LocalDate awal = dari.getTanggal();
        LocalDate akhir = sampai.getTanggal();
        String periode = (awal == null ? "Awal" : awal.format(TANGGAL_PANJANG)) + " - "
                + (akhir == null ? "Sekarang" : akhir.format(TANGGAL_PANJANG));
        baris.add("Periode: " + periode);
        baris.add("");
        baris.add("Tanggal          No. Antrean   Pasien                 Poli             Jenis      Total");
        baris.add("--------------------------------------------------------------------------------------------");
        for (Kunjungan k : dataSaatIni) {
            Pembayaran p = k.getPembayaran();
            if (p == null) continue;
            String status = p.isBatal() ? " (BATAL)" : "";
            baris.add(String.format("%-16s %-13s %-22s %-16s %-10s %s%s",
                    p.getWaktu().format(TANGGAL), k.getNomorAntrean(), k.getPasien().getNama(),
                    k.getPoli().getLabel(), k.getPasien().getJenisPasien(),
                    KlinikService.rupiah(p.getTagihan()), status));
        }
        baris.add("");
        baris.add("Jumlah transaksi: " + lblJumlah.getText());
        baris.add("Total pemasukan: " + lblTotal.getText());
        EksporPdf.simpan(this, "riwayat-transaksi-finance.pdf", "Riwayat Transaksi Medicare", baris);
    }
}
