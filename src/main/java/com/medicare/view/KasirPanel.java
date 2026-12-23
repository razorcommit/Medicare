package com.medicare.view;

import com.medicare.model.*;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/** Kasir: antrean pembayaran di kiri, rincian tagihan dan pembayaran di kanan. */
public class KasirPanel extends JPanel implements Refreshable {
    private final KlinikService service;

    private final JPanel daftar = new JPanel();
    private final JLabel lbJumlah = UiUtil.redup("0 pasien menunggu", 12.5f);
    private List<Kunjungan> data = new ArrayList<>();
    private Kunjungan terpilih;

    private final JLabel lbNama = UiUtil.judul("Pilih pasien");
    private final JLabel lbSub = UiUtil.redup("Pilih pasien dari antrean di kiri.", 12.5f);
    private final JPanel rincian = new JPanel();
    private final JLabel lbTotal = new JLabel("Rp 0");
    private final JComboBox<MetodeBayar> cbMetode = new JComboBox<>(MetodeBayar.values());
    private final JTextField tfBayar = new JTextField(16);
    private final JLabel lbKembalian = new JLabel("Rp 0");
    private final JButton btnBayar = new JButton("Bayar dan Cetak Struk");
    private final JButton btnBatal = Tema.sekunder(new JButton("Batal"));
    private final JPanel isiKanan = new JPanel(new BorderLayout());

