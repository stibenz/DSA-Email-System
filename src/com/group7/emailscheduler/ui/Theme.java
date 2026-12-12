package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.model.EmailJob;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/** Dark slate palette, Nimbus dark setup, shared factories and the display formats used by every view. */
final class Theme {
    private Theme() { }

    static final Color BG = hex(0x0b1120);       // window background
    static final Color PANEL = hex(0x111827);    // sidebar, navbar, table rows
    static final Color CARD = hex(0x1e293b);     // cards, inputs
    static final Color BORDER = hex(0x334155);
    static final Color TEXT = hex(0xe2e8f0);
    static final Color MUTED = hex(0x94a3b8);
    static final Color ACCENT = hex(0x3b82f6);
    static final Color GREEN = hex(0x22c55e);
    static final Color AMBER = hex(0xf59e0b);
    static final Color RED = hex(0xef4444);
    static final Color TEAL = hex(0x14b8a6);
    static final Color INDIGO = hex(0x818cf8);
    static final Color SELECTED_ROW = hex(0x1e3a8a);
    static final Color RUNNING_ROW = hex(0x0f2e22);
    static final Color ALT_ROW = hex(0x0f172a);

    static final String FONT = "Segoe UI";
    static final Font BODY = new Font(FONT, Font.PLAIN, 13);
    static final Font BOLD = new Font(FONT, Font.BOLD, 13);
    static final Font SMALL = new Font(FONT, Font.PLAIN, 12);
    static final Font SMALL_BOLD = new Font(FONT, Font.BOLD, 11);
    static final Font TITLE = new Font(FONT, Font.BOLD, 16);

    static Color hex(int rgb) { return new Color(rgb); }

    /** Installs Nimbus with a dark palette so dialogs, combos, spinners and scrollbars match. Call before any UI is built. */
    static void install() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); break; }
            }
        } catch (Exception e) {
            // shortcut: falls back to the default look and feel with the colours below; fine on any JDK without Nimbus
        }
        UIManager.put("control", CARD);
        UIManager.put("info", CARD);
        UIManager.put("nimbusBase", hex(0x1e293b));
        UIManager.put("nimbusBlueGrey", hex(0x334155));
        UIManager.put("nimbusLightBackground", PANEL);
        UIManager.put("nimbusFocus", ACCENT);
        UIManager.put("nimbusSelectionBackground", hex(0x2563eb));
        UIManager.put("nimbusSelectedText", Color.WHITE);
        UIManager.put("nimbusDisabledText", hex(0x64748b));
        UIManager.put("nimbusAlertYellow", AMBER);
        UIManager.put("nimbusRed", RED);
        UIManager.put("nimbusGreen", GREEN);
        UIManager.put("nimbusOrange", GREEN); // progress bar fill
        UIManager.put("nimbusInfoBlue", ACCENT);
        UIManager.put("text", TEXT);
        UIManager.put("textForeground", TEXT);
        UIManager.put("menuText", TEXT);
        UIManager.put("controlText", TEXT);
        UIManager.put("infoText", TEXT);
        UIManager.put("ToolTip.background", CARD);
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("TextField.caretForeground", TEXT);
        UIManager.put("FormattedTextField.caretForeground", TEXT);
        UIManager.put("Table.background", PANEL);
        UIManager.put("Table.alternateRowColor", ALT_ROW);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("defaultFont", BODY);
        UIManager.getLookAndFeelDefaults().put("defaultFont", BODY);
    }

    /** Rounded dark card with an optional title row. */
    static JPanel card(String title, JComponent body) {
        JPanel p = new RoundPanel(new BorderLayout(0, 8), CARD, 14);
        p.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        if (title != null) p.add(label(title, TITLE, TEXT), BorderLayout.NORTH);
        if (body != null) p.add(body, BorderLayout.CENTER);
        return p;
    }

    static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** Read-only wrapping text (captions, guide paragraphs). */
    static JTextArea wrapText(String text, Font font, Color color) {
        JTextArea t = new JTextArea(text);
        t.setUI(new javax.swing.plaf.basic.BasicTextAreaUI()); // Nimbus would paint a dark strip behind it
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setColumns(20); // small preferred width: the layout gives it the real width, then it wraps
        t.setEditable(false);
        t.setFocusable(false);
        t.setOpaque(false);
        t.setFont(font);
        t.setForeground(color);
        t.setBorder(null);
        return t;
    }

    static JPanel transparent(LayoutManager lm) {
        JPanel p = new JPanel(lm);
        p.setOpaque(false);
        return p;
    }

    static Border pad(int t, int l, int b, int r) { return BorderFactory.createEmptyBorder(t, l, b, r); }

    static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /**
     * Badge colour for a status, order label or history event; null means "plain text, no badge".
     */
    static Color badgeColor(String text) {
        if (text == null) return null;
        switch (text) {
            case "NOW": case "RUNNING": case "STARTED": case "MANUAL BYPASS RUN": return GREEN;
            case "NEXT": case "READY": case "CREATED": return ACCENT;
            case "PENDING": case "EDITED": case "UNDO": case "PRESETS": return AMBER;
            case "COMPLETED": return TEAL;
            case "CANCELLED": case "DISABLED": case "DELETED": case "SEND FAILED": case "No address": return RED;
            default: return text.matches("#\\d+") ? INDIGO : null;
        }
    }

    /** Stable colour per job id (string hash -> hue), like the web Gantt chart. */
    static Color jobColor(String id) {
        int h = 0;
        for (int i = 0; i < id.length(); i++) h = (h * 31 + id.charAt(i)) % 360;
        return Color.getHSBColor(h / 360f, 0.55f, 0.88f);
    }

    // ------------------------------------------------------------------ display formats (whole hours)

    static String hrs(int n) { return n + (n == 1 ? " hr" : " hrs"); }

    /** Clock hour 0-23 -> "Hr 13 (1:00 PM)". */
    static String clock(int h) {
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return "Hr " + h + " (" + h12 + ":00 " + (h < 12 ? "AM" : "PM") + ")";
    }

    /** Compact clock for table cells: "Hr 13 (1 PM)". */
    static String shortClock(int h) {
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return "Hr " + h + " (" + h12 + " " + (h < 12 ? "AM" : "PM") + ")";
    }

    /** Absolute hour ((day-1)*24 + hour) -> compact clock, with the day once past Day 1; -1 -> "-". */
    static String time(int abs) {
        if (abs < 0) return "-";
        int day = abs / EmailJob.HOURS_PER_DAY + 1;
        return shortClock(abs % EmailJob.HOURS_PER_DAY) + (day > 1 ? " · D" + day : "");
    }

    static String schedule(EmailJob j) { return j.isManual() ? "Manual" : shortClock(j.getScheduledHour()); }

    /** Rounded, filled background panel. */
    static class RoundPanel extends JPanel {
        private final int arc;

        RoundPanel(LayoutManager lm, Color bg, int arc) {
            super(lm);
            this.arc = arc;
            setBackground(bg);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.setColor(BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.dispose();
        }
    }
}
