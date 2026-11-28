package com.medicare.ui;

import com.medicare.model.User;
import com.medicare.service.KlinikService;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    private final KlinikService service;
    private final JTextField tfUser = new JTextField(18);
    private final KolomPassword tfPass = new KolomPassword(18);

    public LoginFrame(KlinikService service) {
        super("MEDICORE - Login");
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel root = new JPanel(new GridLayout(1, 2));
        root.add(buatSisiMerek());
        root.add(buatSisiForm());
        setContentPane(root);
        setSize(820, 500);
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private JComponent buatSisiMerek() {
        JPanel p = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, Tema.HEADER, getWidth(), getHeight(), Tema.UTAMA));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 14));
                g2.fillOval(-90, getHeight() - 200, 320, 320);
                g2.fillOval(getWidth() - 150, -110, 280, 280);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        JPanel isi = new JPanel();
        isi.setOpaque(false);
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));

        Logo logo = new Logo(56);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        isi.add(logo);
        isi.add(Box.createVerticalStrut(18));
        isi.add(label("MEDICORE", 30f, Font.BOLD, Color.WHITE));
        isi.add(Box.createVerticalStrut(6));
        isi.add(label("Sistem Informasi Manajemen Klinik", 13.5f, Font.PLAIN, new Color(0xCDE6ED)));
        isi.add(Box.createVerticalStrut(30));
        for (String s : new String[]{"Pendaftaran & antrean pasien", "Pemeriksaan dan resep dokter",
                "Pelayanan obat & stok apotek", "Pembayaran dan riwayat transaksi"}) {
            isi.add(label("✓  " + s, 13f, Font.PLAIN, Color.WHITE));
            isi.add(Box.createVerticalStrut(9));
        }
        p.add(isi);
        return p;
    }

    private JLabel label(String t, float size, int gaya, Color warna) {
        JLabel l = new JLabel(t);
        l.setFont(Tema.font(gaya, size));
        l.setForeground(warna);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JComponent buatSisiForm() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Tema.SURFACE);
        JPanel f = new JPanel();
        f.setOpaque(false);
        f.setLayout(new BoxLayout(f, BoxLayout.Y_AXIS));

        f.add(label("Selamat datang", 24f, Font.BOLD, Tema.TEKS));
        f.add(Box.createVerticalStrut(4));
        f.add(label("Masuk untuk melanjutkan ke MEDICORE", 13f, Font.PLAIN, Tema.REDUP));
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
        f.add(Box.createVerticalStrut(22));

        String statusDb = service.isMenggunakanDatabase()
                ? "<br><span style='color:#16A34A'>● Database SQLite Aktif (medicare.db)</span>"
                : "<br><span style='color:#D97706'>● Penyimpanan Cadangan (File .dat)</span>";
        JLabel hint = new JLabel("<html><span style='color:#64748B'>Akun demo: <b>admin</b>/admin123, <b>sari</b>/dokter123,"
                + "<br><b>apoteker</b>/apoteker123, <b>kasir</b>/kasir123</span>" + statusDb + "</html>");
        hint.setFont(Tema.font(Font.PLAIN, 12f));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.add(hint);

        f.setPreferredSize(new Dimension(320, 410));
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
        User u = service.login(tfUser.getText().trim(), new String(tfPass.getPassword()));
        if (u == null) {
            UiUtil.warn(this, "Username atau password salah.");
            tfPass.setText("");
            return;
        }
        MainFrame mf = new MainFrame(service, u);
        mf.setVisible(true);
        if (u.getRole() == com.medicare.model.Role.APOTEKER) SwingUtilities.invokeLater(mf::peringatanStokAwal);
        dispose();
    }
}
