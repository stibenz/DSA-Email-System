package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;

/**
 * Modal editor for a PENDING / READY job. Save goes through {@link EmailSchedulerEngine#editJob}, which
 * re-keys the BST, re-inserts the heap entry, swaps the graph edge after a DFS cycle check and pushes an
 * undo snapshot. A refused save (e.g. a circular dependency) shows a warning and keeps the dialog open.
 */
final class EditJobDialog extends JDialog {

    EditJobDialog(MainFrame owner, EmailSchedulerEngine engine, EmailJob job) {
        super(owner, "Edit Job " + job.getId(), true);
        String id = job.getId();
        JobFormPanel form = new JobFormPanel(2);
        form.fillRequires(engine.getJobs(), id, job.getDependsOn() == null ? "" : job.getDependsOn());
        form.load(job, engine.getCurrentHour());

        FlatButton cancel = new FlatButton("Cancel");
        FlatButton save = new FlatButton("Save Changes", null, Theme.hex(0x2563eb));
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> {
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
        });

        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(cancel);
        buttons.add(save);
        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setBackground(Theme.BG);
        body.setBorder(Theme.pad(16, 16, 14, 16));
        body.add(Theme.label("Edit Job " + id, Theme.TITLE, Theme.TEXT), BorderLayout.NORTH);
        body.add(form, BorderLayout.CENTER);
        body.add(buttons, BorderLayout.SOUTH);
        setContentPane(body);
        getRootPane().setDefaultButton(save);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(owner);
    }
}
