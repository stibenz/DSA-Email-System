package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.dsa.ExecutionHistoryList;
import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

/**
 * The desktop window: hover sidebar (WEST), pinned navbar (NORTH), the four views in a CardLayout
 * (CENTER) and a one-line notification bar (SOUTH).
 *
 * <p>Threading: every engine call happens on the Swing Event Dispatch Thread. The Live clock is a
 * {@link javax.swing.Timer}, which also fires on the EDT, so the simulation stays single-threaded:
 * no worker threads, no parallel job execution.
 */
public final class MainFrame extends JFrame {
    static final String[] VIEWS = { "Scheduler", "Live DSA & Tools", "Activity History", "DSA Guide" };
    private static final int LIVE_MS = 2000; // Live: 1 simulated hour every 2 real seconds

    private final EmailSchedulerEngine engine;
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final SidebarPanel sidebar;
    private final TopNavbarPanel navbar;
    private final SchedulerViewPanel scheduler;
    private final LiveDsaToolsPanel liveDsa;
    private final HistoryViewPanel history;
    private final DsaGuidePanel guide;
    private final JLabel notice = new JLabel(" ");
    private final Timer liveTimer = new Timer(LIVE_MS, e -> liveTick());
    private final Timer noticeTimer = new Timer(6000, e -> notice.setText(" "));
    private int seenHistory; // history entries already checked for Send Fail

    /** Installs the dark theme, then builds the window. Call on the EDT. */
    public static MainFrame create(EmailSchedulerEngine engine) {
        Theme.install();
        return new MainFrame(engine);
    }

    private MainFrame(EmailSchedulerEngine engine) {
        super("Email Job Scheduler — Group 7");
        this.engine = engine;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1360, 820);
        setMinimumSize(new Dimension(1240, 660)); // navbar (~985 px) still fits beside the expanded 225 px sidebar
        setLocationRelativeTo(null);
        setIconImage(iconImage());
        noticeTimer.setRepeats(false);

        sidebar = new SidebarPanel(VIEWS, this::showView, () -> resetAll(true));
        navbar = new TopNavbarPanel(this);
        scheduler = new SchedulerViewPanel(this, engine);
        liveDsa = new LiveDsaToolsPanel(this, engine);
        history = new HistoryViewPanel(engine);
        guide = new DsaGuidePanel(engine);

        center.setBackground(Theme.BG);
        center.add(scheduler, VIEWS[0]);
        center.add(liveDsa, VIEWS[1]);
        center.add(history, VIEWS[2]);
        center.add(guide, VIEWS[3]);

