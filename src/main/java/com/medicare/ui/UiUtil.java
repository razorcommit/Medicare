package com.medicare.ui;

import com.medicare.model.Kunjungan;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

final class UiUtil {
    private UiUtil() {}

    /** Pembungkus yang ikut lebar jendela, tetapi tingginya bisa digulir bila jendela lebih pendek dari isi. */
    private static final class Gulir extends JPanel implements Scrollable {
        Gulir(JComponent isi) { super(new BorderLayout()); add(isi, BorderLayout.CENTER); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(48, r.height - 48); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport vp && vp.getHeight() >= getPreferredSize().height;
        }
    }

    /** Membungkus isi tab agar bisa digulir vertikal pada jendela yang pendek. */
    static JScrollPane gulir(JComponent isi) {
        JScrollPane sp = new JScrollPane(new Gulir(isi), ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getVerticalScrollBar().setUnitIncrement(24);
        return sp;
    }

    /** Mencari panel Refreshable di dalam tab (yang mungkin dibungkus gulir). */
    static Refreshable cariRefreshable(Component c) {
        if (c instanceof Refreshable r) return r;
        if (c instanceof JScrollPane sp && sp.getViewport().getView() instanceof Container v) {
            for (Component k : v.getComponents()) if (k instanceof Refreshable r) return r;
        }
        return null;
    }

    static void warn(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Peringatan", JOptionPane.WARNING_MESSAGE);
    }

    static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Informasi", JOptionPane.INFORMATION_MESSAGE);
    }

    static DefaultTableModel model(String... kolom) {
        return new DefaultTableModel(kolom, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    /** Mengatur lebar awal kolom tabel (px). */
    static void lebar(JTable t, int... w) {
        for (int i = 0; i < w.length && i < t.getColumnCount(); i++) t.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
    }

    static JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setRowHeight(36);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setShowHorizontalLines(true);
        t.setShowVerticalLines(false);
        t.setGridColor(new Color(0xEDF1F5));
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setFillsViewportHeight(true);
        t.setFocusable(true);
        t.setDefaultRenderer(Object.class, new Sel());
        t.setDefaultRenderer(Kunjungan.Status.class, new Sel());
        JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(100, 38));
        h.setDefaultRenderer(new Header());
        return t;
    }

    /** Sel tabel: padding lega; kolom Status tampil sebagai lencana berwarna. */
    private static final class Sel extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            super.getTableCellRendererComponent(t, v, sel, false, r, c);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            setForeground(Tema.TEKS);
            setBackground(sel ? Tema.UTAMA_LEMBUT : Tema.SURFACE);
            setFont(Tema.font(Font.PLAIN, 13f));
            if (v instanceof Kunjungan.Status s) return new Lencana(s, sel);
            return this;
        }
    }

    private static final class Header extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            super.getTableCellRendererComponent(t, v, false, false, r, c);
            setText(v == null ? "" : v.toString().toUpperCase());
            setFont(Tema.font(Font.BOLD, 11.5f));
            setForeground(Tema.REDUP);
            setBackground(new Color(0xF1F5F9));
            setOpaque(true);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.BORDER), new EmptyBorder(0, 12, 0, 12)));
            return this;
        }
    }

    /** Lencana status kunjungan; warna mengikuti legenda di flowchart. */
    private static final class Lencana extends JPanel {
        private final Kunjungan.Status status;
        private final boolean terpilih;

        Lencana(Kunjungan.Status s, boolean terpilih) {
            this.status = s;
            this.terpilih = terpilih;
            setOpaque(true);
        }

        private Color warna() {
            return switch (status) {
                case MENUNGGU_PEMERIKSAAN -> new Color(0xD97706);
                case MENUNGGU_APOTEK -> new Color(0x2563EB);
                case MENUNGGU_PEMBAYARAN -> new Color(0x7C3AED);
                case SELESAI -> new Color(0x16A34A);
            };
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(terpilih ? Tema.UTAMA_LEMBUT : Tema.SURFACE);
            g2.fillRect(0, 0, getWidth(), getHeight());
            Color w = warna();
            g2.setFont(Tema.font(Font.BOLD, 11.5f));
            FontMetrics fm = g2.getFontMetrics();
            String t = status.toString();
            int lebar = fm.stringWidth(t) + 28, tinggi = 24;
            int x = 12, y = (getHeight() - tinggi) / 2;
            g2.setColor(new Color(w.getRed(), w.getGreen(), w.getBlue(), 28));
            g2.fill(new RoundRectangle2D.Float(x, y, lebar, tinggi, tinggi, tinggi));
            g2.setColor(w);
            g2.fillOval(x + 9, y + tinggi / 2 - 3, 6, 6);
            g2.drawString(t, x + 20, y + (tinggi - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}
