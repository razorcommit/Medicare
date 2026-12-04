package com.medicare.ui;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.List;

/** Kasir: riwayat transaksi yang diterima, dengan pencarian, filter tanggal, ringkasan, dan cetak ulang struk. */
public class RiwayatPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter JAM = DateTimeFormatter.ofPattern("HH.mm");

    private final KlinikService service;
    private final JTextField tfCari = UiUtil.kolomCari(26, "Cari nama atau No. RM");
    private final KolomTanggal tgl = new KolomTanggal("dd/mm/yyyy");
    private final DefaultTableModel model = UiUtil.model(
            "Waktu", "No. Antrean", "Pasien", "Poli", "Jenis", "Total", "Cetak ulang");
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

        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);
        isi.add(buatKepala(), BorderLayout.NORTH);
        isi.add(buatRingkasan(), BorderLayout.CENTER);

        JPanel tengah = new JPanel(new BorderLayout(0, 14));
        tengah.setOpaque(false);
        tengah.add(isi, BorderLayout.NORTH);
        tengah.add(buatTabel(), BorderLayout.CENTER);
        tengah.add(UiUtil.redup("Klik “Cetak ulang” untuk mencetak struk. Klik kanan baris untuk membatalkan transaksi.", 11.5f),
                BorderLayout.SOUTH);
        kartu.add(tengah);
        add(kartu, BorderLayout.CENTER);

        tfCari.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
        });
        tgl.addActionListener(e -> refresh());
        tgl.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) { refresh(); }
        });
        refresh();
    }

    private JComponent buatKepala() {
        JPanel kepala = new JPanel(new BorderLayout(16, 8));
        kepala.setOpaque(false);
        kepala.add(UiUtil.judul("Riwayat Transaksi Saya"), BorderLayout.WEST);

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        kanan.setOpaque(false);
        tfCari.setPreferredSize(new Dimension(240, Tema.TINGGI_KONTROL));
        tgl.setPreferredSize(new Dimension(145, Tema.TINGGI_KONTROL));
        JButton reset = Tema.sekunder(new JButton("Reset / Semua"));
        reset.addActionListener(e -> {
            tfCari.setText("");
            tgl.setText("");
            refresh();
        });
        kanan.add(tfCari);
        kanan.add(tgl);
        kanan.add(reset);
        kepala.add(kanan, BorderLayout.EAST);
        return kepala;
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
        UiUtil.lebar(table, 90, 120, 220, 150, 110, 150, 130);
        table.getColumnModel().getColumn(4).setCellRenderer(UiUtil.lencana());
        UiUtil.kanan(table, 5);
        table.getColumnModel().getColumn(6).setCellRenderer(new TautanRenderer());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                int col = table.columnAtPoint(e.getPoint());
                if (row >= 0 && col == 6 && row < dataSaatIni.size()) cetakUlang(dataSaatIni.get(row));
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
        int konfirmasi = JOptionPane.showConfirmDialog(this,
                "Batalkan transaksi " + p.getKodeTransaksi() + " atas nama pasien " + k.getPasien().getNama() + "?\n"
                        + "Total tagihan: " + KlinikService.rupiah(p.getTagihan()) + "\n\n"
                        + "Perhatian: stok obat pada resep ini akan otomatis dikembalikan ke apotek.",
                "Konfirmasi Void Transaksi", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (konfirmasi != JOptionPane.YES_OPTION) return;
        try {
            service.batalkanTransaksi(p.getKodeTransaksi());
            UiUtil.info(this, "Transaksi " + p.getKodeTransaksi() + " berhasil dibatalkan (VOID).\n"
                    + "Stok obat telah dikembalikan ke persediaan apotek.");
            refresh();
        } catch (Exception ex) {
            UiUtil.warn(this, "Gagal membatalkan transaksi: " + ex.getMessage());
        }
    }

    @Override public void refresh() {
        List<Kunjungan> hasil = service.cariRiwayat(tfCari.getText().trim());
        LocalDate tanggal = null;
        if (!tgl.getText().trim().isEmpty()) {
            tanggal = tgl.getTanggal();
            if (tanggal == null) tgl.tandaiTidakValid();
        }
        dataSaatIni.clear();
        for (Kunjungan k : hasil) {
            Pembayaran p = k.getPembayaran();
            if (p == null) continue;
            if (tanggal != null && !p.getWaktu().toLocalDate().equals(tanggal)) continue;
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
            model.addRow(new Object[]{
                    p.getWaktu().format(JAM),
                    k.getNomorAntrean(),
                    k.getPasien().getNama(),
                    k.getPoli().getLabel(),
                    k.getPasien().getJenisPasien(),
                    KlinikService.rupiah(p.getTagihan()),
                    "Cetak ulang"
            });
        }
    }

    private void hitungRingkasan() {
        LocalDate hariIni = LocalDate.now();
        int jumlah = 0;
        double total = 0;
        for (Kunjungan k : service.getRiwayatTransaksi()) {
            Pembayaran p = k.getPembayaran();
            if (p == null || p.isBatal() || !p.getWaktu().toLocalDate().equals(hariIni)) continue;
            jumlah++;
            total += p.getTagihan();
        }
        lblJumlah.setText(String.valueOf(jumlah));
        lblTotal.setText(KlinikService.rupiah(total));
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
