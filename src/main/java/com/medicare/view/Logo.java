package com.medicare.view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** Logo Medicare dari berkas gambar di resources/img (ikon, tulisan, atau logo penuh dengan slogan). */
final class Logo extends JComponent {
    private final BufferedImage gambar; // sudah diperkecil sesuai ukuran tampil; null bila berkas tidak ada

    private Logo(String berkas, int lebar, int tinggi) {
        BufferedImage asli = muat(berkas);
        if (asli != null) {
            if (lebar <= 0) lebar = Math.round(tinggi * (float) asli.getWidth() / asli.getHeight());
            if (tinggi <= 0) tinggi = Math.round(lebar * (float) asli.getHeight() / asli.getWidth());
            gambar = skala(asli, lebar, tinggi);
        } else {
            gambar = null;
            if (lebar <= 0) lebar = tinggi;
            if (tinggi <= 0) tinggi = lebar;
        }
        setOpaque(false);
        Dimension d = new Dimension(lebar, tinggi);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
    }

    /** Ikon (orang, tanda tambah, detak jantung) setinggi {@code tinggi} piksel. */
    static Logo ikon(int tinggi) { return new Logo("logo_ikon.png", 0, tinggi); }

    /** Tulisan "Medicare" setinggi {@code tinggi} piksel. */
    static Logo kata(int tinggi) { return new Logo("logo_kata.png", 0, tinggi); }

    /** Logo lengkap dengan slogan selebar {@code lebar} piksel. */
    static Logo penuh(int lebar) { return new Logo("logo_penuh.png", lebar, 0); }

    private static BufferedImage muat(String berkas) {
        try (InputStream in = Logo.class.getResourceAsStream("/img/" + berkas)) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** Memperkecil bertahap (dibagi dua tiap langkah) supaya tepinya halus. */
    private static BufferedImage skala(BufferedImage src, int w, int h) {
        BufferedImage cur = src;
        int cw = src.getWidth(), ch = src.getHeight();
        while (cw / 2 >= w && ch / 2 >= h) { cw /= 2; ch /= 2; cur = langkah(cur, cw, ch); }
        return langkah(cur, w, h);
    }

    private static BufferedImage langkah(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (gambar != null) {
            g2.drawImage(gambar, 0, 0, null);
        } else { // cadangan bila berkas logo tidak ikut terbawa
            int u = Math.min(getWidth(), getHeight());
            g2.setColor(Tema.UTAMA);
            g2.fill(new RoundRectangle2D.Float(0, 0, u, u, u * .32f, u * .32f));
            g2.setColor(Color.WHITE);
            float t = u * .17f, p = u * .54f, o = (u - p) / 2f;
            g2.fill(new RoundRectangle2D.Float((u - t) / 2f, o, t, p, t * .6f, t * .6f));
            g2.fill(new RoundRectangle2D.Float(o, (u - t) / 2f, p, t, t * .6f, t * .6f));
        }
        g2.dispose();
    }
}
