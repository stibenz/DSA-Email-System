package com.group7.emailscheduler;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.ui.MainFrame;

import javax.swing.SwingUtilities;

/** Entry point: builds and shows the Swing desktop window on the Event Dispatch Thread. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> MainFrame.create(new EmailSchedulerEngine()).setVisible(true));
    }
}
