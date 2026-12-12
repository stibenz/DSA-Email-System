package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/**
 * Pinned one-row bar above the views (outside any scroll pane): view badge and the six simulation
 * buttons on the left; core status, clock and Up Next on the right.
 */
final class TopNavbarPanel extends JPanel {
    private final Pill viewBadge = new Pill("Scheduler", Theme.ACCENT);
    private final FlatButton step = new FlatButton("+1 Hr");
    private final FlatButton live = new FlatButton("Live: OFF");
    private final FlatButton runAll = new FlatButton("Run All");
    private final FlatButton undo = new FlatButton("Undo (0)");
    private final FlatButton presets = new FlatButton("Presets");
    private final FlatButton reset = new FlatButton("Reset", null, Theme.hex(0x7f1d1d));
    private final Pill status = new Pill("Status: IDLE", Theme.MUTED);
    private final Pill clock = new Pill("Day 1 • Hr 8 (8:00 AM)", Theme.INDIGO);
    private final JLabel upNext = Theme.label("Up Next: None", Theme.BOLD, Theme.TEXT);

    TopNavbarPanel(MainFrame f) {
        super(new BorderLayout());
        setBackground(Theme.PANEL);
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));

        viewBadge.setFont(Theme.BOLD);
        live.setActiveColor(Theme.hex(0x15803d));
        step.setToolTipText("Advance the simulation clock by 1 whole hour");
        live.setToolTipText("Toggle the Live clock: +1 hour every 2 seconds (single Swing timer, no worker threads)");
        runAll.setToolTipText("Run hour by hour until no scheduled or active job can progress");
        undo.setToolTipText("Undo the last create / run / disable / edit / delete (UndoActionStack)");
        presets.setToolTipText("Load sample jobs: Manual, Scheduled Hour and Event Dependency triggers");
        reset.setToolTipText("Erase all jobs and history and reset to Day 1 • Hr 8 (8:00 AM)");
        step.addActionListener(e -> f.stepHour());
        live.addActionListener(e -> f.toggleLive());
        runAll.addActionListener(e -> f.runAll());
        undo.addActionListener(e -> f.undo());
        presets.addActionListener(e -> f.loadPresets());
        reset.addActionListener(e -> f.confirmReset());

        JPanel left = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 6, 9));
        left.add(viewBadge);
        left.add(Theme.label("  ", Theme.BODY, Theme.MUTED));
        for (FlatButton b : new FlatButton[] { step, live, runAll, undo, presets, reset }) left.add(b);

        JPanel right = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 9));
        right.add(status);
        right.add(clock);
        right.add(upNext);
        add(left, BorderLayout.WEST);
        add(right, BorderLayout.EAST);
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
        upNext.setText("Up Next: " + (next == null ? "None" : next.getId()));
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
