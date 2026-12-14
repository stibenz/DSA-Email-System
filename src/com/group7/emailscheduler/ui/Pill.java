package com.group7.emailscheduler.ui;

import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Rounded badge label: tinted fill, coloured outline and text. Used for status pills and table badges. */
public class Pill extends JLabel {
    private Color color;
    private boolean solid;

    public Pill() { this("", Theme.MUTED); }

    public Pill(String text, Color color) {
        super(text, SwingConstants.CENTER);
        setFont(Theme.SMALL_BOLD);
        setBorder(Theme.pad(3, 10, 3, 10));
        setOpaque(false);
        setColor(color);
    }

    /** Sets the accent; solid = filled with the colour itself (highlighted state). */
    void setColor(Color c, boolean solid) {
        this.color = c == null ? Theme.MUTED : c;
        this.solid = solid;
        setForeground(solid ? Color.WHITE : this.color);
        repaint();
    }

    void setColor(Color c) { setColor(c, false); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.smooth(g2);
        int h = getHeight();
        g2.setColor(solid ? color.darker() : new Color(color.getRed(), color.getGreen(), color.getBlue(), 40));
        g2.fillRoundRect(0, 0, getWidth() - 1, h - 1, h, h);
        g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), solid ? 255 : 150));
        g2.drawRoundRect(0, 0, getWidth() - 1, h - 1, h, h);
        g2.dispose();
        super.paintComponent(g);
    }
}
