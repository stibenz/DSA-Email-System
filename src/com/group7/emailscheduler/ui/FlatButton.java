package com.group7.emailscheduler.ui;

import javax.swing.AbstractButton;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Rounded, flat dark button painted by hand, so it looks the same under any look and feel.
 * {@link #setSelected} keeps it highlighted (active nav item, Live: ON).
 */
public class FlatButton extends JButton {
    private Color base;
    private Color activeColor = Theme.ACCENT;

    public FlatButton() { this(""); }

    public FlatButton(String text) { this(text, null, Theme.CARD); }

    public FlatButton(String text, Icon icon, Color base) {
        super(text, icon);
        this.base = base;
        setUI(new FlatUI());
        setFont(Theme.BOLD);
        setForeground(Theme.TEXT);
        setContentAreaFilled(false);
        setOpaque(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setBorder(Theme.pad(6, 12, 6, 12));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** Keeps BasicButtonUI when the look and feel changes, so Nimbus never repaints it. */
    @Override
    public void updateUI() { setUI(new FlatUI()); }

    /**
     * Spare width for the label: on scaled displays or with a substitute font the text can measure a pixel or
     * two narrower than it paints, and Swing would then clip it to "+ Queue Email J...".
     */
    @Override
    public java.awt.Dimension getPreferredSize() {
        java.awt.Dimension d = super.getPreferredSize();
        if (!isPreferredSizeSet() && getText() != null && !getText().isEmpty()) d.width += 4;
        return d;
    }

    public Color getBase() { return base; }
    public void setBase(Color c) { base = c; repaint(); }
    public Color getActiveColor() { return activeColor; }
    public void setActiveColor(Color c) { activeColor = c; repaint(); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.smooth(g2);
        ButtonModel m = getModel();
        Color c = base == null ? Theme.CARD : base;
        if (isSelected()) c = activeColor;
        if (!isEnabled()) c = Theme.PANEL;
        else if (m.isPressed()) c = c.darker();
        else if (m.isRollover()) c = c.brighter();
        g2.setColor(c);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
        if (isEnabled() && !isSelected() && base == Theme.CARD) {
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
        }
        g2.dispose();
        super.paintComponent(g);
    }

    /** BasicButtonUI paints disabled text embossed; this paints it flat and dimmed instead. */
    private static final class FlatUI extends BasicButtonUI {
        @Override
        protected void paintText(Graphics g, AbstractButton b, Rectangle r, String text) {
            Theme.smooth((Graphics2D) g);
            g.setFont(b.getFont());
            g.setColor(b.isEnabled() ? b.getForeground() : Theme.hex(0x64748b));
            g.drawString(text, r.x, r.y + g.getFontMetrics().getAscent());
        }
    }
}
