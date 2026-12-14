package com.group7.emailscheduler.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * A row of rounded "boxes" that wraps onto new lines (queue items, heap array, BST groups, DFS order,
 * schedule index). An item with a null colour is drawn as plain muted text (arrows, "front →").
 */
public final class ChipStrip extends JComponent {
    private static final int ROW_H = 30, GAP = 6, PAD = 10;
    private String[] items = new String[0];
    private Color[] colors = new Color[0];
    private String empty;

    public ChipStrip() { this(""); }

    public ChipStrip(String emptyText) {
        empty = emptyText;
        setFont(Theme.BOLD);
        // the height depends on the width, so re-layout when the width changes
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (getPreferredSize().height != getHeight()) revalidate();
            }
        });
    }

    void setItems(String[] items, Color[] colors, String emptyText) {
        this.items = items;
        this.colors = colors;
        this.empty = emptyText;
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        int w = getWidth() > 0 ? getWidth() : 600;
        return new Dimension(Math.min(w, 200), layout(null, w)); // narrow preferred width: the card stretches it, then it wraps
    }

    @Override
    public Dimension getMinimumSize() { return new Dimension(0, ROW_H); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.smooth(g2);
        layout(g2, getWidth());
        g2.dispose();
    }

    /** Lays out (and paints, when g != null) every chip; returns the total height. */
    private int layout(Graphics2D g, int width) {
        FontMetrics fm = getFontMetrics(getFont());
        if (items.length == 0) {
            if (g != null) {
                g.setFont(Theme.BODY);
                g.setColor(Theme.MUTED);
                g.drawString(empty, 0, ROW_H / 2 + fm.getAscent() / 2 - 2);
            }
            return ROW_H;
        }
        int x = 0, y = 0;
        for (int i = 0; i < items.length; i++) {
            Color c = colors[i];
            int w = fm.stringWidth(items[i]) + (c == null ? 0 : 2 * PAD);
            if (x > 0 && x + w > width) { x = 0; y += ROW_H + GAP; }
            if (g != null) {
                if (c != null) {
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 45));
                    g.fillRoundRect(x, y + 2, w, ROW_H - 4, 10, 10);
                    g.setColor(c);
                    g.drawRoundRect(x, y + 2, w - 1, ROW_H - 5, 10, 10);
                }
                g.setFont(getFont());
                g.setColor(c == null ? Theme.MUTED : Theme.TEXT);
                g.drawString(items[i], x + (c == null ? 0 : PAD), y + ROW_H / 2 + fm.getAscent() / 2 - 2);
            }
            x += w + GAP;
        }
        return y + ROW_H;
    }
}
