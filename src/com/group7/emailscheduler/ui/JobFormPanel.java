package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.JobStatus;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * The job fields shared by "Add Email Job" and the Edit dialog, laid out label-above-field in
 * {@code columns} columns. Trigger modes map onto the engine's single scheduledHour field:
 * Manual = {@link EmailJob#MANUAL}; Scheduled Time = the chosen hour; Event Dependency = due from the
 * current hour, so it starts as soon as the required job completes.
 */
final class JobFormPanel extends JPanel {
    static final String MANUAL = "Manual", SCHEDULED = "Automatic: Scheduled Time", EVENT = "Automatic: Event Dependency";
    private static final String NONE = "None", SEP = " — ";

    final JTextField recipient = new JTextField(16);
    final JTextField subject = new JTextField(16);
    final JComboBox<String> category = new JComboBox<>();
    final JComboBox<Integer> priority = new JComboBox<>();
    final JSpinner duration = new JSpinner(new SpinnerNumberModel(2, 1, 100, 1));
    final JComboBox<String> mode = new JComboBox<>(new String[] { MANUAL, SCHEDULED, EVENT });
    final JComboBox<String> hour = new JComboBox<>();
    final JComboBox<String> requires = new JComboBox<>(new String[] { NONE });
    /** Live verdict under Recipient, updated on every keystroke. */
    final JLabel recipientHint = Theme.label(" ", Theme.SMALL_BOLD, Theme.AMBER);

    JobFormPanel(int columns) {
        super(new GridBagLayout());
        setOpaque(false);
        for (EmailJob.Category c : EmailJob.Category.values()) category.addItem(c.name());
        for (int p = 1; p <= 10; p++) priority.addItem(p);
        for (int h = 0; h < EmailJob.HOURS_PER_DAY; h++) hour.addItem(Theme.clock(h));
        recipient.setToolTipText("e.g. johndoe@example.com (leave empty and the job Send Fails at dispatch)");
        recipient.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateRecipientHint(); }
            @Override public void removeUpdate(DocumentEvent e) { updateRecipientHint(); }
            @Override public void changedUpdate(DocumentEvent e) { updateRecipientHint(); }
        });
        mode.addActionListener(e -> syncMode());
        requires.setPrototypeDisplayValue("EM-000 — A typical subject line");

        String[] labels = { "Recipient", "Subject", "Category", "Priority (1–10)", "Duration (Hours)",
            "Trigger Mode", "Schedule Hour (0–23)", "Requires (Jobs that must finish first)" };
        JComponent[] fields = { recipient, subject, category, priority, duration, mode, hour, requires };
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.anchor = GridBagConstraints.NORTHWEST;
        for (int i = 0; i < fields.length; i++) {
            g.gridx = i % columns;
            g.gridy = (i / columns) * 2 + (i >= columns ? 1 : 0); // row 2 is the Recipient hint
            g.gridwidth = 1;
            g.insets = new Insets(4, 4, 2, 8);
            add(Theme.label(labels[i], Theme.SMALL_BOLD, Theme.MUTED), g);
            g.gridy++;
            g.insets = new Insets(0, 4, 4, 8);
            add(fields[i], g);
        }
        g.gridx = 0;
        g.gridy = 2; // Recipient is always field 0, so this sits directly beneath it
        g.gridwidth = columns;
        g.insets = new Insets(0, 4, 6, 8);
        add(recipientHint, g);
        clear();
        updateRecipientHint();
    }

    /** Empty Scheduled-Time form at hour 9, like the web default. */
    void clear() {
        recipient.setText("");
        subject.setText("");
        category.setSelectedIndex(0);
        priority.setSelectedItem(5);
        duration.setValue(2);
        mode.setSelectedItem(SCHEDULED);
        hour.setSelectedIndex(9);
        requires.setSelectedIndex(0);
        syncMode();
    }

    /** Pre-fills from a job. A job with a real hour shows as Scheduled Time, so saving keeps its hour. */
    void load(EmailJob j, int currentHour) {
        recipient.setText(j.getRecipient());
        subject.setText(j.getSubject());
        category.setSelectedItem(j.getCategory().name());
        priority.setSelectedItem(j.getPriority());
        duration.setValue(j.getDuration());
        mode.setSelectedItem(j.isManual() ? MANUAL : SCHEDULED);
        hour.setSelectedIndex(j.isManual() ? currentHour : j.getScheduledHour());
        syncMode();
    }

    /** Hour picker only applies to Scheduled Time. */
    private void syncMode() { hour.setEnabled(SCHEDULED.equals(mode.getSelectedItem())); }

    /**
     * Rebuilds "Requires": None + every job except {@code selfId} and cancelled ones, keeping the choice.
     * Skipped while the list is open or unchanged, so the Live clock never closes it under the user.
     */
    void fillRequires(EmailJob[] jobs, String selfId, String keepId) {
        if (requires.isPopupVisible()) return;
        int n = 1;
        String[] items = new String[jobs.length + 1];
        items[0] = NONE;
        for (EmailJob j : jobs) {
            if (j.getId().equals(selfId) || j.getStatus() == JobStatus.CANCELLED) continue;
            items[n++] = j.getId() + SEP + j.getSubject();
        }
        boolean same = n == requires.getItemCount();
        for (int i = 0; same && i < n; i++) same = items[i].equals(requires.getItemAt(i));
        if (same && keepId == null) return;
        String keep = keepId != null ? keepId : requiresId();
        requires.removeAllItems();
        int sel = 0;
        for (int i = 0; i < n; i++) {
            requires.addItem(items[i]);
            if (keep != null && items[i].startsWith(keep + SEP)) sel = i;
        }
        requires.setSelectedIndex(sel);
    }

    /** @return the selected prerequisite id, or null for None */
    String requiresId() {
        Object s = requires.getSelectedItem();
        if (s == null || NONE.equals(s)) return null;
        String t = s.toString();
        return t.substring(0, t.indexOf(SEP));
    }

    String categoryName() { return (String) category.getSelectedItem(); }
    int priorityValue() { return (Integer) priority.getSelectedItem(); }
    int durationValue() { return (Integer) duration.getValue(); }

    /** @return the engine's scheduledHour for the chosen trigger mode */
    int scheduledHour(int currentHour) {
        Object m = mode.getSelectedItem();
        if (MANUAL.equals(m)) return EmailJob.MANUAL;
        if (EVENT.equals(m)) return currentHour;
        return hour.getSelectedIndex();
    }

    /** Recipient trimmed as the engine stores it. */
    String recipientText() { return recipient.getText().trim(); }

    /** @return true if a non-empty Recipient is not shaped like johndoe@example.com */
    boolean recipientInvalid() {
        String r = recipientText();
        return !r.isEmpty() && !EmailJob.isValidEmail(r);
    }

    /** Red / green / amber border and hint for the current Recipient text. */
    private void updateRecipientHint() {
        String r = recipientText();
        Color c;
        if (r.isEmpty()) {
            c = Theme.AMBER;
            recipientHint.setText("No address entered (e.g., johndoe@example.com — missing address triggers Send Fail)");
        } else if (EmailJob.isValidEmail(r)) {
            c = Theme.GREEN;
            recipientHint.setText("Valid email address");
        } else {
            c = Theme.RED;
            recipientHint.setText("Invalid email format (expected: johndoe@example.com)");
        }
        recipientHint.setForeground(c);
        recipient.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(r.isEmpty() ? Theme.BORDER : c, 2), Theme.pad(2, 6, 2, 6)));
    }

    /**
     * Checks done before the engine is called (the engine re-checks the address). A malformed address
     * puts focus back on Recipient. @return error or null
     */
    String check() {
        if (recipientInvalid()) {
            recipient.requestFocusInWindow();
            return EmailSchedulerEngine.INVALID_EMAIL;
        }
        if (EVENT.equals(mode.getSelectedItem()) && requiresId() == null) {
            return "Event Dependency jobs start when another job finishes: choose the job it Requires.";
        }
        return null;
    }
}
