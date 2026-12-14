package com.group7.emailscheduler.ui;

import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * Rounded dark card: filled with its background colour and outlined in {@link Theme#BORDER}.
 * The card container of every view; WindowBuilder can place it from the palette (no-arg constructor).
 */
public class RoundPanel extends JPanel {
    private int arc = 14;

    public RoundPanel() {
        setBackground(Theme.CARD);
        setOpaque(false);
        setBorder(new EmptyBorder(12, 14, 12, 14));
    }

    public int getArc() { return arc; }

    public void setArc(int arc) {
        this.arc = arc;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.smooth(g2);
        g2.setColor(getBackground());
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        g2.setColor(Theme.BORDER);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        g2.dispose();
    }
}
