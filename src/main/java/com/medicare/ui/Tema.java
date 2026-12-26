package com.medicare.ui;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.plaf.*;
import javax.swing.plaf.basic.*;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.beans.PropertyChangeListener;
import java.util.Enumeration;

/**
 * Tema tampilan MEDICORE: satu tempat untuk warna, font, tombol, tabel, tab, dan form
 * supaya seluruh aplikasi tampil seragam. Dipasang sekali lewat {@link #install()}.
 */
public final class Tema {
    private Tema() {}

    // ---------- Palet warna ----------
    public static final Color BG = new Color(0xDCE8FB);          // latar cadangan di luar gradasi
    public static final Color SURFACE = Color.WHITE;             // isian form / tabel
    public static final Color BORDER = new Color(0xC7D8FA);
    public static final Color BORDER_KUAT = new Color(0x9DB6E4);
    public static final Color TEKS = new Color(0x0B2A5B);
    public static final Color REDUP = new Color(0x3F5C94);
    public static final Color UTAMA = new Color(0x0A47A3);       // biru logo
    public static final Color UTAMA_GELAP = new Color(0x083A85);
    public static final Color UTAMA_LEMBUT = new Color(0xDCE8FB);
    public static final Color HEADER = new Color(0x0B2A5B);
    public static final Color BAHAYA = new Color(0xD92D20);
    public static final Color BAHAYA_LEMBUT = new Color(0xFEF3F2);
    // efek kaca: putih tembus pandang di atas latar gradasi
    public static final Color GLASS = new Color(255, 255, 255, 158);
    public static final Color GLASS_TEPI = new Color(255, 255, 255, 235);
    /** Perkiraan warna isi kartu kaca; dipakai panel di dalam kartu agar sudut isian teks menyatu. */
    /** Warna latar tabel: putih sedikit kebiruan agar menyatu dengan kartu kaca. */
    public static final Color TABEL = new Color(0xF7FAFF);
    public static final Color ISI_KARTU = new Color(0xEEF4FD);

    public static final int RADIUS = 10;
    public static final int TINGGI_KONTROL = 38;
    private static final String VARIAN = "tema.varian";

    private static String fontNama = "SansSerif";

    public static Font font(int gaya, float ukuran) { return new Font(fontNama, gaya, 1).deriveFont(gaya, ukuran); }

    // ---------- Instalasi ----------
    public static void install() {
        // Grayscale anti-aliasing: LCD/subpixel AA memakai warna latar komponen (putih) untuk
        // menghaluskan tepi huruf, sehingga label transparan di atas gradasi biru tampak
        // berkerangka putih. "gasp" membuat tepi huruf menyatu dengan latar sebenarnya.
        System.setProperty("awt.useSystemAAFontSettings", "gasp");
        System.setProperty("swing.aatext", "true");
        System.setProperty("swing.boldMetal", "false");
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception ignored) { }

        String[] pilihan = {"Inter", "Segoe UI", "SF Pro Text", "Helvetica Neue", "Noto Sans", "Roboto", "DejaVu Sans"};
        java.util.Set<String> ada = new java.util.HashSet<>(java.util.Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : pilihan) if (ada.contains(f)) { fontNama = f; break; }

        // font seragam untuk semua komponen
        Font dasar = font(Font.PLAIN, 13f);
        for (Enumeration<Object> k = UIManager.getDefaults().keys(); k.hasMoreElements(); ) {
            Object key = k.nextElement();
            if (key.toString().endsWith(".font") || key.toString().endsWith("Font")) UIManager.put(key, new FontUIResource(dasar));
        }

        UIManager.put("ButtonUI", TombolUI.class.getName());
        UIManager.put("TabbedPaneUI", TabUI.class.getName());
        UIManager.put("ScrollBarUI", ScrollUI.class.getName());
        UIManager.put("ComboBoxUI", ComboUI.class.getName());
        UIManager.put("SpinnerUI", SpinnerUIKu.class.getName());

        ColorUIResource putih = new ColorUIResource(SURFACE);
        ColorUIResource teks = new ColorUIResource(TEKS);
        for (String k : new String[]{"Panel.background", "OptionPane.background", "RadioButton.background",
                "CheckBox.background", "Viewport.background", "ScrollPane.background", "TextField.background",
                "PasswordField.background", "FormattedTextField.background", "TextArea.background",
                "ComboBox.background", "Spinner.background", "Table.background", "List.background",
                "OptionPane.messageAreaBackground", "TextPane.background", "EditorPane.background"})
            UIManager.put(k, putih);
        for (String k : new String[]{"Label.foreground", "Panel.foreground", "TextField.foreground",
                "PasswordField.foreground", "FormattedTextField.foreground", "TextArea.foreground",
                "ComboBox.foreground", "Spinner.foreground", "Table.foreground", "List.foreground",
                "RadioButton.foreground", "CheckBox.foreground", "OptionPane.messageForeground",
                "TitledBorder.titleColor"})
            UIManager.put(k, teks);

