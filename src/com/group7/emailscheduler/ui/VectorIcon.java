package com.group7.emailscheduler.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;

/**
 * Hand-drawn Graphics2D icons (no image files). Drawn on a 24x24 grid and scaled to {@code size};
 * line icons use the owning component's foreground, so hover / active colours apply automatically.
 */
final class VectorIcon implements Icon {
    enum Kind { BRAND, SCHEDULER, DSA, HISTORY, GUIDE, PLAY }

    private final Kind kind;
    private final int size;

    VectorIcon(Kind kind, int size) {
        this.kind = kind;
        this.size = size;
    }

    @Override public int getIconWidth() { return size; }
    @Override public int getIconHeight() { return size; }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.smooth(g2);
        g2.translate(x, y);
        g2.scale(size / 24.0, size / 24.0);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(c == null ? Theme.TEXT : c.getForeground());
        switch (kind) {
            case BRAND -> {
                g2.setColor(Theme.hex(0xf8fafc));
                g2.fillRoundRect(0, 0, 24, 24, 12, 12);
                g2.setColor(Theme.hex(0x2563eb));
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawRoundRect(5, 7, 14, 10, 2, 2);
                g2.draw(poly(5.5, 8, 12, 13, 18.5, 8));
            }
            case SCHEDULER -> { // calendar
                g2.drawRoundRect(3, 4, 18, 17, 4, 4);
                g2.drawLine(3, 9, 21, 9);
                g2.drawLine(8, 2, 8, 6);
                g2.drawLine(16, 2, 16, 6);
                for (int yy = 13; yy <= 17; yy += 4) { g2.drawLine(8, yy, 10, yy); g2.drawLine(14, yy, 16, yy); }
            }
            case DSA -> { // stacked layers
                Path2D top = poly(12, 2, 2, 7, 12, 12, 22, 7);
                top.closePath();
                g2.draw(top);
                g2.draw(poly(2, 12, 12, 17, 22, 12));
                g2.draw(poly(2, 17, 12, 22, 22, 17));
            }
            case HISTORY -> { // counter-clockwise arrow around a clock face
                g2.draw(new Arc2D.Double(3, 3, 18, 18, 150, 300, Arc2D.OPEN));
                g2.draw(poly(3, 3, 3, 8, 8, 8));
                g2.draw(poly(12, 7, 12, 12, 15, 14));
            }
            case PLAY -> g2.fill(closed(poly(5, 3, 21, 12, 5, 21))); // "▶ NOW" badge
            case GUIDE -> { // book with code brackets
                g2.drawRoundRect(4, 2, 16, 20, 4, 4);
                g2.drawLine(7, 2, 7, 22);
                g2.draw(poly(12, 8, 10, 10, 12, 12));
                g2.draw(poly(15, 8, 17, 10, 15, 12));
            }
        }
        g2.dispose();
    }

    private static Path2D closed(Path2D p) {
        p.closePath();
        return p;
    }

    /** Open polyline through the given x,y pairs. */
    private static Path2D poly(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        return p;
    }
}