    public KasirPanel(KlinikService service) {
        super(new GridBagLayout());
        this.service = service;
        setOpaque(false);

        daftar.setOpaque(false);
        daftar.setLayout(new BoxLayout(daftar, BoxLayout.Y_AXIS));
        rincian.setOpaque(false);
        rincian.setLayout(new BoxLayout(rincian, BoxLayout.Y_AXIS));

        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 1;
        g.gridx = 0;
        g.weightx = 0.42;
        g.insets = new Insets(0, 0, 0, 16);
        add(buatKartuAntrean(), g);
        g.gridx = 1;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        add(buatKartuTagihan(), g);

        tfBayar.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { hitungKembalian(); }
            @Override public void removeUpdate(DocumentEvent e) { hitungKembalian(); }
            @Override public void changedUpdate(DocumentEvent e) { hitungKembalian(); }
        });
        btnBayar.addActionListener(e -> bayar());
        btnBatal.addActionListener(e -> batal());
        refresh();
    }

    private JComponent buatKartuAntrean() {
        JPanel isi = new JPanel(new BorderLayout(0, 12));
        isi.setOpaque(false);

        JPanel kepala = new JPanel();
        kepala.setOpaque(false);
        kepala.setLayout(new BoxLayout(kepala, BoxLayout.Y_AXIS));
        JLabel judul = UiUtil.judul("Antrean Pembayaran");
        judul.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbJumlah.setAlignmentX(Component.LEFT_ALIGNMENT);
        kepala.add(judul);
        kepala.add(Box.createVerticalStrut(3));
        kepala.add(lbJumlah);
        isi.add(kepala, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(daftar);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        isi.add(sp, BorderLayout.CENTER);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(isi);
        return kartu;
    }

    private JComponent buatKartuTagihan() {
        JPanel isi = new JPanel();
        isi.setOpaque(false);
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));

        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        kepala.add(UiUtil.judul("Rincian Tagihan"), BorderLayout.WEST);
        kepala.add(UiUtil.pil("Menunggu Pembayaran", false), BorderLayout.EAST);
        kepala.setAlignmentX(Component.LEFT_ALIGNMENT);
        kepala.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        isi.add(kepala);
        isi.add(Box.createVerticalStrut(10));

        lbNama.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbSub.setAlignmentX(Component.LEFT_ALIGNMENT);
        isi.add(lbNama);
        isi.add(Box.createVerticalStrut(3));
        isi.add(lbSub);
        isi.add(Box.createVerticalStrut(20));

        rincian.setAlignmentX(Component.LEFT_ALIGNMENT);
        isi.add(rincian);
        isi.add(Box.createVerticalStrut(16));

        JPanel total = new JPanel(new BorderLayout());
        total.setOpaque(false);
        total.setAlignmentX(Component.LEFT_ALIGNMENT);
        total.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        JLabel labelTotal = UiUtil.label("Total", 17f, Font.BOLD, Tema.TEKS);
        lbTotal.setFont(Tema.font(Font.BOLD, 30f));
        lbTotal.setForeground(Tema.TEKS);
        total.add(labelTotal, BorderLayout.WEST);
        total.add(lbTotal, BorderLayout.EAST);
        isi.add(total);
        isi.add(Box.createVerticalStrut(18));

        JPanel input = new JPanel(new GridBagLayout());
        input.setOpaque(false);
        input.setAlignmentX(Component.LEFT_ALIGNMENT);
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        g.weightx = 1.25;
        g.insets = new Insets(0, 0, 6, 16);
        input.add(UiUtil.label("Metode pembayaran", 13f, Font.PLAIN, Tema.REDUP), g);
        g.gridy = 1;
        g.insets = new Insets(0, 0, 14, 16);
        cbMetode.setPreferredSize(new Dimension(200, 44));
        input.add(cbMetode, g);

        g.gridy = 2;
        g.insets = new Insets(0, 0, 6, 16);
        input.add(UiUtil.label("Uang diterima", 13f, Font.PLAIN, Tema.REDUP), g);

        g.gridx = 1;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 6, 0);
        input.add(UiUtil.label("Kembalian", 13f, Font.PLAIN, Tema.REDUP), g);

        g.gridy = 3;
        g.gridx = 0;
        g.insets = new Insets(0, 0, 0, 16);
        tfBayar.setPreferredSize(new Dimension(200, 44));
        input.add(tfBayar, g);

        PanelKaca kotak = new PanelKaca(new BorderLayout());
        kotak.solid(new Color(0xE7EFFC));
        kotak.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));
        lbKembalian.setFont(Tema.font(Font.BOLD, 23f));
        lbKembalian.setForeground(Tema.TEKS);
        kotak.add(lbKembalian);
        kotak.setPreferredSize(new Dimension(180, 44));
        g.gridx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        input.add(kotak, g);
        isi.add(input);
        isi.add(Box.createVerticalStrut(18));

        JPanel tombol = new JPanel(new GridBagLayout());
        tombol.setOpaque(false);
        tombol.setAlignmentX(Component.LEFT_ALIGNMENT);
        GridBagConstraints tg = new GridBagConstraints();
        tg.gridy = 0;
        tg.fill = GridBagConstraints.HORIZONTAL;
        tg.gridx = 0;
        tg.weightx = 1;
        tg.insets = new Insets(0, 0, 0, 12);
        btnBayar.setPreferredSize(new Dimension(220, 44));
        tombol.add(btnBayar, tg);
        tg.gridx = 1;
        tg.weightx = 0;
        tg.insets = new Insets(0, 0, 0, 0);
        btnBatal.setPreferredSize(new Dimension(96, 44));
        tombol.add(btnBatal, tg);
        isi.add(tombol);
        isi.add(Box.createVerticalGlue());

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        kartu.add(isi);
        return kartu;
    }

    private void pilih(Kunjungan k) {
        terpilih = k;
        renderAntrean();
        tampilTagihan();
        cbMetode.setSelectedItem(MetodeBayar.CASH);
        tfBayar.setText("");
        tfBayar.requestFocusInWindow();
    }

    private void renderAntrean() {
        daftar.removeAll();
        lbJumlah.setText(data.size() + " pasien menunggu");
        for (Kunjungan k : data) {
            boolean aktif = terpilih != null && terpilih.getNomorAntrean().equals(k.getNomorAntrean());
            KartuAntrean kartu = new KartuAntrean(k, aktif);
            kartu.setAlignmentX(Component.LEFT_ALIGNMENT);
            daftar.add(kartu);
            daftar.add(Box.createVerticalStrut(10));
        }
        if (data.isEmpty()) {
            JLabel kosong = UiUtil.redup("Belum ada pasien menunggu pembayaran.", 12.5f);
            kosong.setBorder(BorderFactory.createEmptyBorder(12, 4, 0, 4));
            kosong.setAlignmentX(Component.LEFT_ALIGNMENT);
            daftar.add(kosong);
        }
        daftar.revalidate();
        daftar.repaint();
    }

    private final class KartuAntrean extends JPanel {
        private final Kunjungan k;
        private final boolean aktif;

        KartuAntrean(Kunjungan k, boolean aktif) {
            this.k = k;
            this.aktif = aktif;
            setOpaque(false);
            setLayout(new GridBagLayout());
            setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
            GridBagConstraints g = new GridBagConstraints();
            g.gridx = 0;
            g.anchor = GridBagConstraints.WEST;
            JLabel atas = UiUtil.label(k.getNomorAntrean() + " · " + k.getPasien().getNama(), 14f, Font.BOLD,
                    aktif ? Color.WHITE : Tema.TEKS);
            JLabel bawah = UiUtil.label(k.getPoli().getLabel() + " · " + k.getPasien().getJenisPasien()
                    + " · " + KlinikService.rupiah(k.getTotalTagihan()), 11.5f, Font.PLAIN,
                    aktif ? new Color(0xDCE8FB) : Tema.REDUP);
            g.gridy = 0;
            add(atas, g);
            g.gridy = 1;
            g.insets = new Insets(3, 0, 0, 0);
            add(bawah, g);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { pilih(k); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(aktif ? Tema.UTAMA : new Color(255, 255, 255, 235));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            if (!aktif) {
                g2.setColor(Tema.BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private void tampilTagihan() {
        rincian.removeAll();
        if (terpilih == null) {
            lbNama.setText("Pilih pasien");
            lbSub.setText("Pilih pasien dari antrean di kiri.");
            lbTotal.setText("Rp 0");
            lbKembalian.setText("Rp 0");
            btnBayar.setEnabled(false);
            rincian.revalidate();
            rincian.repaint();
            return;
        }
        Kunjungan k = terpilih;
        lbNama.setText(k.getPasien().getNama());
        lbSub.setText(k.getNomorAntrean() + " · " + k.getPasien().getNoRekamMedis());
        rincian.add(barisRincian("Jasa " + k.getPoli().getLabel(), k.getPoli().getTarif()));
        if (k.getPemeriksaan() != null) {
            for (ItemResep i : k.getPemeriksaan().getResep().getItems()) {
                rincian.add(barisRincian(i.getObat().getNama() + " × " + i.getJumlah(), i.getSubtotal()));
            }
        }
        if (k.getPotongan() > 0) {
            rincian.add(barisRincian("Potongan " + k.getPasien().getJenisPasien(), -k.getPotongan()));
        }
        lbTotal.setText(KlinikService.rupiah(k.getTotalTagihan()));
        btnBayar.setEnabled(true);
        hitungKembalian();
        rincian.revalidate();
        rincian.repaint();
    }

    private JComponent barisRincian(String teks, double nilai) {
        JPanel baris = new JPanel(new BorderLayout(12, 0));
        baris.setOpaque(false);
        baris.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xD7E3F7)),
                BorderFactory.createEmptyBorder(9, 0, 9, 0)));
        baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        JLabel kiri = UiUtil.label(teks, 13.5f, Font.PLAIN, Tema.TEKS);
        JLabel kanan = UiUtil.label(KlinikService.rupiah(nilai), 13.5f, Font.BOLD, Tema.TEKS);
        baris.add(kiri, BorderLayout.WEST);
        baris.add(kanan, BorderLayout.EAST);
        return baris;
    }

    private void hitungKembalian() {
        if (terpilih == null) {
            lbKembalian.setText("Rp 0");
            return;
        }
        double bayar = parseUang(tfBayar.getText());
        double kembali = bayar - terpilih.getTotalTagihan();
        lbKembalian.setForeground(kembali < 0 ? Tema.BAHAYA : Tema.TEKS);
        lbKembalian.setText(KlinikService.rupiah(Math.max(0, kembali)));
    }

    private static double parseUang(String teks) {
        String angka = teks == null ? "" : teks.replaceAll("[^0-9]", "");
        if (angka.isEmpty()) return 0;
        try {
            return Double.parseDouble(angka);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void bayar() {
        if (terpilih == null) {
            UiUtil.warn(this, "Pilih pasien dari antrean terlebih dahulu.");
            return;
        }
        double jumlah = parseUang(tfBayar.getText());
        try {
            Pembayaran p = service.bayar(terpilih, (MetodeBayar) cbMetode.getSelectedItem(), jumlah);
            String struk = service.buatStruk(terpilih);
            tampilStruk(struk, "Struk " + p.getKodeTransaksi());
            refresh();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
    }

    private void tampilStruk(String struk, String judul) {
        JTextArea area = new JTextArea(struk, 22, 46);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setBackground(Tema.SURFACE);
        area.setForeground(Tema.TEKS);
        area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(540, 430));
        JOptionPane.showMessageDialog(this, sp, judul, JOptionPane.PLAIN_MESSAGE);
    }

    private void batal() {
        terpilih = null;
        cbMetode.setSelectedItem(MetodeBayar.CASH);
        tfBayar.setText("");
        renderAntrean();
        tampilTagihan();
    }

    @Override public void refresh() {
        String nomorSebelumnya = terpilih == null ? null : terpilih.getNomorAntrean();
        data = new ArrayList<>(service.getKunjunganByStatus(Kunjungan.Status.MENUNGGU_PEMBAYARAN));
        int idx = -1;
        for (int i = 0; i < data.size(); i++)
            if (data.get(i).getNomorAntrean().equals(nomorSebelumnya)) idx = i;
        if (idx < 0 && !data.isEmpty()) idx = 0;
        terpilih = idx >= 0 ? data.get(idx) : null;
        renderAntrean();
        tampilTagihan();
    }
}