        ColorUIResource pilih = new ColorUIResource(UTAMA_LEMBUT);
        UIManager.put("Table.selectionBackground", pilih);
        UIManager.put("Table.selectionForeground", teks);
        UIManager.put("List.selectionBackground", pilih);
        UIManager.put("List.selectionForeground", teks);
        UIManager.put("ComboBox.selectionBackground", pilih);
        UIManager.put("ComboBox.selectionForeground", teks);
        UIManager.put("TextField.selectionBackground", new ColorUIResource(new Color(0xBFD3F5)));
        UIManager.put("TextField.selectionForeground", teks);
        UIManager.put("PasswordField.selectionBackground", new ColorUIResource(new Color(0xBFD3F5)));
        UIManager.put("FormattedTextField.selectionBackground", new ColorUIResource(new Color(0xBFD3F5)));
        UIManager.put("TextField.caretForeground", new ColorUIResource(UTAMA));
        UIManager.put("PasswordField.caretForeground", new ColorUIResource(UTAMA));
        UIManager.put("TextField.inactiveBackground", new ColorUIResource(new Color(0xE8EFFB)));
        UIManager.put("TextField.inactiveForeground", new ColorUIResource(REDUP));
        UIManager.put("PasswordField.inactiveBackground", new ColorUIResource(new Color(0xE8EFFB)));

