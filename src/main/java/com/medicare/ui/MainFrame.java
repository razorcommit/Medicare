package com.medicare.ui;

import com.medicare.model.User;
import com.medicare.service.KlinikService;

import javax.swing.*;
import java.awt.*;

/** Jendela utama: header, lalu tab yang tampil bergantung pada role user yang login. */
public class MainFrame extends JFrame {
    private final KlinikService service;

    public MainFrame(KlinikService service, User user) {
        super("MEDICORE - " + user.getRole().getLabel());
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1400, 840);
        setMinimumSize(new Dimension(1100, 640));
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        switch (user.getRole()) {
            case ADMIN -> {
                tambahTab(tabs, "Pendaftaran Pasien", new AdminPanel(service));
                tambahTab(tabs, "Jadwal & Pengganti Dokter", new JadwalDokterPanel(service));
                tambahTab(tabs, "Kelola Dokter", new KelolaDokterPanel(service));
                tambahTab(tabs, "Laporan Laba Rugi", new LaporanLabaRugiPanel(service));
                tambahTab(tabs, "Riwayat Transaksi", new RiwayatPanel(service));
            }
            case DOKTER -> tambahTab(tabs, "Pemeriksaan Pasien", new DokterPanel(service, user.getDokter()));
            case APOTEKER -> {
                tambahTab(tabs, "Resep Masuk", new ApotekPanel(service, user.getNamaTampil()));
                tambahTab(tabs, "Stok Obat", new StokObatPanel(service));
            }
            case KASIR -> {
                tambahTab(tabs, "Pembayaran", new KasirPanel(service));
                tambahTab(tabs, "Riwayat Transaksi", new RiwayatPanel(service));
            }
        }
        tabs.addChangeListener(e -> {
            Refreshable r = UiUtil.cariRefreshable(tabs.getSelectedComponent());
            if (r != null) r.refresh();
        });
        Tema.rapikan(tabs);

        setLayout(new BorderLayout());
        add(buatHeader(service, user), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        getContentPane().setBackground(Tema.BG);
    }

    /** Untuk apoteker: tampilkan pop-up bila ada obat dengan stok menipis. Dipanggil setelah jendela tampil. */
    public void peringatanStokAwal() {
        java.util.List<com.medicare.model.Obat> menipis = service.getObatMenipis();
        if (menipis.isEmpty()) return;
        JLabel isi = new JLabel("<html><b>" + menipis.size() + " obat stok menipis</b> (batas "
                + com.medicare.model.Obat.BATAS_MENIPIS + " atau kurang):<br><br>"
                + PeringatanStok.teksLengkap(menipis).replace("<html>", "").replace("</html>", "")
                + "<br>Segera tambah stok di tab Stok Obat.</html>");
        JOptionPane.showMessageDialog(this, isi, "Peringatan Stok Obat", JOptionPane.WARNING_MESSAGE);
    }

    /** Menambah tab; isi dibungkus agar bisa digulir bila jendela pendek, sehingga tidak ada yang tertutup. */
    private static void tambahTab(JTabbedPane tabs, String judul, JPanel isi) {
        isi.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));
        tabs.addTab(judul, UiUtil.gulir(isi));
    }

    private JComponent buatHeader(KlinikService service, User user) {
        JPanel bar = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, Tema.HEADER, getWidth(), 0, new Color(0x0E5A6E)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        JPanel merek = new JPanel(new BorderLayout(12, 0));
        merek.setOpaque(false);
        merek.add(new Logo(38), BorderLayout.WEST);
        JLabel nama = new JLabel("MEDICORE");
        nama.setFont(Tema.font(Font.BOLD, 18f));
        nama.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Sistem Informasi Manajemen Klinik");
        sub.setFont(Tema.font(Font.PLAIN, 11.5f));
        sub.setForeground(new Color(0xB6D7E0));
        JPanel teks = new JPanel(new GridLayout(2, 1, 0, 0));
        teks.setOpaque(false);
        teks.add(nama);
        teks.add(sub);
        merek.add(teks, BorderLayout.CENTER);
        bar.add(merek, BorderLayout.WEST);

        JLabel who = new JLabel(user.getNamaTampil());
        who.setFont(Tema.font(Font.BOLD, 13f));
        who.setForeground(Color.WHITE);
        JLabel peran = new JLabel(user.getRole().getLabel());
        peran.setFont(Tema.font(Font.PLAIN, 11.5f));
        peran.setForeground(new Color(0xB6D7E0));
        JPanel akun = new JPanel(new GridLayout(2, 1));
        akun.setOpaque(false);
        akun.add(who);
        akun.add(peran);

        JButton logout = Tema.ghost(new JButton("Logout"));
        logout.addActionListener(e -> {
            new LoginFrame(service).setVisible(true);
            dispose();
        });
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        kanan.setOpaque(false);
        kanan.add(akun);
        kanan.add(logout);
        bar.add(kanan, BorderLayout.EAST);
        return bar;
    }
}
