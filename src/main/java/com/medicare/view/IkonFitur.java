package com.medicare.view;

import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.*;

/** Ikon kecil yang digambar dengan Java2D (tanpa file gambar dan tanpa bergantung pada huruf/emoji di komputer). */
public final class IkonFitur implements Icon {
    public enum Jenis { PENDAFTARAN, PEMERIKSAAN, OBAT, PEMBAYARAN, KEUANGAN }

    private final Jenis jenis;
    private final int ukuran;

    public IkonFitur(Jenis jenis, int ukuran) { this.jenis = jenis; this.ukuran = ukuran; }

    @Override public int getIconWidth() { return ukuran; }
    @Override public int getIconHeight() { return ukuran; }

    @Override public void paintIcon(Component c, Graphics g0, int x, int y) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(x, y);
        double s = ukuran;
        g.setColor(new Color(255, 255, 255, 190));
        g.fill(new RoundRectangle2D.Double(0, 0, s, s, s * 0.32, s * 0.32));
        g.setColor(Tema.UTAMA);
        g.setStroke(new BasicStroke((float) (s * 0.075), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.translate(s * 0.5, s * 0.5);
        g.scale(s / 28.0, s / 28.0); // gambar pada kanvas 28x28 berpusat di (0,0)
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (jenis) {
            case PENDAFTARAN -> { // papan klip dengan daftar
                g.draw(new RoundRectangle2D.Double(-6.5, -8, 13, 16, 3, 3));
                g.fill(new RoundRectangle2D.Double(-3, -10, 6, 4, 2, 2));
                g.draw(new Line2D.Double(-3, -1, 3, -1));
                g.draw(new Line2D.Double(-3, 2.5, 3, 2.5));
                g.draw(new Line2D.Double(-3, 6, 0.5, 6));
            }
            case PEMERIKSAAN -> { // detak jantung (EKG)
                Path2D.Double p = new Path2D.Double();
                p.moveTo(-10, 1);
                p.lineTo(-5, 1); p.lineTo(-3, -6); p.lineTo(0, 8); p.lineTo(3, -3); p.lineTo(4.5, 1); p.lineTo(10, 1);
                g.draw(p);
            }
            case OBAT -> { // kapsul miring
                g.rotate(Math.toRadians(-40));
                g.draw(new RoundRectangle2D.Double(-10, -4.5, 20, 9, 9, 9));
                g.draw(new Line2D.Double(0, -4.5, 0, 4.5));
                g.fill(new Arc2D.Double(-10, -4.5, 9, 9, 90, 180, Arc2D.CHORD));
            }
            case PEMBAYARAN -> { // uang kertas
                g.draw(new RoundRectangle2D.Double(-10, -6, 20, 12, 3, 3));
                g.draw(new Ellipse2D.Double(-3, -3, 6, 6));
                g.fill(new Ellipse2D.Double(-7.6, -0.9, 1.8, 1.8));
                g.fill(new Ellipse2D.Double(5.8, -0.9, 1.8, 1.8));
            }
            case KEUANGAN -> { // diagram batang naik
                g.draw(new Line2D.Double(-9, 9, 9, 9));
                g.draw(new Line2D.Double(-9, 9, -9, -9));
                g.fill(new RoundRectangle2D.Double(-6, 2, 4.5, 7, 1, 1));
                g.fill(new RoundRectangle2D.Double(-1, -2, 4.5, 11, 1, 1));
                g.fill(new RoundRectangle2D.Double(4, -7, 4.5, 16, 1, 1));
            }
        }
        g.dispose();
    }
}
