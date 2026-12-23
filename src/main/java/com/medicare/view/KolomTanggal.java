package com.medicare.view;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Kolom tanggal dd/MM/yyyy dengan petunjuk dan ikon kalender kecil, dipakai di Riwayat dan Finance. */
final class KolomTanggal extends JTextField {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String petunjuk;
    private boolean tidakValid;

    KolomTanggal(String petunjuk) {
        this.petunjuk = petunjuk == null ? "dd/mm/yyyy" : petunjuk;
        setFont(Tema.font(Font.PLAIN, 13f));
        setBorder(BorderFactory.createCompoundBorder(
                new Tema.BorderIsian(),
                BorderFactory.createEmptyBorder(0, 0, 0, 30)));
        getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { segarkan(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { segarkan(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { segarkan(); }
            private void segarkan() {
                tidakValid = false;
                repaint();
            }
        });
    }

    /** Tanggal yang diketik; null bila kosong atau belum valid. */
    LocalDate getTanggal() {
        String teks = getText().trim();
        if (teks.isEmpty()) return null;
        try {
            return LocalDate.parse(teks, FORMAT);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** True bila kolom kosong atau berisi tanggal yang bisa dibaca. */
    boolean isKosongAtauValid() {
        return getText().trim().isEmpty() || getTanggal() != null;
    }

    void tandaiTidakValid() {
        tidakValid = true;
        repaint();
    }

    void setTanggal(LocalDate tanggal) {
        setText(tanggal == null ? "" : tanggal.format(FORMAT));
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Insets in = getInsets();

        if (getText().isEmpty()) {
            g2.setColor(new Color(0x7C93BE));
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int y = in.top + (getHeight() - in.top - in.bottom - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(petunjuk, in.left, y);
        }

        int x = getWidth() - 24;
        int y = getHeight() / 2 - 7;
        g2.setColor(tidakValid ? Tema.BAHAYA : Tema.REDUP);
        g2.setStroke(new BasicStroke(1.4f));
        g2.drawRoundRect(x, y, 15, 14, 3, 3);
        g2.drawLine(x, y + 4, x + 15, y + 4);
        g2.fillRect(x + 3, y - 2, 2, 4);
        g2.fillRect(x + 10, y - 2, 2, 4);
        g2.dispose();
    }
}
