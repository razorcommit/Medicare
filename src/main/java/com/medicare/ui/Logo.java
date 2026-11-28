package com.medicare.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** Logo MEDICORE: kotak membulat dengan tanda tambah medis. */
final class Logo extends JComponent {
    private final int ukuran;

    Logo(int ukuran) {
        this.ukuran = ukuran;
        setOpaque(false);
        setPreferredSize(new Dimension(ukuran, ukuran));
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(255, 255, 255, 38));
        g2.fill(new RoundRectangle2D.Float(0, 0, ukuran, ukuran, ukuran * .32f, ukuran * .32f));
        g2.setColor(Color.WHITE);
        float t = ukuran * .17f, p = ukuran * .54f, o = (ukuran - p) / 2f;
        g2.fill(new RoundRectangle2D.Float((ukuran - t) / 2f, o, t, p, t * .6f, t * .6f));
        g2.fill(new RoundRectangle2D.Float(o, (ukuran - t) / 2f, p, t, t * .6f, t * .6f));
        g2.dispose();
    }
}
