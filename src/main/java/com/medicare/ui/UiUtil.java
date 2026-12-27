package com.medicare.ui;

import com.medicare.model.Kunjungan;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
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
        sp.setOpaque(false); // latar gradasi jendela tetap terlihat di balik kartu kaca
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        sp.getVerticalScrollBar().setUnitIncrement(30);
        sp.setWheelScrollingEnabled(true);
        pasangGulirBersarang(isi, sp);
        return sp;
    }

    /**
     * Semua tabel/daftar di dalam tab memakai scroll sendiri. Saat kursor berada di atasnya,
     * roda mouse harus tetap menggulir halaman begitu daftar bagian dalam mencapai ujung.
     */
    private static void pasangGulirBersarang(Container isi, JScrollPane luar) {
        for (Component k : isi.getComponents()) {
            if (k instanceof JScrollPane dalam && dalam != luar) {
                teruskanRoda(dalam, luar);
            }
            if (k instanceof Container c && !(k instanceof JScrollPane) && !(k instanceof JTable)
                    && !(k instanceof JSpinner) && !(k instanceof JComboBox)) {
                pasangGulirBersarang(c, luar);
            }
        }
    }

    private static void teruskanRoda(JScrollPane dalam, JScrollPane luar) {
        dalam.setWheelScrollingEnabled(true);
        dalam.addMouseWheelListener(e -> {
            JScrollBar bar = dalam.getVerticalScrollBar();
            boolean bisaDigulir = bar != null && bar.isVisible()
                    && bar.getMaximum() - bar.getVisibleAmount() > bar.getMinimum();
            int rotasi = e.getWheelRotation();
            boolean masihBisa = bisaDigulir && (rotasi > 0
                    ? bar.getValue() < bar.getMaximum() - bar.getVisibleAmount()
                    : bar.getValue() > bar.getMinimum());
            if (masihBisa) return; // biarkan daftar di dalam yang menggulir
            JScrollBar barLuar = luar.getVerticalScrollBar();
            if (barLuar == null || !barLuar.isVisible()) return;
            barLuar.setValue(barLuar.getValue() + rotasi * Math.max(30, barLuar.getUnitIncrement()));
            e.consume();
        });
    }

    /**
     * Meneruskan gulir roda mouse ke panel gulir di luar tabel saat tabel sudah mentok di ujung.
     * Tanpa ini, kursor di atas tabel membuat halaman terasa "macet" dan tidak bisa digulir lagi.
     */
    static void teruskanGulirDiUjung(JComponent dalam) {
        dalam.addMouseWheelListener(e -> {
            JScrollPane spDalam = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, dalam);
            if (spDalam == null) return;
            JScrollBar bar = spDalam.getVerticalScrollBar();
            int rotasi = e.getWheelRotation();
            boolean masihBisa = rotasi > 0
                    ? bar.getValue() < bar.getMaximum() - bar.getVisibleAmount()
                    : bar.getValue() > bar.getMinimum();
            if (masihBisa) return;
            JScrollPane spLuar = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, spDalam.getParent());
            if (spLuar == null) return;
            JScrollBar barLuar = spLuar.getVerticalScrollBar();
            if (!barLuar.isVisible()) return;
            int delta = rotasi * Math.max(24, barLuar.getUnitIncrement());
            barLuar.setValue(barLuar.getValue() + delta);
            e.consume();
        });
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

    static JLabel label(String teks, float ukuran, int gaya, Color warna) {
        JLabel l = new JLabel(teks);
        l.setFont(Tema.font(gaya, ukuran));
        l.setForeground(warna);
        return l;
    }

    static JLabel judul(String teks) { return label(teks, 20f, Font.BOLD, Tema.TEKS); }

    static JLabel redup(String teks, float ukuran) { return label(teks, ukuran, Font.PLAIN, Tema.REDUP); }

    /** Kartu kaca dengan judul besar dan isi di tengah. */
    static PanelKaca kartu(String judul, JComponent isi) {
        PanelKaca kartu = new PanelKaca(new BorderLayout(0, 14));
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(judul(judul), BorderLayout.NORTH);
        kartu.add(isi, BorderLayout.CENTER);
        return kartu;
    }

    /** Menambahkan satu baris label + isian ke form GridBag, dengan lebar isian seragam. */
    static void barisForm(JPanel form, GridBagConstraints g, int baris, String label, JComponent isian) {
        barisForm(form, g, baris, label, isian, 210);
    }

    static void barisForm(JPanel form, GridBagConstraints g, int baris, String label, JComponent isian, int lebarIsian) {
        g.gridx = 0;
        g.gridy = baris;
        g.gridwidth = 1;
        g.weightx = 0;
        g.weighty = 0;
        g.fill = GridBagConstraints.NONE;
        g.insets = new Insets(0, 0, 14, 14);
        JLabel l = label(label, 13f, Font.PLAIN, Tema.REDUP);
        form.add(l, g);

        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 14, 0);
        isian.setPreferredSize(new Dimension(lebarIsian, Tema.TINGGI_KONTROL));
        form.add(isian, g);
    }

    static JScrollPane gulirTabel(JTable table) {
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Tema.TABEL);
        return sp;
    }

    /** Lencana teks untuk kolom status/jenis pada tabel (Cukup, Menipis, Reguler, BPJS, dll.). */
    static TableCellRenderer lencana() { return new LencanaTeks(); }

    private static final class LencanaTeks extends JPanel implements TableCellRenderer {
        private String teks = "";
        private boolean terpilih;

        LencanaTeks() { setOpaque(true); }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                 boolean fokus, int baris, int kolom) {
            teks = v == null ? "" : v.toString();
            terpilih = sel;
            setToolTipText(teks);
            return this;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setColor(terpilih ? Tema.UTAMA_LEMBUT : Tema.TABEL);
            g2.fillRect(0, 0, getWidth(), getHeight());

            g2.setFont(Tema.font(Font.BOLD, 11.5f));
            FontMetrics fm = g2.getFontMetrics();
            if (teks.equals("Selesai")) {
                int x = 12, cy = getHeight() / 2;
                g2.setColor(Tema.REDUP);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x, cy, x + 3, cy + 3);
                g2.drawLine(x + 3, cy + 3, x + 9, cy - 4);
                g2.drawString(teks, x + 16, cy + fm.getAscent() / 2 - 1);
            } else {
                int tinggi = 24, x = 12, y = (getHeight() - tinggi) / 2;
                int lebar = fm.stringWidth(teks) + 24;
                boolean terisi = teks.equals("Menipis") || teks.equals("Habis") || teks.equals("BPJS")
                        || teks.equals("Bertugas") || teks.equals("Menunggu Pemeriksaan")
                        || teks.equals("Menunggu Apotek");
                boolean habis = teks.equals("Habis");
                RoundRectangle2D.Float pil = new RoundRectangle2D.Float(x + .5f, y + .5f, lebar - 1, tinggi - 1, tinggi, tinggi);
                if (terisi) {
                    g2.setColor(habis ? Tema.BAHAYA : Tema.UTAMA);
                    g2.fill(pil);
                    g2.setColor(Color.WHITE);
                } else {
                    g2.setColor(Tema.SURFACE);
                    g2.fill(pil);
                    g2.setColor(Tema.UTAMA);
                    g2.setStroke(new BasicStroke(1.4f));
                    g2.draw(pil);
                }
                int ty = y + (tinggi - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(teks, x + 12, ty);
            }
            g2.dispose();
        }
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
        t.setGridColor(new Color(0xDCE8FB));
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setFillsViewportHeight(true);
        t.setBackground(Tema.TABEL);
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
            setBackground(sel ? Tema.UTAMA_LEMBUT : Tema.TABEL);
            setFont(Tema.font(Font.PLAIN, 13f));
            if (v instanceof Kunjungan.Status s) return new Lencana(s, sel);
            return this;
        }
    }

    private static final class Header extends DefaultTableCellRenderer {
        private final int perataan;
        Header() { this(SwingConstants.LEADING); }
        Header(int perataan) { this.perataan = perataan; }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            super.getTableCellRendererComponent(t, v, false, false, r, c);
            setHorizontalAlignment(perataan);
            setText(v == null ? "" : v.toString());
            setFont(Tema.font(Font.BOLD, 12f));
            setForeground(Tema.REDUP);
            setBackground(new Color(0xE4EDFC));
            setOpaque(true);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.BORDER), new EmptyBorder(0, 12, 0, 12)));
            return this;
        }
    }

    /**
     * Pencarian cepat: kolom teks dengan petunjuk di dalamnya (tanpa label di sebelahnya).
     * Petunjuk hilang begitu pengguna mulai mengetik.
     */
    static JTextField kolomCari(int kolom, String petunjuk) {
        return new JTextField(kolom) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setColor(new Color(0x7C93BE));
                    g2.setFont(getFont());
                    Insets in = getInsets();
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(petunjuk, in.left, in.top + (getHeight() - in.top - in.bottom - fm.getHeight()) / 2 + fm.getAscent());
                    g2.dispose();
                }
            }
        };
    }

    /** Angka pada kolom tabel rata kanan, termasuk judul kolomnya (tagihan, total, jumlah, stok, harga). */
    static void kanan(JTable t, int... kolom) {
        rata(t, SwingConstants.RIGHT, kolom);
        for (int k : kolom)
            if (k < t.getColumnCount())
                t.getColumnModel().getColumn(k).setHeaderRenderer(new Header(SwingConstants.RIGHT));
    }

    /**
     * Memberi teks pada tombol toolbar JFileChooser (Naik / Home / Folder Baru), karena tema tombol
     * kustom di aplikasi ini hanya menggambar teks sehingga tombol berikon tampil kosong.
     */
    static void rapikanFileChooser(JFileChooser fc) {
        for (Component c : fc.getComponents()) beriTeksTombolFileChooser(c);
    }

    private static void beriTeksTombolFileChooser(Component c) {
        if (c instanceof JButton b) {
            String tip = b.getToolTipText();
            if ("Up One Level".equals(tip)) {
                b.setText("Naik");
                b.setToolTipText("Naik satu folder");
            } else if ("Home".equals(tip)) {
                b.setText("Home");
                b.setToolTipText("Buka folder Home");
            } else if ("Create New Folder".equals(tip)) {
                b.setText("Folder Baru");
                b.setToolTipText("Buat folder baru");
            }
        }
        if (c instanceof Container k) for (Component anak : k.getComponents()) beriTeksTombolFileChooser(anak);
    }

    private static void rata(JTable t, int perataan, int... kolom) {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tabel, Object v, boolean sel,
                                                                     boolean fokus, int baris, int k) {
                super.getTableCellRendererComponent(tabel, v, sel, false, baris, k);
                setHorizontalAlignment(perataan);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setForeground(Tema.TEKS);
                setBackground(sel ? Tema.UTAMA_LEMBUT : Tema.TABEL);
                setFont(Tema.font(Font.PLAIN, 13f));
                return this;
            }
        };
        for (int k : kolom) if (k < t.getColumnCount()) t.getColumnModel().getColumn(k).setCellRenderer(r);
    }

    /** Pil status kecil di luar tabel (mis. "Menunggu Pembayaran" pada header rincian tagihan). */
    static JComponent pil(String teks, boolean terisi) {
        return new Pil(teks, terisi);
    }

    private static final class Pil extends JComponent {
        private final String teks;
        private final boolean terisi;

        Pil(String teks, boolean terisi) {
            this.teks = teks == null ? "" : teks;
            this.terisi = terisi;
            setOpaque(false);
            setFont(Tema.font(Font.BOLD, 12f));
            FontMetrics fm = getFontMetrics(getFont());
            setPreferredSize(new Dimension(fm.stringWidth(this.teks) + 30, 28));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            RoundRectangle2D.Float pil = new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1, getHeight() - 1,
                    getHeight(), getHeight());
            if (terisi) {
                g2.setColor(Tema.UTAMA);
                g2.fill(pil);
                g2.setColor(Color.WHITE);
            } else {
                g2.setColor(Tema.SURFACE);
                g2.fill(pil);
                g2.setColor(Tema.UTAMA);
                g2.setStroke(new BasicStroke(1.4f));
                g2.draw(pil);
            }
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int x = (getWidth() - fm.stringWidth(teks)) / 2;
            int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(teks, x, y);
            g2.dispose();
        }
    }

    /** Format ringkas untuk kartu laporan: Rp 34,6jt (mengikuti rancangan Finance). */
    static String rupiahRingkas(double v) {
        if (Math.abs(v) >= 1_000_000) {
            String angka = String.format(java.util.Locale.forLanguageTag("id-ID"), "%.1f", v / 1_000_000);
            return "Rp " + angka + "jt";
        }
        return com.medicare.service.KlinikService.rupiah(v);
    }

    /** Lencana status kunjungan: terisi (menunggu pemeriksaan), bergaris (menunggu apotek/bayar), centang (selesai). */
    private static final class Lencana extends JPanel {
        private final Kunjungan.Status status;
        private final boolean terpilih;

        Lencana(Kunjungan.Status s, boolean terpilih) {
            this.status = s;
            this.terpilih = terpilih;
            setOpaque(true);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setColor(terpilih ? Tema.UTAMA_LEMBUT : Tema.TABEL);
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setFont(Tema.font(Font.BOLD, 11.5f));
            FontMetrics fm = g2.getFontMetrics();
            String t = status.toString();
            int tinggi = 24, x = 12, y = (getHeight() - tinggi) / 2;
            int ty = y + (tinggi - fm.getHeight()) / 2 + fm.getAscent();
            if (status == Kunjungan.Status.SELESAI) {
                g2.setColor(Tema.REDUP);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cy = y + tinggi / 2;
                g2.drawLine(x, cy, x + 3, cy + 3);
                g2.drawLine(x + 3, cy + 3, x + 9, cy - 4);
                g2.drawString(t, x + 16, ty);
            } else {
                int lebar = fm.stringWidth(t) + 24;
                RoundRectangle2D.Float pil = new RoundRectangle2D.Float(x + .5f, y + .5f, lebar - 1, tinggi - 1, tinggi, tinggi);
                if (status == Kunjungan.Status.MENUNGGU_PEMERIKSAAN) {
                    g2.setColor(Tema.UTAMA);
                    g2.fill(pil);
                    g2.setColor(Color.WHITE);
                } else if (status == Kunjungan.Status.BATAL) {
                    g2.setColor(Tema.BAHAYA);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(pil);
                } else {
                    g2.setColor(Tema.UTAMA);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(pil);
                }
                g2.drawString(t, x + 12, ty);
            }
            g2.dispose();
        }
    }
}
