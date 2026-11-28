package com.medicare.ui;

import com.medicare.model.Obat;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Spanduk peringatan stok obat menipis; hanya tampil bila ada obat dengan stok &lt;= batas. */
final class PeringatanStok extends JPanel {
    private static final Color LATAR = new Color(0xFFF6E5);
    private static final Color GARIS = new Color(0xF2C36B);
    private static final Color TEKS = new Color(0x8A4B00);

    private final JLabel isi = new JLabel();

    PeringatanStok() {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        isi.setFont(Tema.font(Font.BOLD, 13f));
        isi.setForeground(TEKS);
        add(isi, BorderLayout.CENTER);
        setVisible(false);
    }

    void perbarui(List<Obat> menipis) {
        if (menipis.isEmpty()) { setVisible(false); return; }
        StringBuilder sb = new StringBuilder("<html>⚠  <b>Stok obat menipis</b> (batas " + Obat.BATAS_MENIPIS + "): ");
        int tampil = Math.min(3, menipis.size());
        for (int i = 0; i < tampil; i++) {
            Obat o = menipis.get(i);
            if (i > 0) sb.append(", ");
            sb.append(esc(o.getNama())).append(" (").append(o.isHabis() ? "habis" : o.getStok() + " " + esc(o.getSatuan())).append(")");
        }
        if (menipis.size() > tampil) sb.append(" dan ").append(menipis.size() - tampil).append(" lainnya");
        sb.append(".</html>");
        isi.setText(sb.toString());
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
        Color luar = getParent() != null ? getParent().getBackground() : Tema.BG;
        g2.setColor(luar);
        g2.fillRect(0, 0, getWidth(), getHeight());
        RoundRectangle2D.Float b = new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1, getHeight() - 1, 12, 12);
        g2.setColor(LATAR);
        g2.fill(b);
        g2.setColor(GARIS);
        g2.draw(b);
        g2.dispose();
    }
}
