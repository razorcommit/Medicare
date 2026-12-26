package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.List;

/** Kasir: riwayat transaksi yang diterima, dengan pencarian, filter tanggal, ringkasan, dan cetak ulang struk. */
public class RiwayatPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("dd MMM HH.mm", new Locale("id", "ID"));

    private final KlinikService service;
    private final JTextField tfCari = UiUtil.kolomCari(26, "Cari nama atau No. RM");
    private final KolomTanggal txtTglMulai = new KolomTanggal("dd/mm/yyyy");
    private final KolomTanggal txtTglAkhir = new KolomTanggal("dd/mm/yyyy");
    private LocalDate filterMulai;   // null = tampilkan semua tanggal
    private LocalDate filterAkhir;
    private final DefaultTableModel model = UiUtil.model(
            "Tanggal", "No. Antrean", "Pasien", "Alamat", "Poli", "Jenis", "Total", "Cetak ulang", "Status");
    private final JTable table = UiUtil.table(model);
    private final JLabel lblJumlah = new JLabel("0");
    private final JLabel lblTotal = new JLabel("Rp 0");
    private final List<Kunjungan> dataSaatIni = new ArrayList<>();

    public RiwayatPanel(KlinikService service) {
        super(new BorderLayout());
        this.service = service;
        setOpaque(false);

        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 16));
        kartu.setBorder(BorderFactory.createEmptyBorder(22, 24, 18, 24));

        JPanel tengah = new JPanel(new BorderLayout(0, 14));
        tengah.setOpaque(false);
        tengah.add(buatKepala(), BorderLayout.NORTH);
        tengah.add(buatTabel(), BorderLayout.CENTER);

        JButton btnVoid = new JButton("Batalkan Transaksi");
        btnVoid.addActionListener(e -> prosesVoid());
        JPanel barisTombol = new JPanel(new BorderLayout());
        barisTombol.setOpaque(false);
        barisTombol.add(btnVoid, BorderLayout.EAST);

        // Summary Bar di bawah tabel
        JPanel bawah = new JPanel(new BorderLayout(0, 12));
        bawah.setOpaque(false);
        bawah.add(barisTombol, BorderLayout.NORTH);
        bawah.add(buatRingkasan(), BorderLayout.CENTER);
        tengah.add(bawah, BorderLayout.SOUTH);
        kartu.add(tengah);
        add(kartu, BorderLayout.CENTER);

        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
        });
        txtTglMulai.addActionListener(e -> terapkanFilter());
        txtTglAkhir.addActionListener(e -> terapkanFilter());
        refresh();
    }

    private JComponent buatKepala() {
        JPanel kepala = new JPanel(new BorderLayout(0, 10));
        kepala.setOpaque(false);
        kepala.add(UiUtil.judul("Riwayat Transaksi"), BorderLayout.NORTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        toolbar.setOpaque(false);
        tfCari.setPreferredSize(new Dimension(220, Tema.TINGGI_KONTROL));
        txtTglMulai.setPreferredSize(new Dimension(125, Tema.TINGGI_KONTROL));
        txtTglAkhir.setPreferredSize(new Dimension(125, Tema.TINGGI_KONTROL));

        JButton btnFilter = new JButton("Filter");
        btnFilter.addActionListener(e -> terapkanFilter());
        JButton btnSemua = Tema.sekunder(new JButton("Reset"));
        btnSemua.setToolTipText("Kosongkan pencarian dan filter tanggal");
        btnSemua.addActionListener(e -> {
            tfCari.setText("");
            txtTglMulai.setText("");
            txtTglAkhir.setText("");
            filterMulai = null;
            filterAkhir = null;
            refresh();
        });
        JButton btnCsv = Tema.sekunder(new JButton("Ekspor CSV"));
        btnCsv.addActionListener(e -> ekspor(true));
        JButton btnPdf = Tema.sekunder(new JButton("Ekspor PDF"));
        btnPdf.addActionListener(e -> ekspor(false));

        toolbar.add(tfCari);
        toolbar.add(UiUtil.redup("Dari", 12f));
        toolbar.add(txtTglMulai);
        toolbar.add(UiUtil.redup("Sampai", 12f));
        toolbar.add(txtTglAkhir);
        toolbar.add(btnFilter);
        toolbar.add(btnSemua);
        toolbar.add(btnCsv);
        toolbar.add(btnPdf);
        kepala.add(toolbar, BorderLayout.CENTER);
        return kepala;
    }

    /** Membaca dan memvalidasi kedua kolom tanggal. Mengembalikan null (dan menampilkan pesan) bila tidak valid. */
    private LocalDate[] bacaPeriode() {
        LocalDate mulai = txtTglMulai.getTanggal();
        LocalDate akhir = txtTglAkhir.getTanggal();
        if (!txtTglMulai.isKosongAtauValid()) txtTglMulai.tandaiTidakValid();
        if (!txtTglAkhir.isKosongAtauValid()) txtTglAkhir.tandaiTidakValid();
        try {
            if (!txtTglMulai.isKosongAtauValid() || !txtTglAkhir.isKosongAtauValid())
                throw new IllegalArgumentException("Format tanggal tidak valid. Gunakan dd/mm/yyyy.");
            service.validasiPeriode(mulai, akhir);
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
            return null;
        }
        return new LocalDate[]{mulai, akhir};
    }

    private void terapkanFilter() {
        // Kedua kolom kosong sama dengan menampilkan semua tanggal.
        if (txtTglMulai.getText().trim().isEmpty() && txtTglAkhir.getText().trim().isEmpty()) {
            filterMulai = null;
            filterAkhir = null;
            refresh();
            return;
        }
        LocalDate[] periode = bacaPeriode();
        if (periode == null) return;
        filterMulai = periode[0];
        filterAkhir = periode[1];
        refresh();
    }

    private void ekspor(boolean csv) {
        LocalDate[] periode = bacaPeriode();
        if (periode == null) return;
        if (service.getRiwayatPeriode(periode[0], periode[1]).isEmpty()) {
            UiUtil.warn(this, "Tidak ada data transaksi pada periode ini untuk diekspor.");
            return;
        }
        String ext = csv ? "csv" : "pdf";
        JFileChooser fc = new JFileChooser();
        UiUtil.rapikanFileChooser(fc);
        fc.setDialogTitle(csv ? "Ekspor CSV" : "Ekspor PDF");
        fc.setSelectedFile(new File("laporan-kasir-" + periode[0] + "_sd_" + periode[1] + "." + ext));
        fc.setFileFilter(new FileNameExtensionFilter(csv ? "Berkas CSV (*.csv)" : "Dokumen PDF (*.pdf)", ext));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File berkas = fc.getSelectedFile();
        if (!berkas.getName().toLowerCase().endsWith("." + ext))
            berkas = new File(berkas.getParentFile(), berkas.getName() + "." + ext);
        try {
            if (csv) service.eksporLaporanCsv(periode[0], periode[1], berkas);
            else service.eksporLaporanPdf(periode[0], periode[1], berkas);
            UiUtil.info(this, "Laporan disimpan ke:\n" + berkas.getAbsolutePath());
        } catch (Exception ex) {
            UiUtil.warn(this, "Gagal mengekspor laporan: " + ex.getMessage());
        }
    }

    private JComponent buatRingkasan() {
        JPanel baris = new JPanel(new GridLayout(1, 2, 16, 0));
        baris.setOpaque(false);
        baris.add(kartuRingkasan("Transaksi hari ini", lblJumlah, false));
        baris.add(kartuRingkasan("Total diterima", lblTotal, true));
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
        UiUtil.lebar(table, 120, 100, 170, 190, 125, 85, 130, 110, 90);
        table.getColumnModel().getColumn(5).setCellRenderer(UiUtil.lencana());
        UiUtil.kanan(table, 6);
        table.getColumnModel().getColumn(7).setCellRenderer(new TautanRenderer());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                int col = table.columnAtPoint(e.getPoint());
                if (row >= 0 && col == 7 && row < dataSaatIni.size()) cetakUlang(dataSaatIni.get(row));
            }

            @Override public void mousePressed(MouseEvent e) { mungkinMenu(e); }
            @Override public void mouseReleased(MouseEvent e) { mungkinMenu(e); }

            private void mungkinMenu(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int row = table.rowAtPoint(e.getPoint());
                if (row < 0 || row >= dataSaatIni.size()) return;
                table.setRowSelectionInterval(row, row);
                JPopupMenu menu = new JPopupMenu();
                JMenuItem voidItem = new JMenuItem("Batalkan transaksi (Void)");
                voidItem.addActionListener(a -> prosesVoid());
                menu.add(voidItem);
                menu.show(table, e.getX(), e.getY());
            }
        });
        return UiUtil.gulirTabel(table);
    }

    private void cetakUlang(Kunjungan k) {
        Pembayaran p = k.getPembayaran();
        if (p == null) {
            UiUtil.warn(this, "Transaksi ini tidak memiliki data pembayaran.");
            return;
        }
        String struk = service.buatStruk(k);
        if (p.isBatal()) struk = "*** TRANSAKSI DIBATALKAN (VOID) ***\n\n" + struk;
        JTextArea area = new JTextArea(struk, 22, 46);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setBackground(Tema.SURFACE);
        area.setForeground(Tema.TEKS);
        area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(540, 430));
        JOptionPane.showMessageDialog(this, sp, "Cetak Ulang - " + p.getKodeTransaksi(),
                JOptionPane.PLAIN_MESSAGE);
    }

    private void prosesVoid() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= dataSaatIni.size()) {
            UiUtil.warn(this, "Pilih salah satu transaksi pada tabel yang ingin dibatalkan.");
            return;
        }
        Kunjungan k = dataSaatIni.get(row);
        Pembayaran p = k.getPembayaran();
        if (p == null) return;
        if (p.isBatal()) {
            UiUtil.warn(this, "Transaksi " + p.getKodeTransaksi() + " sudah berstatus BATAL sebelumnya.");
            return;
        }
        Object[] opsi = {"Retur obat / pasien batal", "Koreksi pembayaran", "Tutup"};
        int pilihan = JOptionPane.showOptionDialog(this,
                "Batalkan transaksi " + p.getKodeTransaksi() + " atas nama pasien " + k.getPasien().getNama() + "?\n"
                        + "Total tagihan: " + KlinikService.rupiah(p.getTagihan()) + "\n\n"
                        + "• Retur obat / pasien batal: stok obat dikembalikan ke apotek dan transaksi ditutup sebagai BATAL.\n"
                        + "Pilih ini hanya bila obat fisik sudah dikembalikan ke apotek.\n\n"
                        + "• Koreksi pembayaran: stok obat tidak diubah; pasien kembali ke daftar Pembayaran kasir untuk membayar ulang.",
                "Batalkan Transaksi", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, opsi, opsi[2]);
        if (pilihan == 0) {
            try {
                service.batalkanTransaksi(p.getKodeTransaksi(), com.medicare.service.KasirService.ModeBatal.RETUR_OBAT);
                UiUtil.info(this, "Transaksi " + p.getKodeTransaksi() + " berhasil dibatalkan (BATAL).\n"
                        + "Stok obat telah dikembalikan ke persediaan apotek.");
                refresh();
            } catch (Exception ex) {
                UiUtil.warn(this, "Gagal membatalkan transaksi: " + ex.getMessage());
            }
        } else if (pilihan == 1) {
            try {
                service.batalkanTransaksi(p.getKodeTransaksi(), com.medicare.service.KasirService.ModeBatal.KOREKSI_PEMBAYARAN);
                UiUtil.info(this, "Pembayaran transaksi " + p.getKodeTransaksi() + " dibatalkan untuk dikoreksi.\n"
                        + "Stok obat tidak diubah. Pasien kembali ke daftar Pembayaran kasir untuk membayar ulang.");
                refresh();
            } catch (Exception ex) {
                UiUtil.warn(this, "Gagal membatalkan pembayaran: " + ex.getMessage());
            }
        }
    }

    @Override public void refresh() {
        List<Kunjungan> hasil = service.cariRiwayat(tfCari.getText().trim());
        dataSaatIni.clear();
        for (Kunjungan k : hasil) {
            Pembayaran p = k.getPembayaran();
            if (p == null) continue;
            LocalDate t = p.getWaktu().toLocalDate();
            if (filterMulai != null && t.isBefore(filterMulai)) continue;
            if (filterAkhir != null && t.isAfter(filterAkhir)) continue;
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
            Pasien ps = k.getPasien();
            String alamat = ps.getAlamat() == null || ps.getAlamat().isBlank() ? "-" : ps.getAlamat();
            model.addRow(new Object[]{
                    p.getWaktu().format(TANGGAL),
                    k.getNomorAntrean(),
                    ps.getNama(),
                    alamat,
                    k.getPoli().getLabel(),
                    ps.getJenisPasien(),
                    KlinikService.rupiah(p.getTagihan()),
                    "Cetak ulang",
                    p.isBatal() ? "BATAL" : "SUKSES"
            });
        }
    }

    private void hitungRingkasan() {
        LocalDate hariIni = LocalDate.now();
        // COUNT & SUM dari database, transaksi BATAL tidak dihitung
        StatistikTransaksi s = service.getRingkasanPeriode(hariIni, hariIni);
        lblJumlah.setText(String.valueOf(s.getTotalTransaksi()));
        lblTotal.setText(KlinikService.rupiah(s.getTotalOmzet()));
    }

    /** Kolom "Cetak ulang" tampil sebagai tautan biru. */
    private static final class TautanRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean fokus, int r, int c) {
            super.getTableCellRendererComponent(t, v, sel, false, r, c);
            setText("Cetak ulang");
            setFont(Tema.font(Font.BOLD, 12f));
            setForeground(Tema.UTAMA);
            setBackground(sel ? Tema.UTAMA_LEMBUT : Tema.TABEL);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return this;
        }
    }
}
