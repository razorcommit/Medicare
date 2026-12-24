package com.medicare.view;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** Panel membulat berlapis putih tembus pandang (efek kaca) dengan tepi putih tipis. */
final class PanelKaca extends JPanel {
    private Color isi = Tema.GLASS;
    private Color tepi = Tema.GLASS_TEPI;

    PanelKaca(LayoutManager layout) {
        super(layout);
        setOpaque(false);
        setBackground(Tema.ISI_KARTU);
    }

    /** Mengganti isi panel dengan warna solid (mis. kartu laba bersih). */
    PanelKaca solid(Color warna) {
        isi = warna;
        tepi = warna;
        return this;
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        RoundRectangle2D.Float b = new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1, getHeight() - 1, 22, 22);
        g2.setColor(isi);
        g2.fill(b);
        g2.setColor(tepi);
        g2.draw(b);
        g2.dispose();
        super.paintComponent(g);
    }
}
