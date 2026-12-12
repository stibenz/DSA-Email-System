package com.group7.emailscheduler.ui;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Vertically scrolling grid of cards that always fits the viewport width (no horizontal scrolling).
 * Cards keep their preferred height; {@link #addWide} spans every column.
 */
final class ScrollStack extends JPanel implements Scrollable {
    private final int columns;
    private int next; // next free cell, counted row by row
    private int lastWidth = -1;

    ScrollStack(int columns) {
        super(new GridBagLayout());
        this.columns = columns;
        setBackground(Theme.BG);
        setBorder(Theme.pad(12, 14, 14, 14));
        // wrapped text only knows its height once it has a width: lay out again after a width change
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (getWidth() == lastWidth) return;
                lastWidth = getWidth();
                SwingUtilities.invokeLater(() -> { invalidateAll(ScrollStack.this); revalidate(); repaint(); });
            }
        });
    }

    void add(JComponent c) { place(c, 1); }

    void addWide(JComponent c) {
        if (next % columns != 0) next += columns - next % columns;
        place(c, columns);
    }

    private void place(JComponent c, int span) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = next % columns;
        g.gridy = next / columns;
        g.gridwidth = span;
        g.weightx = 1;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new Insets(0, 0, 12, columns > 1 ? 12 : 0);
        add(c, g);
        next += span;
    }

    /** Pushes the cards to the top. Call once after the last card. */
    JScrollPane finish() {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = next / columns + 1;
        g.weighty = 1;
        add(Theme.transparent(null), g);
        JScrollPane sp = new JScrollPane(this, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.getViewport().setBackground(Theme.BG);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        return sp;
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
