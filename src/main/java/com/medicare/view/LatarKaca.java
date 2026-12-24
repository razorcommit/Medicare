package com.medicare.view;

import javax.swing.*;
import java.awt.*;

/** Latar jendela bergradasi biru lembut; kartu "kaca" (PanelKaca) tampil di atasnya. */
final class LatarKaca extends JPanel {
    LatarKaca(LayoutManager layout) {
        super(layout);
        setOpaque(true);
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        int w = getWidth(), h = getHeight();
        g2.setPaint(new LinearGradientPaint(0, 0, w, h, new float[]{0f, .55f, 1f},
                new Color[]{new Color(0xEEF4FE), new Color(0xD3E3FB), new Color(0xB9D0F6)}));
        g2.fillRect(0, 0, w, h);
        g2.dispose();
    }
}
