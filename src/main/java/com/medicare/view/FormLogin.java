package com.medicare.view;

import com.medicare.model.Pengguna;
import com.medicare.model.Role;
import com.medicare.model.User;
import com.medicare.service.AuthService;
import com.medicare.service.KlinikService;

import javax.swing.*;
import java.awt.*;

/**
 * Gerbang masuk aplikasi dengan tampilan login asli MEDICORE
 * (logo, gradasi biru muda, kartu masuk, dan daftar akun demo).
 * Akun admin/kasir diperiksa ke tabel pengguna lewat AuthService;
 * akun demo lain (dokter, apoteker, finance) diperiksa ke data aplikasi.
 */
public class FormLogin extends JFrame {
    private final KlinikService service;
    private final AuthService authService = new AuthService();
    private final JTextField tfUser = UiUtil.kolomCari(18, "Contoh: admin");
    private final KolomPassword tfPass = new KolomPassword(18, "Masukkan password");

    public FormLogin(KlinikService service) {
        super("Medicare - Login");
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        LatarKaca root = new LatarKaca(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.weightx = 1;
        g.weighty = 1;
        g.fill = GridBagConstraints.NONE;
        g.anchor = GridBagConstraints.CENTER;
        root.add(buatIsiTengah(), g);
        setContentPane(root);
        setSize(920, 560);
        setResizable(false);
        setLocationRelativeTo(null);
    }

    /**
     * Baris isi login: blok merek dan kartu masuk disusun sebagai satu kelompok.
     * Kelompok ini diletakkan tepat di tengah jendela, sehingga sisa ruang kiri dan
     * kanan selalu sama besar.
     */
    private JComponent buatIsiTengah() {
        JPanel baris = new JPanel(new GridBagLayout());
        baris.setOpaque(false);

        GridBagConstraints b = new GridBagConstraints();
        b.gridy = 0;
        b.anchor = GridBagConstraints.CENTER;

        b.gridx = 0;
        b.insets = new Insets(0, 0, 0, 0);
        baris.add(buatSisiMerek(), b);

        b.gridx = 1;
        b.insets = new Insets(0, 58, 0, 0);
        baris.add(buatSisiForm(), b);
        return baris;
    }

    private JComponent buatSisiMerek() {
        JPanel isi = new JPanel();
        isi.setOpaque(false);
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));

        Logo logo = Logo.penuh(310);
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        isi.add(logo);
        isi.add(Box.createVerticalStrut(26));

