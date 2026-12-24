package com.medicare.view;

import com.medicare.model.Obat;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Spanduk peringatan stok obat menipis; hanya tampil bila ada obat dengan stok &lt;= batas. */
final class PeringatanStok extends JPanel {
    private static final Color LATAR = new Color(0xDCE8FB);
    private static final Color GARIS = new Color(0x9DB6E4);
    private static final Color TEKS = new Color(0x0B2A5B);

    /** Segitiga peringatan kecil, sama seperti ikon pada rancangan. */
    private static final Icon IKON = new Icon() {
        @Override public int getIconWidth() { return 20; }
        @Override public int getIconHeight() { return 20; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            Path2D.Float segitiga = new Path2D.Float();
            segitiga.moveTo(x + 10, y + 1.5);
            segitiga.lineTo(x + 19, y + 17.5);
            segitiga.lineTo(x + 1, y + 17.5);
            segitiga.closePath();
            g2.setColor(Tema.UTAMA);
            g2.fill(segitiga);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x + 10, y + 6, x + 10, y + 11);
            g2.fillOval(x + 9, y + 13, 2, 2);
            g2.dispose();
        }
    };

    private final JLabel isi = new JLabel();

    PeringatanStok() {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        isi.setFont(Tema.font(Font.BOLD, 13f));
        isi.setForeground(TEKS);
        isi.setIcon(IKON);
        isi.setIconTextGap(10);
        add(isi, BorderLayout.CENTER);
        setVisible(false);
    }

    void perbarui(List<Obat> menipis) {
        if (menipis.isEmpty()) { setVisible(false); return; }
        isi.setText(menipis.size() + " obat stok menipis. Segera tambah stok agar resep tetap bisa dilayani.");
        isi.setToolTipText(teksLengkap(menipis));
        setVisible(true);
    }

    /** Daftar lengkap untuk tooltip dan dialog peringatan. */
    static String teksLengkap(List<Obat> menipis) {
        StringBuilder sb = new StringBuilder("<html>");
        for (Obat o : menipis)
            sb.append("• ").append(esc(o.getNama())).append(": ")
              .append(o.isHabis() ? "HABIS" : o.getStok() + " " + esc(o.getSatuan())).append("<br>");
        return sb.append("</html>").toString();
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;"); }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D.Float b = new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1, getHeight() - 1, 12, 12);
        g2.setColor(LATAR);
        g2.fill(b);
        g2.setColor(GARIS);
        g2.draw(b);
        g2.dispose();
    }
}
