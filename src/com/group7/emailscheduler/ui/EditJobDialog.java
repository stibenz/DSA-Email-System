package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;

/**
 * Modal editor for a PENDING / READY job. Save goes through {@link EmailSchedulerEngine#editJob}, which
 * re-keys the BST, re-inserts the heap entry, swaps the graph edge after a DFS cycle check and pushes an
 * undo snapshot. A refused save (e.g. a circular dependency) shows a warning and keeps the dialog open.
 */
final class EditJobDialog extends JDialog {
    private JLabel lblTitle;
    private JobFormPanel form;
    private FlatButton cancel;
    private FlatButton save;

    /** @param job the job to edit; null only in the WindowBuilder design view */
    EditJobDialog(MainFrame owner, EmailSchedulerEngine engine, EmailJob job) {
        super(owner, true);
        setTitle("Edit Job");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel body = new JPanel();
        body.setBackground(Theme.BG);
        body.setBorder(new EmptyBorder(16, 16, 14, 16));
        body.setLayout(new BorderLayout(0, 12));
        setContentPane(body);

        lblTitle = new JLabel("Edit Job");
        lblTitle.setFont(Theme.TITLE);
        lblTitle.setForeground(Theme.TEXT);
        body.add(lblTitle, BorderLayout.NORTH);

        form = new JobFormPanel(2);
        body.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        body.add(buttons, BorderLayout.SOUTH);

        cancel = new FlatButton("Cancel");
        cancel.addActionListener(e -> dispose());
        buttons.add(cancel);

        save = new FlatButton("Save Changes", null, new Color(0x2563eb));
        save.addActionListener(e -> save(owner, engine, job.getId()));
        buttons.add(save);

        getRootPane().setDefaultButton(save);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        if (job != null) {
            setTitle("Edit Job " + job.getId());
            lblTitle.setText("Edit Job " + job.getId());
            form.fillRequires(engine.getJobs(), job.getId(), job.getDependsOn() == null ? "" : job.getDependsOn());
            form.load(job, engine.getCurrentHour());
        }
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(owner);
    }

    private void save(MainFrame owner, EmailSchedulerEngine engine, String id) {
        String err = form.check();
        if (err != null) {
            owner.warn("Cannot save " + id, err);
            if (form.recipientInvalid()) form.recipient.requestFocusInWindow();
            return;
        }
        boolean ok = owner.perform("Cannot save " + id, () -> {
            engine.editJob(id, form.recipient.getText(), form.subject.getText(), form.categoryName(), form.priorityValue(),
                    form.durationValue(), form.scheduledHour(engine.getCurrentHour()), form.requiresId());
            return "Saved changes to " + id + " (Undo to revert)";
        });
        if (ok) dispose();
    }
}