        // Daftar fitur dibuat sebagai satu blok tersendiri, lalu blok itu dipusatkan
        // di bawah logo. Barisnya sendiri tetap rata kiri agar mudah dibaca.
        JPanel fiturPanel = new JPanel();
        fiturPanel.setOpaque(false);
        fiturPanel.setLayout(new BoxLayout(fiturPanel, BoxLayout.Y_AXIS));
        fiturPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        String[] fitur = {"Pendaftaran dan antrean pasien", "Pemeriksaan dan resep dokter",
                "Pelayanan obat dan stok apotek", "Pembayaran dan riwayat transaksi",
                "Laporan keuangan klinik"};
        IkonFitur.Jenis[] ikon = IkonFitur.Jenis.values();
        for (int i = 0; i < fitur.length; i++) {
            JLabel l = label(fitur[i], 14f, Font.BOLD, Tema.TEKS);
            l.setIcon(new IkonFitur(ikon[i], 34));
            l.setIconTextGap(14);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            fiturPanel.add(l);
            fiturPanel.add(Box.createVerticalStrut(i == fitur.length - 1 ? 0 : 12));
        }
        fiturPanel.setMaximumSize(fiturPanel.getPreferredSize());
        isi.add(fiturPanel);
        return isi;
    }

    private JLabel label(String t, float size, int gaya, Color warna) {
        JLabel l = new JLabel(t);
        l.setFont(Tema.font(gaya, size));
        l.setForeground(warna);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JComponent buatSisiForm() {
        PanelKaca p = new PanelKaca(new GridBagLayout());
        JPanel f = new JPanel();
        f.setOpaque(false);
        f.setLayout(new BoxLayout(f, BoxLayout.Y_AXIS));

        f.add(label("Masuk", 25f, Font.BOLD, Tema.TEKS));
        f.add(Box.createVerticalStrut(4));
        f.add(label("Gunakan akun sesuai peran Anda.", 13f, Font.PLAIN, Tema.REDUP));
        f.add(Box.createVerticalStrut(24));
        f.add(label("Username", 12.5f, Font.BOLD, Tema.TEKS));
        f.add(Box.createVerticalStrut(6));
        tfUser.setAlignmentX(Component.LEFT_ALIGNMENT);
        tfUser.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        f.add(tfUser);
        f.add(Box.createVerticalStrut(14));
        f.add(label("Password", 12.5f, Font.BOLD, Tema.TEKS));
        f.add(Box.createVerticalStrut(6));
        tfPass.setAlignmentX(Component.LEFT_ALIGNMENT);
        tfPass.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        f.add(tfPass);
        f.add(Box.createVerticalStrut(8));

        JLabel lupa = new JLabel("Lupa password?");
        lupa.setFont(Tema.font(Font.BOLD, 12.5f));
        lupa.setForeground(Tema.UTAMA);
        lupa.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lupa.setAlignmentX(Component.LEFT_ALIGNMENT);
        lupa.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { bukaLupaPassword(); }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { lupa.setForeground(Tema.UTAMA_GELAP); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { lupa.setForeground(Tema.UTAMA); }
        });
        f.add(lupa);
        f.add(Box.createVerticalStrut(18));

        JButton btn = new JButton("Login");
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, Tema.TINGGI_KONTROL));
        f.add(btn);
        f.add(Box.createVerticalStrut(18));

        PanelKaca demo = new PanelKaca(new BorderLayout(0, 5));
        demo.solid(new Color(0xE9F1FC));
        demo.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        demo.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel judulDemo = label("Akun demo", 12f, Font.PLAIN, Tema.REDUP);
        JLabel isiDemo = new JLabel("<html><span style='color:#0B2A5B'>"
                + "<b>admin</b> / admin123 &nbsp;·&nbsp; <b>sari</b> / dokter123<br>"
                + "<b>apoteker</b> / apoteker123 &nbsp;·&nbsp; <b>kasir</b> / kasir123<br>"
                + "<b>finance</b> / finance123</span></html>");
        isiDemo.setFont(Tema.font(Font.PLAIN, 12f));
        demo.add(judulDemo, BorderLayout.NORTH);
        demo.add(isiDemo, BorderLayout.CENTER);
        f.add(demo);

        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        Dimension ukuranIsi = f.getPreferredSize();
        f.setPreferredSize(new Dimension(330, ukuranIsi.height));
        p.setBorder(BorderFactory.createEmptyBorder(28, 36, 28, 36));
        p.add(f);

        btn.addActionListener(e -> login());
        tfPass.addActionListener(e -> login());
        getRootPane().setDefaultButton(btn);
        return p;
    }

    private void bukaLupaPassword() {
        new LupaPasswordDialog(this, service, tfUser.getText().trim(), user -> {
            tfUser.setText(user);
            tfPass.setText("");
            tfPass.requestFocusInWindow();
        }).setVisible(true);
    }

    private void login() {
        String username = tfUser.getText().trim();
        String password = new String(tfPass.getPassword());

        // Akun pada tabel pengguna (admin/kasir) wajib cocok dengan tabel
        // pengguna; akun demo lain tidak ada di tabel itu, jadi diperiksa
        // ke data aplikasi saja.
        Pengguna pengguna = authService.loginPengguna(username, password);
        if (pengguna == null && authService.adaPengguna(username)) {
            UiUtil.warn(this, "Username atau password salah.");
            tfPass.setText("");
            return;
        }
        User u = service.login(username, password);
        if (u == null && pengguna != null) {
            // Akun hasil Kelola Pengguna yang belum ada di data aplikasi:
            // buka jendela utama dengan peran dari tabel pengguna.
            Role peran = pengguna.isAdmin() ? Role.ADMIN : Role.KASIR;
            u = new User(pengguna.getUsername(), password, pengguna.getNama(), peran, null);
        }
        if (u == null) {
            UiUtil.warn(this, "Username atau password salah.");
            tfPass.setText("");
            return;
        }
        MainFrame mf = pengguna != null
                ? new MainFrame(service, u, pengguna)
                : new MainFrame(service, u);
        mf.setVisible(true);
        if (u.getRole() == Role.APOTEKER) SwingUtilities.invokeLater(mf::peringatanStokAwal);
        dispose();
    }
}
