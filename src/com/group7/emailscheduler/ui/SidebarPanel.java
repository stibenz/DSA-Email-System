package com.group7.emailscheduler.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;

/**
 * Fixed left sidebar: 64 px (logo + 4 icons with tooltips), smoothly widened to 225 px on hover
 * to show the brand text and the page names. Width is interpolated by a javax.swing.Timer on the EDT.
 *
 * <p>No flicker between child buttons: moving from the sidebar onto a button fires mouseExited on the
 * sidebar, so an exit only collapses when the pointer is really outside the sidebar's bounds.
 */
final class SidebarPanel extends JPanel {
    static final int COLLAPSED = 64, EXPANDED = 225;
    private static final int SHOW_TEXT_AT = 170; // labels appear once there is room for them
    private static final VectorIcon.Kind[] ICONS = {
        VectorIcon.Kind.SCHEDULER, VectorIcon.Kind.DSA, VectorIcon.Kind.HISTORY, VectorIcon.Kind.GUIDE };

    private final String[] names;
    private final FlatButton brand = new FlatButton(null, new VectorIcon(VectorIcon.Kind.BRAND, 36), Theme.PANEL);
    private final JLabel brandName = Theme.label("Email Job Scheduler", Theme.BOLD, Theme.TEXT);
    private final JLabel brandSub = Theme.label("Group 7", Theme.SMALL, Theme.MUTED);
    private final FlatButton[] nav;
    private final Timer anim = new Timer(12, e -> animate());
    private int width = COLLAPSED, target = COLLAPSED;
    private boolean textShown;

    SidebarPanel(String[] names, IntConsumer onNavigate, Runnable onBrand) {
        super(null); // positioned by hand in doLayout(), so the width can change every frame
        this.names = names;
        setBackground(Theme.PANEL);
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER));

        brand.setBorder(Theme.pad(0, 0, 0, 0));
        brand.setToolTipText("Reload System: erase all jobs and restart at Day 1, Hour 8 (8:00 AM)");
        brand.addActionListener(e -> onBrand.run());
        brand.getAccessibleContext().setAccessibleName("Reload System");
        add(brand);
        add(brandName);
        add(brandSub);

        nav = new FlatButton[names.length];
        for (int i = 0; i < names.length; i++) {
            FlatButton b = new FlatButton("", new VectorIcon(ICONS[i], 20), Theme.PANEL);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setIconTextGap(14);
            b.setBorder(Theme.pad(0, 14, 0, 8)); // icon at x 8+14 = 22: centred in the 64 px rail
            b.setForeground(Theme.MUTED);
            b.setActiveColor(Theme.SELECTED_ROW);
            b.setToolTipText(names[i]);
            b.getAccessibleContext().setAccessibleName(names[i]);
            int view = i;
            b.addActionListener(e -> onNavigate.accept(view));
            nav[i] = b;
            add(b);
        }

        MouseAdapter hover = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { setTarget(EXPANDED); }
            @Override public void mouseExited(MouseEvent e) { if (!inside(e)) setTarget(COLLAPSED); }
        };
        for (JComponent c : new JComponent[] { this, brand, brandName, brandSub }) c.addMouseListener(hover);
        for (FlatButton b : nav) b.addMouseListener(hover);
        applyWidth();
    }

    /** Highlights the active page. */
    void setActive(int i) {
        for (int j = 0; j < nav.length; j++) {
            nav[j].setSelected(j == i);
            nav[j].setForeground(j == i ? Theme.TEXT : Theme.MUTED);
        }
    }

    @Override
    public Dimension getPreferredSize() { return new Dimension(width, 400); }

    @Override
    public void doLayout() {
        brand.setBounds(10, 12, 44, 44);
        brandName.setBounds(64, 14, Math.max(0, width - 70), 20);
        brandSub.setBounds(64, 34, Math.max(0, width - 70), 18);
        for (int i = 0; i < nav.length; i++) nav[i].setBounds(8, 80 + i * 50, width - 16, 42);
    }

    /** True if the event's pointer is still within the sidebar (e.g. it moved onto a child button). */
    private boolean inside(MouseEvent e) {
        Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), this);
        return p.x >= 0 && p.y >= 0 && p.x < getWidth() && p.y < getHeight();
    }

    private void setTarget(int t) {
        target = t;
        if (width != target && !anim.isRunning()) anim.start();
    }

    /** Eases the width toward the target (bigger steps when far away). */
    private void animate() {
        int gap = target - width;
        int step = Math.max(8, Math.abs(gap) / 3);
        width += gap > 0 ? Math.min(step, gap) : -Math.min(step, -gap);
        if (width == target) anim.stop();
        applyWidth();
    }

    private void applyWidth() {
        boolean show = width >= SHOW_TEXT_AT;
        if (show != textShown) {
            textShown = show;
            brandName.setVisible(show);
            brandSub.setVisible(show);
            for (int i = 0; i < nav.length; i++) nav[i].setText(show ? names[i] : "");
        }
        revalidate();
        repaint();
    }
}
