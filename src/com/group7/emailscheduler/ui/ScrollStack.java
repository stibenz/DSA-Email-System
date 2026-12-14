package com.group7.emailscheduler.ui;

import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Card grid inside a vertical JScrollPane that always fits the viewport width (no horizontal scrolling).
 * The views give it a GridBagLayout and place the cards with GridBagConstraints.
 */
public class ScrollStack extends JPanel implements Scrollable {
    private int lastWidth = -1;

    public ScrollStack() {
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(12, 14, 14, 14));
        // wrapped text only knows its height once it has a width: lay out again after a width change
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (getWidth() == lastWidth) return;
                lastWidth = getWidth();
                SwingUtilities.invokeLater(() -> { invalidateAll(ScrollStack.this); revalidate(); repaint(); });
            }
        });
    }

    static void invalidateAll(Container c) {
        c.invalidate();
        for (Component k : c.getComponents()) if (k instanceof Container) invalidateAll((Container) k);
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(18, r.height - 40); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
