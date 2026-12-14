package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.JobStatus;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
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
 * The job fields shared by "Add Email Job" and the Edit dialog, laid out label-above-field. Designed in
 * WindowBuilder as 4 columns; the Edit dialog asks for 2 and {@link #arrange} moves the same components.
 * Trigger modes map onto the engine's single scheduledHour field:
 * Manual = {@link EmailJob#MANUAL}; Scheduled Time = the chosen hour; Event Dependency = due from the
 * current hour, so it starts as soon as the required job completes.
 */
final class JobFormPanel extends JPanel {
    static final String MANUAL = "Manual", SCHEDULED = "Automatic: Scheduled Time", EVENT = "Automatic: Event Dependency";
    private static final String NONE = "None", SEP = " — ";

    JTextField recipient;
    JTextField subject;
    JComboBox<String> category;
    JComboBox<Integer> priority;
    JSpinner duration;
    JComboBox<String> mode;
    JComboBox<String> hour;
    JComboBox<String> requires;
    /** Live verdict under Recipient, updated on every keystroke. */
    JLabel recipientHint;

    /** @param columns 4 for the Scheduler view (as designed); 2 for the Edit dialog */
    JobFormPanel(int columns) {
        setOpaque(false);
        setLayout(new GridBagLayout());

        JLabel lblRecipient = new JLabel("Recipient");
        lblRecipient.setFont(Theme.SMALL_BOLD);
        lblRecipient.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblRecipient = new GridBagConstraints();
        gbc_lblRecipient.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblRecipient.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblRecipient.weightx = 1.0;
        gbc_lblRecipient.insets = new Insets(4, 4, 2, 8);
        gbc_lblRecipient.gridx = 0;
        gbc_lblRecipient.gridy = 0;
        add(lblRecipient, gbc_lblRecipient);

        JLabel lblSubject = new JLabel("Subject");
        lblSubject.setFont(Theme.SMALL_BOLD);
        lblSubject.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblSubject = new GridBagConstraints();
        gbc_lblSubject.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblSubject.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblSubject.weightx = 1.0;
        gbc_lblSubject.insets = new Insets(4, 4, 2, 8);
        gbc_lblSubject.gridx = 1;
        gbc_lblSubject.gridy = 0;
        add(lblSubject, gbc_lblSubject);

        JLabel lblCategory = new JLabel("Category");
        lblCategory.setFont(Theme.SMALL_BOLD);
        lblCategory.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblCategory = new GridBagConstraints();
        gbc_lblCategory.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblCategory.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblCategory.weightx = 1.0;
        gbc_lblCategory.insets = new Insets(4, 4, 2, 8);
        gbc_lblCategory.gridx = 2;
        gbc_lblCategory.gridy = 0;
        add(lblCategory, gbc_lblCategory);

        JLabel lblPriority = new JLabel("Priority (1–10)");
        lblPriority.setFont(Theme.SMALL_BOLD);
        lblPriority.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblPriority = new GridBagConstraints();
        gbc_lblPriority.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblPriority.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblPriority.weightx = 1.0;
        gbc_lblPriority.insets = new Insets(4, 4, 2, 8);
        gbc_lblPriority.gridx = 3;
        gbc_lblPriority.gridy = 0;
        add(lblPriority, gbc_lblPriority);

        recipient = new JTextField();
        recipient.setColumns(16);
        recipient.setToolTipText("e.g. johndoe@example.com (leave empty and the job Send Fails at dispatch)");
        GridBagConstraints gbc_recipient = new GridBagConstraints();
        gbc_recipient.anchor = GridBagConstraints.NORTHWEST;
        gbc_recipient.fill = GridBagConstraints.HORIZONTAL;
        gbc_recipient.weightx = 1.0;
        gbc_recipient.insets = new Insets(0, 4, 4, 8);
        gbc_recipient.gridx = 0;
        gbc_recipient.gridy = 1;
        add(recipient, gbc_recipient);

        subject = new JTextField();
        subject.setColumns(16);
        GridBagConstraints gbc_subject = new GridBagConstraints();
        gbc_subject.anchor = GridBagConstraints.NORTHWEST;
        gbc_subject.fill = GridBagConstraints.HORIZONTAL;
        gbc_subject.weightx = 1.0;
        gbc_subject.insets = new Insets(0, 4, 4, 8);
        gbc_subject.gridx = 1;
        gbc_subject.gridy = 1;
        add(subject, gbc_subject);

        category = new JComboBox<>();
        GridBagConstraints gbc_category = new GridBagConstraints();
        gbc_category.anchor = GridBagConstraints.NORTHWEST;
        gbc_category.fill = GridBagConstraints.HORIZONTAL;
        gbc_category.weightx = 1.0;
        gbc_category.insets = new Insets(0, 4, 4, 8);
        gbc_category.gridx = 2;
        gbc_category.gridy = 1;
        add(category, gbc_category);

        priority = new JComboBox<>();
        GridBagConstraints gbc_priority = new GridBagConstraints();
        gbc_priority.anchor = GridBagConstraints.NORTHWEST;
        gbc_priority.fill = GridBagConstraints.HORIZONTAL;
        gbc_priority.weightx = 1.0;
        gbc_priority.insets = new Insets(0, 4, 4, 8);
        gbc_priority.gridx = 3;
        gbc_priority.gridy = 1;
        add(priority, gbc_priority);

        recipientHint = new JLabel(" ");
        recipientHint.setFont(Theme.SMALL_BOLD);
        recipientHint.setForeground(Theme.AMBER);
        GridBagConstraints gbc_recipientHint = new GridBagConstraints();
        gbc_recipientHint.anchor = GridBagConstraints.NORTHWEST;
        gbc_recipientHint.fill = GridBagConstraints.HORIZONTAL;
        gbc_recipientHint.weightx = 1.0;
        gbc_recipientHint.gridwidth = 4;
        gbc_recipientHint.insets = new Insets(0, 4, 6, 8);
        gbc_recipientHint.gridx = 0;
        gbc_recipientHint.gridy = 2;
        add(recipientHint, gbc_recipientHint);

        JLabel lblDuration = new JLabel("Duration (Hours)");
        lblDuration.setFont(Theme.SMALL_BOLD);
        lblDuration.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblDuration = new GridBagConstraints();
        gbc_lblDuration.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblDuration.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblDuration.weightx = 1.0;
        gbc_lblDuration.insets = new Insets(4, 4, 2, 8);
        gbc_lblDuration.gridx = 0;
        gbc_lblDuration.gridy = 3;
        add(lblDuration, gbc_lblDuration);

        JLabel lblMode = new JLabel("Trigger Mode");
        lblMode.setFont(Theme.SMALL_BOLD);
        lblMode.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblMode = new GridBagConstraints();
        gbc_lblMode.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblMode.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblMode.weightx = 1.0;
        gbc_lblMode.insets = new Insets(4, 4, 2, 8);
        gbc_lblMode.gridx = 1;
        gbc_lblMode.gridy = 3;
        add(lblMode, gbc_lblMode);

        JLabel lblHour = new JLabel("Schedule Hour (0–23)");
        lblHour.setFont(Theme.SMALL_BOLD);
        lblHour.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblHour = new GridBagConstraints();
        gbc_lblHour.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblHour.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblHour.weightx = 1.0;
        gbc_lblHour.insets = new Insets(4, 4, 2, 8);
        gbc_lblHour.gridx = 2;
        gbc_lblHour.gridy = 3;
        add(lblHour, gbc_lblHour);

        JLabel lblRequires = new JLabel("Requires (Jobs that must finish first)");
        lblRequires.setFont(Theme.SMALL_BOLD);
        lblRequires.setForeground(Theme.MUTED);
        GridBagConstraints gbc_lblRequires = new GridBagConstraints();
        gbc_lblRequires.anchor = GridBagConstraints.NORTHWEST;
        gbc_lblRequires.fill = GridBagConstraints.HORIZONTAL;
        gbc_lblRequires.weightx = 1.0;
        gbc_lblRequires.insets = new Insets(4, 4, 2, 8);
        gbc_lblRequires.gridx = 3;
        gbc_lblRequires.gridy = 3;
        add(lblRequires, gbc_lblRequires);

        duration = new JSpinner(new SpinnerNumberModel(2, 1, 100, 1));
        GridBagConstraints gbc_duration = new GridBagConstraints();
        gbc_duration.anchor = GridBagConstraints.NORTHWEST;
        gbc_duration.fill = GridBagConstraints.HORIZONTAL;
        gbc_duration.weightx = 1.0;
        gbc_duration.insets = new Insets(0, 4, 4, 8);
        gbc_duration.gridx = 0;
        gbc_duration.gridy = 4;
        add(duration, gbc_duration);

        mode = new JComboBox<>();
        mode.setModel(new DefaultComboBoxModel<>(new String[] { MANUAL, SCHEDULED, EVENT }));
        GridBagConstraints gbc_mode = new GridBagConstraints();
        gbc_mode.anchor = GridBagConstraints.NORTHWEST;
        gbc_mode.fill = GridBagConstraints.HORIZONTAL;
        gbc_mode.weightx = 1.0;
        gbc_mode.insets = new Insets(0, 4, 4, 8);
        gbc_mode.gridx = 1;
        gbc_mode.gridy = 4;
        add(mode, gbc_mode);

        hour = new JComboBox<>();
        GridBagConstraints gbc_hour = new GridBagConstraints();
        gbc_hour.anchor = GridBagConstraints.NORTHWEST;
        gbc_hour.fill = GridBagConstraints.HORIZONTAL;
        gbc_hour.weightx = 1.0;
        gbc_hour.insets = new Insets(0, 4, 4, 8);
        gbc_hour.gridx = 2;
        gbc_hour.gridy = 4;
        add(hour, gbc_hour);

        requires = new JComboBox<>();
        requires.setModel(new DefaultComboBoxModel<>(new String[] { NONE }));
        requires.setPrototypeDisplayValue("EM-000 — A typical subject line");
        GridBagConstraints gbc_requires = new GridBagConstraints();
        gbc_requires.anchor = GridBagConstraints.NORTHWEST;
        gbc_requires.fill = GridBagConstraints.HORIZONTAL;
        gbc_requires.weightx = 1.0;
        gbc_requires.insets = new Insets(0, 4, 4, 8);
        gbc_requires.gridx = 3;
        gbc_requires.gridy = 4;
        add(requires, gbc_requires);

        // ---- data and behaviour (not part of the visual design)
        for (EmailJob.Category c : EmailJob.Category.values()) category.addItem(c.label());
        for (int p = 1; p <= 10; p++) priority.addItem(p);
        for (int h = 0; h < EmailJob.HOURS_PER_DAY; h++) hour.addItem(Theme.clock(h));
        recipient.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateRecipientHint(); }
            @Override public void removeUpdate(DocumentEvent e) { updateRecipientHint(); }
            @Override public void changedUpdate(DocumentEvent e) { updateRecipientHint(); }
        });
        mode.addActionListener(e -> syncMode());
        if (columns == 2) {
            arrange(2, new JComponent[] { lblRecipient, lblSubject, lblCategory, lblPriority, lblDuration, lblMode, lblHour, lblRequires },
                    new JComponent[] { recipient, subject, category, priority, duration, mode, hour, requires });
        }
        clear();
        updateRecipientHint();
    }

    /**
     * Re-grids the designed form into {@code columns} columns: field i goes to column i % columns with its label
     * above it, and row 2 stays the Recipient hint (Recipient is field 0, so the hint sits directly beneath it).
     */
    private void arrange(int columns, JComponent[] labels, JComponent[] fields) {
        GridBagLayout layout = (GridBagLayout) getLayout();
        for (int i = 0; i < fields.length; i++) {
            GridBagConstraints label = layout.getConstraints(labels[i]);
            GridBagConstraints field = layout.getConstraints(fields[i]);
            label.gridx = field.gridx = i % columns;
            label.gridy = (i / columns) * 2 + (i >= columns ? 1 : 0);
            field.gridy = label.gridy + 1;
            layout.setConstraints(labels[i], label);
            layout.setConstraints(fields[i], field);
        }
        GridBagConstraints hint = layout.getConstraints(recipientHint);
        hint.gridwidth = columns;
        layout.setConstraints(recipientHint, hint);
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
        category.setSelectedItem(j.getCategory().label());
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
