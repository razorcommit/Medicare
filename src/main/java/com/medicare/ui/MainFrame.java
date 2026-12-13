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
            case FINANCE -> {
                tambahTab(tabs, "Laporan Laba Rugi", new LaporanLabaRugiPanel(service));
                tambahTab(tabs, "Riwayat Transaksi", new FinanceRiwayatPanel(service));
                tambahTab(tabs, "Pengeluaran", new PengeluaranPanel(service));
            }
        }
        tabs.addChangeListener(e -> {
            Refreshable r = UiUtil.cariRefreshable(tabs.getSelectedComponent());
            if (r != null) r.refresh();
        });
        Tema.rapikan(tabs);

        LatarKaca root = new LatarKaca(new BorderLayout(0, 0));
        JPanel atas = new JPanel(new BorderLayout());
        atas.setOpaque(false);
        atas.setBorder(BorderFactory.createEmptyBorder(18, 20, 0, 20));
        atas.add(buatHeader(service, user, tabs), BorderLayout.CENTER);
        root.add(atas, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
    }

    /** Untuk apoteker: tampilkan pop-up bila ada obat dengan stok menipis. Dipanggil setelah jendela tampil. */
    public void peringatanStokAwal() {
        java.util.List<com.medicare.model.Obat> menipis = service.getObatMenipis();
        if (menipis.isEmpty()) return;
        JLabel isi = new JLabel("<html><b>" + menipis.size() + " obat stok menipis.</b><br><br>"
                + PeringatanStok.teksLengkap(menipis).replace("<html>", "").replace("</html>", "")
                + "<br>Segera tambah stok agar resep tetap bisa dilayani.</html>");
        JOptionPane.showMessageDialog(this, isi, "Peringatan Stok Obat", JOptionPane.WARNING_MESSAGE);
    }

    /** Menambah tab; isi dibungkus agar bisa digulir bila jendela pendek, sehingga tidak ada yang tertutup. */
    private static void tambahTab(JTabbedPane tabs, String judul, JPanel isi) {
        isi.setBorder(BorderFactory.createEmptyBorder(14, 20, 20, 20));
        tabs.addTab(judul, UiUtil.gulir(isi));
    }

    private JComponent buatHeader(KlinikService service, User user, JTabbedPane tabs) {
        PanelKaca bar = new PanelKaca(new BorderLayout(14, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));

        JPanel merek = new JPanel(new BorderLayout(14, 0));
        merek.setOpaque(false);
        merek.add(Logo.ikon(46), BorderLayout.WEST);
        JLabel sub = new JLabel("Sistem Informasi Manajemen Klinik");
        sub.setFont(Tema.font(Font.PLAIN, 11.5f));
        sub.setForeground(Tema.REDUP);
        JPanel teks = new JPanel();
        teks.setOpaque(false);
        teks.setLayout(new BoxLayout(teks, BoxLayout.Y_AXIS));
        Logo kata = Logo.kata(22);
        kata.setAlignmentX(SwingConstants.CENTER);
        sub.setAlignmentX(SwingConstants.CENTER);
        teks.add(Box.createVerticalGlue());
        teks.add(kata);
        teks.add(Box.createVerticalStrut(4));
        teks.add(sub);
        teks.add(Box.createVerticalGlue());
        merek.add(teks, BorderLayout.CENTER);
        bar.add(merek, BorderLayout.WEST);

        JLabel who = new JLabel(user.getNamaTampil());
        who.setFont(Tema.font(Font.BOLD, 13f));
        who.setForeground(Tema.TEKS);
        JLabel peran = new JLabel(user.getRole().getLabel());
        peran.setFont(Tema.font(Font.PLAIN, 11.5f));
        peran.setForeground(Tema.REDUP);
        JPanel akun = new JPanel(new GridLayout(2, 1));
        akun.setOpaque(false);
        akun.add(who);
        akun.add(peran);

        JButton logout = Tema.sekunder(new JButton("Logout"));
        logout.addActionListener(e -> {
            new LoginFrame(service).setVisible(true);
            dispose();
        });
        JButton muatUlang = Tema.sekunder(new JButton("Muat Ulang"));
        muatUlang.setToolTipText("Ambil data terbaru dari database (mis. pendaftaran dari web)");
        muatUlang.addActionListener(e -> {
            if (!service.muatUlang()) {
                JOptionPane.showMessageDialog(this, "Tidak ada data yang bisa dimuat.",
                        "Muat Ulang", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Refreshable r = UiUtil.cariRefreshable(tabs.getSelectedComponent());
            if (r != null) r.refresh();
        });

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        kanan.setOpaque(false);
        kanan.add(akun);
        kanan.add(muatUlang);
        kanan.add(logout);
        bar.add(kanan, BorderLayout.EAST);
        return bar;
    }
}
