package com.medicare.view;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Apoteker: resep masuk di kiri, rincian obat pasien terpilih di kanan.
 * Menyerahkan obat mengurangi stok dan memindahkan pasien ke kasir.
 */
public class ApotekPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter WAKTU = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final KlinikService service;
    private final String namaApoteker;

    private final DefaultTableModel model = UiUtil.model(
            "No. Antrean", "Pasien", "Dokter", "Jumlah", "Status");
    private final JTable table = UiUtil.table(model);
    private final DefaultTableModel resepModel = UiUtil.model("Obat", "Jumlah", "Aturan pakai", "Stok");
    private final JTable resepTable = UiUtil.table(resepModel);

    private final JLabel lbNama = UiUtil.judul("Pilih resep");
    private final JLabel lbSub = UiUtil.redup("Pilih satu resep pada daftar di kiri.", 12.5f);
    private final JLabel lbAlergi = new JLabel("Alergi: -");
    private final JLabel lbInfo = UiUtil.redup(
            "Menyerahkan obat akan mengurangi stok dan memindahkan pasien ke kasir.", 12.5f);
    private final JButton btnSerahkan = new JButton("Serahkan Obat");
    private final JButton btnEtiket = Tema.sekunder(new JButton("Cetak Etiket"));

    private List<Kunjungan> data = new ArrayList<>();
    private Kunjungan terpilih;

    public ApotekPanel(KlinikService service, String namaApoteker) {
        super(new GridBagLayout());
        this.service = service;
        this.namaApoteker = namaApoteker;
        setOpaque(false);

        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.gridx = 0;
        g.weightx = 1.10;
        g.insets = new Insets(0, 0, 0, 16);
        add(buatKartuResep(), g);
        g.gridx = 1;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        add(buatKartuDetail(), g);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) pilihBaris();
        });
        btnSerahkan.addActionListener(e -> serahkan());
        btnEtiket.addActionListener(e -> cetakEtiket());
        refresh();
    }

    private JComponent buatKartuResep() {
        JPanel isi = new JPanel(new BorderLayout(0, 14));
        isi.setOpaque(false);
        isi.add(UiUtil.judul("Resep Masuk"), BorderLayout.NORTH);

        table.setRowHeight(42);
        UiUtil.lebar(table, 120, 145, 130, 90, 155);
        UiUtil.kanan(table, 3);
        table.getColumnModel().getColumn(4).setCellRenderer(UiUtil.lencana());
        JScrollPane sp = UiUtil.gulirTabel(table);
        sp.setPreferredSize(new Dimension(300, 360));
        isi.add(sp, BorderLayout.CENTER);
        isi.add(UiUtil.redup("Pilih satu resep untuk melihat rincian obat di kanan.", 12f),
                BorderLayout.SOUTH);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(isi);
        return kartu;
    }

    private JComponent buatKartuDetail() {
        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);

        JPanel kepala = new JPanel(new BorderLayout(12, 0));
        kepala.setOpaque(false);
        JPanel nama = new JPanel();
        nama.setOpaque(false);
        nama.setLayout(new BoxLayout(nama, BoxLayout.Y_AXIS));
        lbNama.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbSub.setAlignmentX(Component.LEFT_ALIGNMENT);
        nama.add(lbNama);
        nama.add(Box.createVerticalStrut(3));
        nama.add(lbSub);
        kepala.add(nama, BorderLayout.CENTER);

        PanelKaca alergi = new PanelKaca(new BorderLayout());
        alergi.solid(new Color(0xE7EFFC));
        alergi.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        lbAlergi.setFont(Tema.font(Font.PLAIN, 12.5f));
        lbAlergi.setForeground(Tema.REDUP);
        alergi.add(lbAlergi);
        kepala.add(alergi, BorderLayout.EAST);
        isi.add(kepala, BorderLayout.NORTH);

        resepTable.setRowHeight(38);
        UiUtil.lebar(resepTable, 280, 90, 190, 110);
        UiUtil.kanan(resepTable, 1, 3);
        resepTable.getColumnModel().getColumn(3).setCellRenderer(UiUtil.lencana());
        JScrollPane sp = UiUtil.gulirTabel(resepTable);
        sp.setPreferredSize(new Dimension(300, 210));
        isi.add(sp, BorderLayout.CENTER);

        JPanel kaki = new JPanel(new BorderLayout(0, 14));
        kaki.setOpaque(false);

        PanelKaca info = new PanelKaca(new BorderLayout());
        info.solid(new Color(0xE7EFFC));
        info.setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
        info.add(lbInfo);
        kaki.add(info, BorderLayout.NORTH);

        JPanel tombol = new JPanel(new GridBagLayout());
        tombol.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridx = 0;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 0, 12);
        btnSerahkan.setPreferredSize(new Dimension(220, 42));
        tombol.add(btnSerahkan, g);
        g.gridx = 1;
        g.weightx = 0;
        g.insets = new Insets(0, 0, 0, 0);
        btnEtiket.setPreferredSize(new Dimension(136, 42));
        tombol.add(btnEtiket, g);
        kaki.add(tombol, BorderLayout.SOUTH);

        isi.add(kaki, BorderLayout.SOUTH);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
        kartu.add(isi);
        return kartu;
    }

    private void pilihBaris() {
        int row = table.getSelectedRow();
        terpilih = (row < 0 || row >= data.size()) ? null : data.get(row);
        tampilDetail();
    }

    private void tampilDetail() {
        resepModel.setRowCount(0);
        if (terpilih == null || terpilih.getPemeriksaan() == null) {
            lbNama.setText("Pilih resep");
            lbSub.setText("Pilih satu resep pada daftar di kiri.");
            lbAlergi.setText("Alergi: -");
            btnSerahkan.setEnabled(false);
            btnEtiket.setEnabled(false);
            btnSerahkan.setText("Serahkan Obat");
            return;
        }
        Kunjungan k = terpilih;
        Pemeriksaan pe = k.getPemeriksaan();
        Pasien p = k.getPasien();
        lbNama.setText(p.getNama());
        lbSub.setText(k.getNomorAntrean() + " · " + k.getPoli().getLabel() + " · "
                + k.getDokterPelayan().getNama());
        lbAlergi.setText("Alergi: " + (pe.getAlergi() == null || pe.getAlergi().isBlank() ? "-" : pe.getAlergi()));

        for (ItemResep i : pe.getResep().getItems()) {
            Obat o = i.getObat();
            resepModel.addRow(new Object[]{o.getNama(), i.getJumlah(), i.getAturanPakai(), o.getStatusStok()});
        }
        boolean menunggu = k.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK;
        btnSerahkan.setEnabled(menunggu);
        btnEtiket.setEnabled(true);
        btnSerahkan.setText(menunggu ? "Serahkan Obat" : "Sudah Diserahkan");
    }

    private void serahkan() {
        Kunjungan k = terpilih;
        if (k == null) {
            UiUtil.warn(this, "Pilih resep terlebih dahulu.");
            return;
        }
        if (k.getStatus() != Kunjungan.Status.MENUNGGU_APOTEK) {
            UiUtil.warn(this, "Resep " + k.getNomorAntrean() + " sudah diserahkan ke kasir.");
            return;
        }
        try {
            service.serahkanObat(k, namaApoteker);
            StringBuilder pesan = new StringBuilder("Obat diserahkan untuk " + k.getPasien().getNama()
                    + ".\nPasien dipindahkan ke kasir.");
            StringBuilder menipis = new StringBuilder();
            for (ItemResep i : k.getPemeriksaan().getResep().getItems()) {
                Obat o = i.getObat();
                if (o.isMenipis())
                    menipis.append("\n- ").append(o.getNama()).append(": ")
                            .append(o.isHabis() ? "HABIS" : "sisa " + o.getStok() + " " + o.getSatuan());
            }
            if (menipis.length() > 0) {
                pesan.append("\n\nPERINGATAN - stok obat menipis:")
                        .append(menipis).append("\nSegera tambah stok di tab Stok Obat.");
                JOptionPane.showMessageDialog(this, pesan.toString(), "Stok Obat Menipis",
                        JOptionPane.WARNING_MESSAGE);
            } else {
                UiUtil.info(this, pesan.toString());
            }
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage() + "\n\nInformasikan ke " + k.getDokterPelayan().getNama()
                    + " / pasien, atau tambah stok di tab Stok Obat.");
        }
        refresh();
    }

    private void cetakEtiket() {
        if (terpilih == null || terpilih.getPemeriksaan() == null) {
            UiUtil.warn(this, "Pilih resep terlebih dahulu.");
            return;
        }
        Kunjungan k = terpilih;
        StringBuilder sb = new StringBuilder();
        sb.append("MEDICORE\nEtiket Obat\n\n");
        sb.append("Pasien      : ").append(k.getPasien().getNama()).append('\n');
        sb.append("No. RM      : ").append(k.getPasien().getNoRekamMedis()).append('\n');
        sb.append("No. Antrean : ").append(k.getNomorAntrean()).append('\n');
        sb.append("Dokter      : ").append(k.getDokterPelayan().getNama()).append('\n');
        sb.append("Waktu       : ").append(LocalDateTime.now().format(WAKTU)).append("\n\n");
        sb.append("Obat:\n");
        for (ItemResep i : k.getPemeriksaan().getResep().getItems()) {
            sb.append("• ").append(i.getObat().getNama()).append(" — ")
                    .append(i.getJumlah()).append(' ').append(i.getObat().getSatuan()).append('\n');
            sb.append("   ").append(i.getAturanPakai()).append('\n');
        }
        sb.append("\nSemoga lekas sembuh.");

        JTextArea area = new JTextArea(sb.toString(), 16, 44);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setBackground(Tema.SURFACE);
        area.setForeground(Tema.TEKS);
        area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(520, 340));
        JOptionPane.showMessageDialog(this, sp, "Etiket Obat - " + k.getPasien().getNama(),
                JOptionPane.PLAIN_MESSAGE);
    }

    @Override public void refresh() {
        String nomorSebelumnya = terpilih == null ? null : terpilih.getNomorAntrean();
        data = new ArrayList<>(service.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_APOTEK));

        List<Kunjungan> sudah = new ArrayList<>();
        for (Kunjungan k : service.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN))
            if (k.getDiserahkanOleh() != null) sudah.add(k);
        sudah.sort(Comparator.comparing(Kunjungan::getWaktuDaftar).reversed());
        data.addAll(sudah.subList(0, Math.min(4, sudah.size())));

        model.setRowCount(0);
        for (Kunjungan k : data) {
            int jumlah = k.getPemeriksaan() == null ? 0
                    : k.getPemeriksaan().getResep().getItems().stream().mapToInt(ItemResep::getJumlah).sum();
            String status = k.getStatus() == Kunjungan.Status.MENUNGGU_APOTEK
                    ? "Menunggu Apotek" : "Sudah diserahkan";
            model.addRow(new Object[]{k.getNomorAntrean(), k.getPasien().getNama(),
                    k.getDokterPelayan().getNama(), jumlah + " item", status});
        }

        int idx = -1;
        for (int i = 0; i < data.size(); i++) if (data.get(i).getNomorAntrean().equals(nomorSebelumnya)) idx = i;
        if (idx < 0 && !data.isEmpty()) idx = 0;
        if (idx >= 0) table.setRowSelectionInterval(idx, idx);
        else {
            table.clearSelection();
            terpilih = null;
            tampilDetail();
        }
    }
}
