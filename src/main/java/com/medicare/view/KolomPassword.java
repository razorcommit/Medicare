package com.medicare.view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

/**
 * Kolom password dengan ikon mata di sisi kanan. Klik ikon untuk menampilkan / menyembunyikan
 * password yang diketik, supaya pengguna bisa memastikan isiannya benar.
 */
final class KolomPassword extends JPasswordField {
    private static final int UKURAN_IKON = 28;
    private static final int PADDING_KANAN = 6;

    private final char echoSembunyi;
    private final Mata mata = new Mata();
    private boolean tampil;
    private String petunjuk = "";

    KolomPassword(int kolom) {
        super(kolom);
        echoSembunyi = getEchoChar();
        setBorder(BorderFactory.createCompoundBorder(
                new Tema.BorderIsian(),
                BorderFactory.createEmptyBorder(0, 0, 0, UKURAN_IKON + PADDING_KANAN)));
        add(mata);
    }

    KolomPassword(int kolom, String petunjuk) {
        this(kolom);
        setPetunjuk(petunjuk);
    }

    void setPetunjuk(String petunjuk) {
        this.petunjuk = petunjuk == null ? "" : petunjuk;
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (!petunjuk.isEmpty() && getPassword().length == 0 && !isFocusOwner()) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(new Color(0x8A9BB8));
            g2.setFont(getFont());
            Insets in = getInsets();
            FontMetrics fm = g2.getFontMetrics();
            int y = in.top + (getHeight() - in.top - in.bottom - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(petunjuk, in.left + 1, y);
            g2.dispose();
        }
    }

    boolean isTampil() { return tampil; }

    /** true = password terlihat, false = disamarkan. */
    void setTampil(boolean tampil) {
        this.tampil = tampil;
        setEchoChar(tampil ? (char) 0 : echoSembunyi);
        mata.setToolTipText(tampil ? "Sembunyikan password" : "Tampilkan password");
        mata.repaint();
        repaint();
    }

    @Override public void doLayout() {
        super.doLayout();
        mata.setBounds(getWidth() - UKURAN_IKON - PADDING_KANAN, (getHeight() - UKURAN_IKON) / 2,
                UKURAN_IKON, UKURAN_IKON);
    }

    /** Ikon mata: terbuka (teal) saat password terlihat, tercoret (abu-abu) saat disembunyikan. */
    private final class Mata extends JComponent {
        private boolean hover;

        Mata() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFocusable(false);
            setToolTipText("Tampilkan password");
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    setTampil(!tampil);
                    KolomPassword.this.requestFocusInWindow();
                }
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            Color warna = tampil ? Tema.UTAMA : (hover ? Tema.TEKS : Tema.REDUP);
            g2.setColor(warna);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            Path2D kelopak = new Path2D.Float();
            kelopak.moveTo(cx - 9, cy);
            kelopak.quadTo(cx, cy - 10, cx + 9, cy);
            kelopak.quadTo(cx, cy + 10, cx - 9, cy);
            g2.draw(kelopak);
            g2.fill(new java.awt.geom.Ellipse2D.Float(cx - 3, cy - 3, 6, 6));

            if (!tampil) { // coretan: password disembunyikan
                Color latar = KolomPassword.this.getBackground();
                g2.setColor(latar);
                g2.setStroke(new BasicStroke(4.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine((int) (cx - 8), (int) (cy + 8), (int) (cx + 8), (int) (cy - 8));
                g2.setColor(warna);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine((int) (cx - 8), (int) (cy + 8), (int) (cx + 8), (int) (cy - 8));
            }
            g2.dispose();
        }
    }
}