        notice.setFont(Theme.SMALL);
        notice.setOpaque(true);
        notice.setBackground(Theme.PANEL);
        notice.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER), Theme.pad(5, 14, 5, 14)));

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BG);
        main.add(navbar, BorderLayout.NORTH);
        main.add(center, BorderLayout.CENTER);
        main.add(notice, BorderLayout.SOUTH);

        getContentPane().setBackground(Theme.BG);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(sidebar, BorderLayout.WEST);
        getContentPane().add(main, BorderLayout.CENTER);

        showView(0);
        refreshAll();
    }

    // ------------------------------------------------------------------ navigation + refresh

    void showView(int i) {
        cards.show(center, VIEWS[i]);
        sidebar.setActive(i);
        navbar.setView(VIEWS[i]);
    }

    /** Re-reads the engine into every view (all views are kept current, even hidden ones). */
    void refreshAll() {
        announceSendFails();
        navbar.refresh(engine, liveTimer.isRunning());
        scheduler.refresh();
        liveDsa.refresh();
        history.refresh();
        guide.refresh();
    }

    /**
     * Shows a red notice for each SEND FAILED entry added to the history since the last refresh
     * (a job dispatched or Run with no recipient address), however it happened: +1 Hr, Live, Run All or Run.
     */
    private void announceSendFails() {
        ExecutionHistoryList.Entry[] h = engine.getHistory(true);
        if (h.length < seenHistory) seenHistory = 0; // reset / reload emptied the list
        for (int i = seenHistory; i < h.length; i++) {
            if ("SEND FAILED".equals(h[i].getAction())) notify(h[i].getMessage() + " — " + h[i].getJobId() + " " + h[i].getSubject(), Theme.RED);
        }
        seenHistory = h.length;
    }

    /** Shows a short message in the bottom bar (green = done, blue = info, red = Send Fail). */
    void notify(String msg, Color color) {
        notice.setForeground(color);
        notice.setText(msg);
        noticeTimer.restart();
    }

    /**
     * Runs one engine action, refreshes everything and reports the result. Actions the engine refuses
     * (bad input, unfinished dependency, core busy, cycle, ...) show a warning dialog with its reason.
     * @return true if the action succeeded
     */
    boolean perform(String blockedTitle, Supplier<String> action) {
        try {
            String msg = action.get();
            if (msg != null) notify(msg, Theme.GREEN);
            refreshAll(); // after the success note, so a Send Fail in this action replaces it
            return true;
        } catch (IllegalArgumentException | IllegalStateException | NoSuchElementException ex) {
            refreshAll();
            warn(blockedTitle, ex.getMessage());
            return false;
        }
    }

    void warn(String title, String msg) {
        JOptionPane.showMessageDialog(this, msg, title, JOptionPane.WARNING_MESSAGE);
    }

    // ------------------------------------------------------------------ navbar actions

    void stepHour() {
        perform("+1 Hr blocked", () -> {
            engine.stepHour();
            return "Clock advanced to " + clockText();
        });
    }

    void toggleLive() { setLive(!liveTimer.isRunning()); }

    private void setLive(boolean on) {
        if (on == liveTimer.isRunning()) return;
        if (on) {
            liveTimer.start();
            notify("Live clock ON: +1 hour every 2 seconds", Theme.ACCENT);
            liveTick();
        } else {
            liveTimer.stop();
            refreshAll();
        }
    }

    /** One Live tick on the EDT. Stops the timer before any dialog, so dialogs never pile up. */
    private void liveTick() {
        try {
            engine.stepHour();
            refreshAll();
        } catch (IllegalStateException ex) {
            setLive(false);
            warn("Live clock stopped", ex.getMessage());
        }
    }

    void runAll() {
        setLive(false);
        perform("Run All blocked", () -> {
            engine.runAll();
            return "Run All stopped at " + clockText() + ": no job can progress without a user action";
        });
    }

    void undo() { perform("Nothing to undo", engine::undo); }

    void loadPresets() {
        perform("Presets", () -> {
            EmailJob[] p = engine.loadPresets();
            return "Loaded " + p.length + " sample jobs " + p[0].getId() + "–" + p[p.length - 1].getId()
                    + " (Manual, Scheduled Hour and Event Dependency triggers)";
        });
    }

    void confirmReset() {
        int ok = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to erase all jobs and reset everything?\n\n"
                        + "All jobs, history and DSA structures are cleared. The clock returns to Day 1 • Hr 8 (8:00 AM).",
                "Reset System", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok == JOptionPane.YES_OPTION) resetAll(false);
        else notify("Reset cancelled. Your jobs were kept.", Theme.ACCENT);
    }

    /**
     * Wipes the engine (0 jobs, Day 1 • Hr 8, next id EM-101) and every input in the UI.
     * @param reload true for the brand icon's full reload: also returns to the Scheduler view
     */
    void resetAll(boolean reload) {
        setLive(false);
        engine.reset();
        scheduler.clearInputs();
        liveDsa.clearInputs();
        history.clearInputs();
        if (reload) showView(0);
        refreshAll();
        notify(reload ? "System reloaded: 0 jobs, Day 1 • Hr 8 (8:00 AM), next job EM-101"
                : "System reset: all jobs and history erased, clock back to Day 1 • Hr 8 (8:00 AM)", Theme.ACCENT);
        revalidate();
        repaint();
    }

    private String clockText() { return "Day " + engine.getDayCount() + " • " + Theme.clock(engine.getCurrentHour()); }

    private static java.awt.Image iconImage() {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        new VectorIcon(VectorIcon.Kind.BRAND, 32).paintIcon(null, g, 0, 0);
        g.dispose();
        return img;
    }
}
