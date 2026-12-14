package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.MatteBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;

/**
 * Pinned one-row bar above the views (outside any scroll pane): view badge and the six simulation
 * buttons on the left; core status, clock and Up Next on the right.
 */
final class TopNavbarPanel extends JPanel {
    private Pill viewBadge;
    private FlatButton step;
    private FlatButton live;
    private FlatButton runAll;
    private FlatButton undo;
    private FlatButton presets;
    private FlatButton reset;
    private Pill status;
    private Pill clock;
    private JLabel upNext;
    private String upNextLong = "Up Next: None", upNextShort = "Up Next: None";

    TopNavbarPanel(MainFrame f) {
        setBackground(Theme.PANEL);
        setBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER));
        setLayout(new BorderLayout(0, 0));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 9));
        add(left, BorderLayout.WEST);

        viewBadge = new Pill("Scheduler", Theme.ACCENT);
        viewBadge.setFont(Theme.BOLD);
        left.add(viewBadge);

        JLabel spacer = new JLabel("  ");
        spacer.setFont(Theme.BODY);
        spacer.setForeground(Theme.MUTED);
        left.add(spacer);

        step = new FlatButton("+1 Hr");
        step.setToolTipText("Advance the simulation clock by 1 whole hour");
        step.addActionListener(e -> f.stepHour());
        left.add(step);

        live = new FlatButton("Live: OFF");
        live.setActiveColor(new Color(0x15803d));
        live.setToolTipText("Toggle the Live clock: +1 hour every 2 seconds");
        live.addActionListener(e -> f.toggleLive());
        left.add(live);

        runAll = new FlatButton("Run All");
        runAll.setToolTipText("Run hour by hour until no scheduled or active job can progress");
        runAll.addActionListener(e -> f.runAll());
        left.add(runAll);

        undo = new FlatButton("Undo (0)");
        undo.setToolTipText("Undo the last create / run / disable / edit / delete");
        undo.addActionListener(e -> f.undo());
        left.add(undo);

        presets = new FlatButton("Presets");
        presets.setToolTipText("Load sample jobs: Manual, Scheduled Hour and Event Dependency triggers");
        presets.addActionListener(e -> f.loadPresets());
        left.add(presets);

        reset = new FlatButton("Reset", null, new Color(0x7f1d1d));
        reset.setToolTipText("Erase all jobs and history and reset to Day 1 • Hr 8 (8:00 AM)");
        reset.addActionListener(e -> f.confirmReset());
        left.add(reset);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 9));
        add(right, BorderLayout.EAST);

        status = new Pill("Status: IDLE", Theme.MUTED);
        right.add(status);

        clock = new Pill("Day 1 • Hr 8 (8:00 AM)", Theme.INDIGO);
        right.add(clock);

        upNext = new JLabel("Up Next: None");
        upNext.setFont(Theme.BOLD);
        upNext.setForeground(Theme.TEXT);
        right.add(upNext);
    }

    /** Shows "Up Next: ID — Subject" when the bar has room, else just "Up Next: ID": whole words, never "...". */
    @Override
    public void doLayout() {
        java.awt.FontMetrics fm = upNext.getFontMetrics(upNext.getFont());
        int longWidth = getPreferredSize().width - fm.stringWidth(upNext.getText()) + fm.stringWidth(upNextLong);
        upNext.setText(longWidth <= getWidth() ? upNextLong : upNextShort); // same text again = no revalidate
        super.doLayout();
    }

    void setView(String name) { viewBadge.setText(name); }

    void refresh(EmailSchedulerEngine e, boolean liveOn) {
        EmailJob r = e.getRunning();
        status.setText(r == null ? "Status: IDLE" : "Status: RUNNING (" + r.getId() + ")");
        status.setColor(r == null ? Theme.MUTED : Theme.GREEN, r != null);
        status.setToolTipText(r == null ? "Dispatcher IDLE: no job is running" : "Running " + r.getId() + " — " + r.getSubject());
        clock.setText("Day " + e.getDayCount() + " • " + Theme.clock(e.getCurrentHour()));

        // Up Next = the "NEXT" label from a copy of the Max-Heap emptied by extractMax (live heap untouched)
        EmailJob next = null;
        for (EmailJob j : e.getProjectedExecutionOrder()) if ("NEXT".equals(j.getOrderLabel())) next = j;
        upNextShort = "Up Next: " + (next == null ? "None" : next.getId());
        upNextLong = next == null ? upNextShort : upNextShort + " — " + next.getSubject();
        revalidate();
        upNext.setToolTipText(next == null ? "Ready heap is empty" : next.getId() + " — " + next.getSubject() + " (Priority " + next.getPriority() + ")");

        int undoSize = e.getUndoSize();
        undo.setText("Undo (" + undoSize + ")");
        undo.setEnabled(undoSize > 0);
        boolean capped = e.getElapsedHours() >= EmailSchedulerEngine.MAX_HOURS;
        step.setEnabled(!capped);
        runAll.setEnabled(!capped && !e.isFinished());
        live.setEnabled(!capped || liveOn);
        live.setSelected(liveOn);
        live.setText(liveOn ? "Live: ON" : "Live: OFF");
    }
}