        Border isian = new BorderIsian();
        UIManager.put("TextField.border", isian);
        UIManager.put("PasswordField.border", isian);
        UIManager.put("FormattedTextField.border", isian);
        UIManager.put("TextArea.border", BorderFactory.createEmptyBorder(8, 10, 8, 10));
        UIManager.put("ScrollPane.border", new BorderUIResource.LineBorderUIResource(BORDER, 1));
        UIManager.put("Table.scrollPaneBorder", new BorderUIResource.LineBorderUIResource(BORDER, 1));
        UIManager.put("ToolTip.background", new ColorUIResource(HEADER));
        UIManager.put("ToolTip.foreground", new ColorUIResource(Color.WHITE));
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(5, 8, 5, 8));
        UIManager.put("OptionPane.buttonAreaBorder", BorderFactory.createEmptyBorder(10, 12, 12, 12));
        UIManager.put("OptionPane.border", BorderFactory.createEmptyBorder(16, 18, 4, 18));
        UIManager.put("OptionPane.buttonPadding", 10);
        UIManager.put("OptionPane.isYesLast", Boolean.FALSE);
        // Tombol standar dialog dan pemilih berkas memakai istilah Indonesia yang seragam.
        UIManager.put("OptionPane.yesButtonText", "Ya");
        UIManager.put("OptionPane.noButtonText", "Tidak");
        UIManager.put("OptionPane.okButtonText", "OK");
        UIManager.put("OptionPane.cancelButtonText", "Batal");
        UIManager.put("FileChooser.openButtonText", "Buka");
        UIManager.put("FileChooser.saveButtonText", "Simpan");
        UIManager.put("FileChooser.cancelButtonText", "Batal");
        UIManager.put("FileChooser.openDialogTitleText", "Buka Berkas");
        UIManager.put("FileChooser.saveDialogTitleText", "Simpan Berkas");
        UIManager.put("FileChooser.lookInLabelText", "Lokasi:");
        UIManager.put("FileChooser.fileNameLabelText", "Nama berkas:");
        UIManager.put("FileChooser.filesOfTypeLabelText", "Jenis berkas:");
        UIManager.put("FileChooser.acceptAllFileFilterText", "Semua berkas");
        UIManager.put("RadioButton.icon", new IkonPilihan(true));
        UIManager.put("CheckBox.icon", new IkonPilihan(false));
        UIManager.put("RadioButton.focus", new ColorUIResource(SURFACE));
        UIManager.put("CheckBox.focus", new ColorUIResource(SURFACE));
        for (String k : new String[]{"ScrollBar.background", "ScrollBar.track", "ScrollBar.trackHighlight"})
            UIManager.put(k, putih);
        UIManager.put("Separator.foreground", new ColorUIResource(BORDER));
        UIManager.put("Separator.background", putih);

        // ulangi gambar kontrol teks saat fokus berpindah (border berubah warna)
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener("permanentFocusOwner", e -> {
            for (Object o : new Object[]{e.getOldValue(), e.getNewValue()}) {
                if (o instanceof Component c) {
                    Component p = c;
                    while (p != null && !(p instanceof JComboBox) && !(p instanceof JSpinner) && p.getParent() != null
                            && !(p instanceof JTextField)) p = p.getParent();
                    if (p != null) p.repaint();
                    if (c.getParent() instanceof JSpinner.DefaultEditor ed && ed.getParent() != null) ed.getParent().repaint();
                }
            }
        });
    }

    // ---------- Varian tombol ----------
    /** Tombol sekunder: putih berbingkai (aksi pendukung). Tanpa pemanggilan = tombol utama (terisi). */
    public static <T extends AbstractButton> T sekunder(T b) { b.putClientProperty(VARIAN, "sekunder"); return b; }
    /** Tombol berbahaya: bingkai merah (hapus / batalkan). */
    public static <T extends AbstractButton> T bahaya(T b) { b.putClientProperty(VARIAN, "bahaya"); return b; }
    /** Tombol transparan untuk di atas header gelap. */
    public static <T extends AbstractButton> T ghost(T b) { b.putClientProperty(VARIAN, "ghost"); return b; }

    // ---------- Kartu ----------
    /** Pengganti BorderFactory.createTitledBorder: kartu putih membulat dengan judul. */
    public static Border kartu(String judul) { return new BorderKartu(judul); }

    /** Merapikan warna latar: area luar abu-abu, isi kartu putih. Dipanggil sekali setelah UI dibangun. */
    public static void rapikan(Container c) { rapikan(c, false); }

    private static void rapikan(Container c, boolean dalamKartu) {
        for (Component k : c.getComponents()) {
            boolean dalam = dalamKartu;
            if (k instanceof JPanel p) {
                boolean kartu = p.getBorder() instanceof BorderKartu || p instanceof PanelKaca;
                dalam = dalamKartu || kartu;
                p.setOpaque(false); // latar gradasi dan lapisan kaca terlihat dari belakang
                p.setBackground(dalam ? ISI_KARTU : BG);
            } else if (k instanceof JRadioButton || k instanceof JCheckBox) {
                ((JComponent) k).setOpaque(false);
            }
            if (k instanceof JScrollPane sp) {
                sp.getViewport().setBackground(TABEL);
            }
            if (k instanceof Container cc && !(k instanceof JTable) && !(k instanceof JSpinner)
                    && !(k instanceof JComboBox)) rapikan(cc, dalam);
        }
    }

    // ---------- Border ----------
    static final class BorderKartu extends AbstractBorder {
        private final String judul;
        BorderKartu(String judul) { this.judul = judul; }

        @Override public Insets getBorderInsets(Component c) {
            return new Insets(judul == null || judul.isEmpty() ? 16 : 44, 16, 16, 16);
        }

        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            RoundRectangle2D.Float kartu = new RoundRectangle2D.Float(x + .5f, y + .5f, w - 1, h - 1, 22, 22);
            g2.setColor(GLASS);
            g2.fill(kartu);
            g2.setColor(GLASS_TEPI);
            g2.draw(kartu);
            if (judul != null && !judul.isEmpty()) {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(font(Font.BOLD, 16f));
                g2.setColor(TEKS);
                g2.drawString(judul, x + 16, y + 28);
                g2.setColor(new Color(10, 71, 163, 38));
                g2.drawLine(x + 16, y + 38, x + w - 17, y + 38);
            }
            g2.dispose();
        }
    }

    /** Border isian teks: sudut membulat, berubah warna saat fokus. */
    static final class BorderIsian extends AbstractBorder implements UIResource {
        @Override public Insets getBorderInsets(Component c) { return new Insets(10, 11, 11, 11); }

        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            gambarIsian(c, g, x, y, w, h, c.hasFocus());
        }
    }

    static void gambarIsian(Component c, Graphics g, int x, int y, int w, int h, boolean fokus) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        RoundRectangle2D.Float bentuk = new RoundRectangle2D.Float(x + .5f, y + .5f, w - 1, h - 1, 9, 9);
        Area luar = new Area(new Rectangle(x, y, w, h));
        luar.subtract(new Area(bentuk));
        Color latar = c.getParent() != null && c.getParent().getBackground() != null ? c.getParent().getBackground() : SURFACE;
        g2.setColor(latar);
        g2.fill(luar);
        if (fokus && c.isEnabled()) {
            g2.setColor(new Color(UTAMA.getRed(), UTAMA.getGreen(), UTAMA.getBlue(), 60));
            g2.setStroke(new BasicStroke(3f));
            g2.draw(new RoundRectangle2D.Float(x + 1.5f, y + 1.5f, w - 3, h - 3, 9, 9));
            g2.setStroke(new BasicStroke(1f));
        }
        g2.setColor(fokus && c.isEnabled() ? UTAMA : BORDER_KUAT);
        g2.draw(bentuk);
        g2.dispose();
    }

    // ---------- Tombol ----------
    public static class TombolUI extends BasicButtonUI {
        public static ComponentUI createUI(JComponent c) { return new TombolUI(); }

        @Override protected void installDefaults(AbstractButton b) {
            super.installDefaults(b);
            b.setOpaque(false);
            b.setBorder(BorderFactory.createEmptyBorder(9, 20, 9, 20));
            b.setRolloverEnabled(true);
            b.setFocusPainted(false);
            b.setContentAreaFilled(false);
            b.setFont(font(Font.BOLD, 13f));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override public Dimension getPreferredSize(JComponent c) {
            Dimension d = super.getPreferredSize(c);
            return new Dimension(Math.max(d.width, 104), TINGGI_KONTROL);
        }

        @Override public Dimension getMinimumSize(JComponent c) { return getPreferredSize(c); }

        @Override public void paint(Graphics g, JComponent c) {
            AbstractButton b = (AbstractButton) c;
            ButtonModel m = b.getModel();
            Object v = b.getClientProperty(VARIAN);
            String varian = v == null ? "utama" : v.toString();
            boolean aktif = b.isEnabled();
            boolean tekan = m.isArmed() && m.isPressed();
            boolean sorot = m.isRollover() && aktif;

            Color isi, garis, teks;
            switch (varian) {
                case "sekunder" -> {
                    isi = tekan ? new Color(0xDCE8FB) : sorot ? new Color(0xEEF4FD) : new Color(255, 255, 255, 235);
                    garis = sorot ? UTAMA : BORDER_KUAT;
                    teks = UTAMA_GELAP;
                }
                case "bahaya" -> {
                    isi = tekan ? new Color(0xFEE4E2) : sorot ? BAHAYA_LEMBUT : SURFACE;
                    garis = new Color(0xF2A9A3);
                    teks = BAHAYA;
                }
                case "ghost" -> {
                    isi = new Color(255, 255, 255, tekan ? 50 : sorot ? 32 : 0);
                    garis = new Color(255, 255, 255, 110);
                    teks = Color.WHITE;
                }
                default -> {
                    isi = tekan ? new Color(0x062F6B) : sorot ? UTAMA_GELAP : UTAMA;
                    garis = isi;
                    teks = Color.WHITE;
                }
            }
            if (!aktif) {
                if (varian.equals("utama")) { isi = new Color(0xB8C7E3); garis = isi; teks = Color.WHITE; }
                else { isi = new Color(0xF8FAFC); garis = BORDER; teks = new Color(0x94A3B8); }
            }

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int w = c.getWidth(), h = c.getHeight();
            RoundRectangle2D.Float r = new RoundRectangle2D.Float(.5f, .5f, w - 1, h - 1, RADIUS * 2, RADIUS * 2);
            g2.setColor(isi);
            g2.fill(r);
            g2.setColor(garis);
            g2.draw(r);
            if (b.hasFocus() && aktif && !m.isPressed() && !varian.equals("ghost")) {
                g2.setColor(new Color(UTAMA.getRed(), UTAMA.getGreen(), UTAMA.getBlue(), 70));
                g2.setStroke(new BasicStroke(2f));
                g2.draw(new RoundRectangle2D.Float(2f, 2f, w - 4, h - 4, RADIUS * 2 - 2, RADIUS * 2 - 2));
            }
            g2.setFont(b.getFont());
            FontMetrics fm = g2.getFontMetrics();
            String t = b.getText() == null ? "" : b.getText();
            int tx = (w - fm.stringWidth(t)) / 2;
            int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(teks);
            g2.drawString(t, tx, ty);
            g2.dispose();
        }
    }

    // ---------- Tab ----------
    public static class TabUI extends BasicTabbedPaneUI {
        public static ComponentUI createUI(JComponent c) { return new TabUI(); }

        @Override protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(11, 20, 11, 20);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            tabAreaInsets = new Insets(10, 26, 6, 26);
            contentBorderInsets = new Insets(0, 0, 0, 0);
            tabPane.setOpaque(false);
            tabPane.setFocusable(false);
        }

        @Override public void paint(Graphics g, JComponent c) {
            if (tabPane.getTabCount() > 0) {
                Rectangle r = getTabBounds(tabPane, 0);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D.Float strip = new RoundRectangle2D.Float(20.5f, r.y - 5.5f, c.getWidth() - 41, r.height + 11, 22, 22);
                g2.setColor(GLASS);
                g2.fill(strip);
                g2.setColor(GLASS_TEPI);
                g2.draw(strip);
                g2.dispose();
            }
            super.paint(g, c);
        }

        @Override protected void paintTabBackground(Graphics g, int p, int i, int x, int y, int w, int h, boolean sel) { }

        @Override protected void paintTabBorder(Graphics g, int p, int i, int x, int y, int w, int h, boolean sel) {
            if (!sel) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(UTAMA);
            g2.fillRoundRect(x + 2, y, w - 4, h, 16, 16);
            g2.dispose();
        }

        @Override protected void paintContentBorder(Graphics g, int p, int sel) { }
        @Override protected void paintFocusIndicator(Graphics g, int p, Rectangle[] r, int i, Rectangle a, Rectangle b, boolean s) { }
        @Override protected int getTabLabelShiftX(int p, int i, boolean s) { return 0; }
        @Override protected int getTabLabelShiftY(int p, int i, boolean s) { return 0; }

        @Override protected void paintText(Graphics g, int p, Font font, FontMetrics fm, int i, String title,
                                           Rectangle tr, boolean sel) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Font f = font(Font.BOLD, 13.5f);
            g2.setFont(f);
            FontMetrics f2 = g2.getFontMetrics(f);
            // Pusatkan tepat di tengah pil biru. Kotak teks bawaan BasicTabbedPaneUI dihitung
            // memakai font lain, sehingga bila dipakai apa adanya teks bisa bergeser ke kanan.
            Rectangle b = getTabBounds(tabPane, i);
            int tx = b.x + (b.width - f2.stringWidth(title)) / 2;
            int ty = b.y + (b.height - f2.getHeight()) / 2 + f2.getAscent();
            g2.setColor(sel ? Color.WHITE : REDUP);
            g2.drawString(title, tx, ty);
            g2.dispose();
        }

        @Override protected FontMetrics getFontMetrics() { return tabPane.getFontMetrics(font(Font.BOLD, 13.5f)); }
    }

    // ---------- Scrollbar ----------
    public static class ScrollUI extends BasicScrollBarUI {
        public static ComponentUI createUI(JComponent c) { return new ScrollUI(); }

        private static JButton nol() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            return b;
        }
        @Override protected JButton createDecreaseButton(int o) { return nol(); }
        @Override protected JButton createIncreaseButton(int o) { return nol(); }
        @Override public Dimension getPreferredSize(JComponent c) { return new Dimension(11, 11); }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }

        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isThumbRollover() || isDragging ? new Color(0x7C9AD0) : new Color(0xB4C8EE));
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
            g2.dispose();
        }
    }

    // ---------- Combo box ----------
    public static class ComboUI extends BasicComboBoxUI {
        public static ComponentUI createUI(JComponent c) { return new ComboUI(); }

        @Override public void paint(Graphics g, JComponent c) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(comboBox.isEnabled() ? SURFACE : new Color(0xE8EFFB));
            g2.fill(new RoundRectangle2D.Float(.5f, .5f, c.getWidth() - 1, c.getHeight() - 1, 9, 9));
            g2.dispose();
            super.paint(g, c);
        }

        @Override protected void installDefaults() {
            super.installDefaults();
            comboBox.setBorder(new BorderCombo());
            comboBox.setOpaque(false);
        }

        @Override protected JButton createArrowButton() {
            JButton b = new JButton() {
                @Override public void paint(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.setColor(REDUP);
                    int cx = getWidth() / 2, cy = getHeight() / 2;
                    g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                    g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                    g2.dispose();
                }
            };
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setContentAreaFilled(false);
            b.setFocusable(false);
            b.setPreferredSize(new Dimension(30, 20));
            return b;
        }

        @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            g.setColor(comboBox.isEnabled() ? SURFACE : new Color(0xE8EFFB));
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override protected ListCellRenderer<Object> createRenderer() {
            return new BasicComboBoxRenderer.UIResource() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                    Component c = super.getListCellRendererComponent(l, v, i, sel, f);
                    setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                    if (i >= 0) { setBackground(sel ? UTAMA_LEMBUT : SURFACE); setForeground(TEKS); }
                    return c;
                }
            };
        }

        @Override public Dimension getPreferredSize(JComponent c) {
            Dimension d = super.getPreferredSize(c);
            return new Dimension(d.width, TINGGI_KONTROL);
        }

        @Override protected ComboPopup createPopup() {
            return new BasicComboPopup(comboBox) {
                @Override protected void configurePopup() {
                    super.configurePopup();
                    setBorder(BorderFactory.createLineBorder(BORDER_KUAT));
                }
            };
        }
    }

    static final class BorderCombo extends AbstractBorder implements UIResource {
        @Override public Insets getBorderInsets(Component c) { return new Insets(7, 6, 7, 2); }
        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            boolean fokus = c.hasFocus() || (c instanceof JComboBox<?> cb && cb.isPopupVisible());
            gambarIsian(c, g, x, y, w, h, fokus);
        }
    }

    // ---------- Spinner ----------
    public static class SpinnerUIKu extends BasicSpinnerUI {
        public static ComponentUI createUI(JComponent c) { return new SpinnerUIKu(); }

        @Override protected void installDefaults() {
            super.installDefaults();
            spinner.setBorder(new AbstractBorder() {
                @Override public Insets getBorderInsets(Component c) { return new Insets(1, 1, 1, 1); }
                @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
                    boolean f = false;
                    JComponent ed = ((JSpinner) c).getEditor();
                    if (ed instanceof JSpinner.DefaultEditor de) f = de.getTextField().hasFocus();
                    gambarIsian(c, g, x, y, w, h, f);
                }
            });
            spinner.setOpaque(false);
            stilEditor(spinner.getEditor());
            spinner.addPropertyChangeListener("editor", e -> stilEditor(spinner.getEditor()));
        }

        private static void stilEditor(JComponent ed) {
            if (ed instanceof JSpinner.DefaultEditor de) {
                de.getTextField().setBorder(BorderFactory.createEmptyBorder(7, 11, 7, 4));
                de.getTextField().setBackground(SURFACE);
                de.getTextField().setHorizontalAlignment(SwingConstants.LEFT);
            }
        }

        @Override public Dimension getPreferredSize(JComponent c) {
            Dimension d = c.getLayout().preferredLayoutSize(c);
            return new Dimension(Math.max(d.width, 90), TINGGI_KONTROL);
        }

        @Override protected JComponent createEditor() {
            JComponent ed = super.createEditor();
            stilEditor(ed);
            return ed;
        }

        @Override protected Component createNextButton() { return stil(super.createNextButton()); }
        @Override protected Component createPreviousButton() { return stil(super.createPreviousButton()); }

        private Component stil(Component c) {
            if (c instanceof JButton b) {
                b.setBackground(SURFACE);
                b.setBorder(BorderFactory.createEmptyBorder(0, 3, 0, 5));
                b.setOpaque(true);
            }
            return c;
        }
    }

    // ---------- Radio / checkbox ----------
    static final class IkonPilihan implements Icon, UIResource {
        private final boolean bulat;
        IkonPilihan(boolean bulat) { this.bulat = bulat; }
        @Override public int getIconWidth() { return 20; }
        @Override public int getIconHeight() { return 20; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            AbstractButton b = (AbstractButton) c;
            boolean on = b.getModel().isSelected();
            boolean aktif = b.isEnabled();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float s = 16f, ox = x + 2, oy = y + 2;
            java.awt.Shape bentuk = bulat ? new Ellipse2D.Float(ox, oy, s, s) : new RoundRectangle2D.Float(ox, oy, s, s, 5, 5);
            g2.setColor(on && aktif ? UTAMA : SURFACE);
            g2.fill(bentuk);
            g2.setColor(on && aktif ? UTAMA : BORDER_KUAT);
            g2.draw(bentuk);
            g2.setColor(Color.WHITE);
            if (on) {
                if (bulat) g2.fill(new Ellipse2D.Float(ox + 5, oy + 5, 6, 6));
                else {
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    Path2D p = new Path2D.Float();
                    p.moveTo(ox + 4, oy + 8.5);
                    p.lineTo(ox + 7, oy + 11.5);
                    p.lineTo(ox + 12, oy + 5);
                    g2.draw(p);
                }
            }
            g2.dispose();
        }
    }
}
