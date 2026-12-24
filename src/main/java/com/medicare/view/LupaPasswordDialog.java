package com.medicare.view;

import com.medicare.service.KlinikService;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/**
 * Dialog lupa password untuk dokter, apoteker, dan kasir.
 * Verifikasi identitas memakai username + NIK yang terdaftar, lalu pengguna menentukan password baru sendiri.
 */
final class LupaPasswordDialog extends JDialog {
    private final KlinikService service;
    private final Consumer<String> setelahBerhasil;
    private final JTextField tfUser = new JTextField(20);
    private final JTextField tfNik = new JTextField(20);
    private final KolomPassword pfBaru = new KolomPassword(20);
    private final KolomPassword pfUlang = new KolomPassword(20);

    LupaPasswordDialog(Window pemilik, KlinikService service, String usernameAwal, Consumer<String> setelahBerhasil) {
        super(pemilik, "Lupa Password", ModalityType.APPLICATION_MODAL);
        this.service = service;
        this.setelahBerhasil = setelahBerhasil;
        tfUser.setText(usernameAwal == null ? "" : usernameAwal);

        JPanel isi = new JPanel();
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));
        isi.setBackground(Tema.SURFACE);
        isi.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));

        isi.add(teks("Atur ulang password", 20f, Font.BOLD, Tema.TEKS));
        isi.add(Box.createVerticalStrut(4));
        isi.add(teks("<html>Untuk dokter, apoteker, dan kasir. Masukkan username dan NIK<br>yang terdaftar, lalu buat password baru.</html>",
                12.5f, Font.PLAIN, Tema.REDUP));
        isi.add(Box.createVerticalStrut(18));
        tambah(isi, "Username", tfUser);
        tambah(isi, "NIK (16 digit)", tfNik);
        tambah(isi, "Password baru (min. 6 karakter)", pfBaru);
        tambah(isi, "Ulangi password baru", pfUlang);
        isi.add(Box.createVerticalStrut(6));

        JButton simpan = new JButton("Simpan Password Baru");
        JButton batal = Tema.sekunder(new JButton("Batal"));
        JPanel tombol = new JPanel(new GridLayout(1, 2, 10, 0));
        tombol.setOpaque(false);
        tombol.add(batal);
        tombol.add(simpan);
        tombol.setAlignmentX(Component.LEFT_ALIGNMENT);
        tombol.setMaximumSize(new Dimension(Integer.MAX_VALUE, Tema.TINGGI_KONTROL));
        isi.add(tombol);

        simpan.addActionListener(e -> simpan());
        batal.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(simpan);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setContentPane(isi);
        pack();
        setResizable(false);
        setLocationRelativeTo(pemilik);
    }

    private static JLabel teks(String t, float ukuran, int gaya, Color warna) {
        JLabel l = new JLabel(t);
        l.setFont(Tema.font(gaya, ukuran));
        l.setForeground(warna);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static void tambah(JPanel p, String label, JComponent field) {
        p.add(teks(label, 12.5f, Font.BOLD, Tema.TEKS));
        p.add(Box.createVerticalStrut(5));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        p.add(field);
        p.add(Box.createVerticalStrut(12));
    }

    private void simpan() {
        String baru = new String(pfBaru.getPassword());
        if (!baru.equals(new String(pfUlang.getPassword()))) {
            UiUtil.warn(this, "Konfirmasi password tidak sama. Gunakan ikon mata untuk memeriksa ketikan Anda.");
            return;
        }
        try {
            service.resetPasswordMandiri(tfUser.getText(), tfNik.getText(), baru);
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
            return;
        }
        UiUtil.info(this, "Password berhasil diganti. Silakan login dengan password baru.");
        String user = tfUser.getText().trim();
        dispose();
        if (setelahBerhasil != null) setelahBerhasil.accept(user);
    }
}
