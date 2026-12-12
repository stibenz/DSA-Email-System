package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.dsa.ExecutionHistoryList;
import com.group7.emailscheduler.engine.EmailSchedulerEngine;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/** View 3: the ExecutionHistoryList (doubly linked list) audit trail, oldest-first or newest-first. */
final class HistoryViewPanel extends JPanel {
    private static final String[] COLUMNS = { "Time / Hour", "Job ID", "Subject", "Event", "Details" };
    private static final int[] WIDTHS = { 140, 140, 260, 150, 500 };

    private final EmailSchedulerEngine engine;
    private final HistoryModel model = new HistoryModel();
    private final FlatButton oldest = new FlatButton("Oldest first");
    private final FlatButton newest = new FlatButton("Newest first");
    private final JLabel count = Theme.label(" ", Theme.SMALL, Theme.MUTED);
    private boolean forward = true;

    HistoryViewPanel(EmailSchedulerEngine engine) {
        super(new BorderLayout());
        this.engine = engine;
        setBackground(Theme.BG);
        setBorder(Theme.pad(12, 14, 14, 14));

        oldest.addActionListener(e -> { forward = true; refresh(); });
        newest.addActionListener(e -> { forward = false; refresh(); });
        JPanel bar = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.add(oldest);
        bar.add(newest);
        bar.add(count);

        JTable table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        for (int i = 0; i < WIDTHS.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(WIDTHS[i]);

        JPanel head = Theme.transparent(new BorderLayout(0, 8));
        head.add(Theme.wrapText("Linked Lists: a doubly linked list. Append O(1); traverse forward (head → tail) "
                + "or backward (tail → head) O(n) with no copying or shifting.", Theme.SMALL, Theme.MUTED), BorderLayout.NORTH);
        head.add(bar, BorderLayout.SOUTH);
        JPanel body = Theme.transparent(new BorderLayout(0, 10));
        body.add(head, BorderLayout.NORTH);
        body.add(BadgeCellRenderer.style(table, new BadgeCellRenderer(COLUMNS.length, null, 3)), BorderLayout.CENTER);
        add(Theme.card("Activity History", body), BorderLayout.CENTER);
    }

    void refresh() {
        ExecutionHistoryList.Entry[] list = engine.getHistory(forward);
        model.set(list);
        oldest.setSelected(forward);
        newest.setSelected(!forward);
        count.setText(list.length == 0 ? "No events yet" : list.length + " event(s), " + (forward ? "head → tail" : "tail → head"));
    }

    void clearInputs() { forward = true; }

    private static final class HistoryModel extends AbstractTableModel {
        private ExecutionHistoryList.Entry[] rows = new ExecutionHistoryList.Entry[0];

        void set(ExecutionHistoryList.Entry[] r) {
            rows = r;
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return rows.length; }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int c) { return COLUMNS[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            ExecutionHistoryList.Entry e = rows[r];
            return switch (c) {
                case 0 -> Theme.time(e.getHour());
                case 1 -> e.getJobId();
                case 2 -> e.getSubject();
                case 3 -> e.getAction();
                default -> e.getMessage();
            };
        }
    }
}
