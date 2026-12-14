package com.group7.emailscheduler.ui;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;

/**
 * Fixed left sidebar: 64 px (logo + 3 icons with tooltips), smoothly widened to 225 px on hover
 * to show the brand text and the page names. Width is interpolated by a javax.swing.Timer on the EDT.
 *
 * <p>Absolute layout, designed in WindowBuilder at the expanded width; {@link #doLayout} re-applies the
 * bounds for the current animated width every frame.
 *
 * <p>No flicker between child buttons: moving from the sidebar onto a button fires mouseExited on the
 * sidebar, so an exit only collapses when the pointer is really outside the sidebar's bounds.
 */
final class SidebarPanel extends JPanel {
    static final int COLLAPSED = 64, EXPANDED = 225;
    private static final int SHOW_TEXT_AT = 170; // labels appear once there is room for them

    private FlatButton brand;
    private JLabel brandName;
    private JLabel brandSub;
    private FlatButton navScheduler;
    private FlatButton navDsa;
    private FlatButton navHistory;
    private final FlatButton[] nav;
    private final Timer anim = new Timer(12, e -> animate());
    private int width = COLLAPSED, target = COLLAPSED;
    private boolean textShown = true;

    SidebarPanel(IntConsumer onNavigate, Runnable onBrand) {
        setBackground(Theme.PANEL);
        setBorder(new MatteBorder(0, 0, 0, 1, Theme.BORDER));
        setLayout(null);

        brand = new FlatButton(null, new VectorIcon(VectorIcon.Kind.BRAND, 36), Theme.PANEL);
        brand.setBorder(new EmptyBorder(0, 0, 0, 0));
        brand.setToolTipText("Reload System: erase all jobs and restart at Day 1, Hour 8 (8:00 AM)");
        brand.getAccessibleContext().setAccessibleName("Reload System");
        brand.addActionListener(e -> onBrand.run());
        brand.setBounds(10, 12, 44, 44);
        add(brand);

        brandName = new JLabel("Email Job Scheduler");
        brandName.setFont(Theme.BOLD);
        brandName.setForeground(Theme.TEXT);
        brandName.setBounds(64, 14, 155, 20);
        add(brandName);

        brandSub = new JLabel("Group 7");
        brandSub.setFont(Theme.SMALL);
        brandSub.setForeground(Theme.MUTED);
        brandSub.setBounds(64, 34, 155, 18);
        add(brandSub);

        navScheduler = new FlatButton("Scheduler", new VectorIcon(VectorIcon.Kind.SCHEDULER, 20), Theme.PANEL);
        navScheduler.setHorizontalAlignment(SwingConstants.LEFT);
        navScheduler.setIconTextGap(14);
        navScheduler.setBorder(new EmptyBorder(0, 14, 0, 8)); // icon at x 8+14 = 22: centred in the 64 px rail
        navScheduler.setForeground(Theme.MUTED);
        navScheduler.setActiveColor(Theme.SELECTED_ROW);
        navScheduler.setToolTipText("Scheduler");
        navScheduler.getAccessibleContext().setAccessibleName("Scheduler");
        navScheduler.addActionListener(e -> onNavigate.accept(0));
        navScheduler.setBounds(8, 80, 209, 42);
        add(navScheduler);

        navDsa = new FlatButton("Live DSA & Tools", new VectorIcon(VectorIcon.Kind.DSA, 20), Theme.PANEL);
        navDsa.setHorizontalAlignment(SwingConstants.LEFT);
        navDsa.setIconTextGap(14);
        navDsa.setBorder(new EmptyBorder(0, 14, 0, 8));
        navDsa.setForeground(Theme.MUTED);
        navDsa.setActiveColor(Theme.SELECTED_ROW);
        navDsa.setToolTipText("Live DSA & Tools");
        navDsa.getAccessibleContext().setAccessibleName("Live DSA & Tools");
        navDsa.addActionListener(e -> onNavigate.accept(1));
        navDsa.setBounds(8, 130, 209, 42);
        add(navDsa);

        navHistory = new FlatButton("Activity History", new VectorIcon(VectorIcon.Kind.HISTORY, 20), Theme.PANEL);
        navHistory.setHorizontalAlignment(SwingConstants.LEFT);
        navHistory.setIconTextGap(14);
        navHistory.setBorder(new EmptyBorder(0, 14, 0, 8));
        navHistory.setForeground(Theme.MUTED);
        navHistory.setActiveColor(Theme.SELECTED_ROW);
        navHistory.setToolTipText("Activity History");
        navHistory.getAccessibleContext().setAccessibleName("Activity History");
        navHistory.addActionListener(e -> onNavigate.accept(2));
        navHistory.setBounds(8, 180, 209, 42);
        add(navHistory);

        nav = new FlatButton[] { navScheduler, navDsa, navHistory };
        MouseAdapter hover = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { setTarget(EXPANDED); }
            @Override public void mouseExited(MouseEvent e) { if (!inside(e)) setTarget(COLLAPSED); }
        };
        for (JComponent c : new JComponent[] { this, brand, brandName, brandSub }) c.addMouseListener(hover);
        for (FlatButton b : nav) b.addMouseListener(hover);
        applyWidth(); // starts collapsed: hides the text designed at the expanded width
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
            for (int i = 0; i < nav.length; i++) nav[i].setText(show ? MainFrame.VIEWS[i] : "");
        }
        revalidate();
        repaint();
    }
}
