package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.dsa.ExecutionHistoryList;
import com.group7.emailscheduler.engine.EmailSchedulerEngine;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/** View 3: the ExecutionHistoryList (doubly linked list) audit trail, oldest-first or newest-first. */final class HistoryViewPanel extends JPanel {
    private static final String[] COLUMNS = { "Time / Hour", "Job ID", "Subject", "Event", "Details" };
    // min / preferred / max per column; only Subject and Details grow, so they absorb the extra width
    private static final int[] MIN = { 145, 115, 240, 115, 360 };
    private static final int[] PREF = { 165, 130, 300, 130, 470 };
    private static final int[] MAX = { 200, 160, Integer.MAX_VALUE, 160, Integer.MAX_VALUE };
    private static final int ROW_H = 34;

    private final EmailSchedulerEngine engine;
    private HistoryModel model;
    private FlatButton oldest;
    private FlatButton newest;
    private JLabel count;
    private JTable table;
    private boolean forward = true;

    HistoryViewPanel(EmailSchedulerEngine engine) {
        this.engine = engine;
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(12, 14, 14, 14));
        setLayout(new BorderLayout(0, 0));

        RoundPanel card = new RoundPanel();
        card.setLayout(new BorderLayout(0, 8));
        add(card, BorderLayout.CENTER);

        JLabel lblTitle = new JLabel("Activity History");
        lblTitle.setFont(Theme.TITLE);
        lblTitle.setForeground(Theme.TEXT);
        card.add(lblTitle, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BorderLayout(0, 10));
        card.add(body, BorderLayout.CENTER);

        JPanel bar = new JPanel();
        bar.setOpaque(false);
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 0));
        body.add(bar, BorderLayout.NORTH);

        oldest = new FlatButton("Oldest first");
        oldest.addActionListener(e -> { forward = true; refresh(); });
        bar.add(oldest);

        newest = new FlatButton("Newest first");
        newest.addActionListener(e -> { forward = false; refresh(); });
        bar.add(newest);

        count = new JLabel(" ");
        count.setFont(Theme.SMALL);
        count.setForeground(Theme.MUTED);
        bar.add(count);

        JScrollPane tableScroll = new JScrollPane();
        tableScroll.setBorder(new LineBorder(Theme.BORDER));
        tableScroll.getViewport().setBackground(Theme.PANEL);
        body.add(tableScroll, BorderLayout.CENTER);

        model = new HistoryModel();
        table = new JTable();
        table.setModel(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        tableScroll.setViewportView(table);

        BadgeCellRenderer base = new BadgeCellRenderer(COLUMNS.length, null, 3);
        BadgeCellRenderer.style(table, base);
        table.setRowHeight(ROW_H);
        // Subject and Details word-wrap (row grows) instead of cutting text with "..."
        TableCellRenderer wrapping = (t, v, sel, f, row, col) -> {
            wrap.setBackground(base.getTableCellRendererComponent(t, v, sel, f, row, col).getBackground());
            wrap.setText(v == null ? "" : v.toString());
            return wrap;
        };
        for (int i = 0; i < PREF.length; i++) {
            TableColumn c = table.getColumnModel().getColumn(i);
            c.setMinWidth(MIN[i]);
            c.setMaxWidth(MAX[i]);
            c.setPreferredWidth(PREF[i]);
            if (i == 2 || i == 4) c.setCellRenderer(wrapping);
        }
        wrap.setLineWrap(true);
        wrap.setWrapStyleWord(true);
        wrap.setFont(Theme.BODY);
        wrap.setForeground(Theme.TEXT);
        wrap.setBorder(new EmptyBorder(8, 10, 4, 10));
        table.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { fitRowHeights(); }
        });
        table.getTableHeader().addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { fitRowHeights(); } // after a column drag
        });
    }

    private final JTextArea wrap = new JTextArea();

    /** Grows each row to fit its wrapped Subject / Details text (never below ROW_H). */
    private void fitRowHeights() {
        for (int r = 0; r < table.getRowCount(); r++) {
            int h = ROW_H;
            for (int c : new int[] { 2, 4 }) {
                wrap.setText(String.valueOf(table.getValueAt(r, c)));
                wrap.setSize(table.getColumnModel().getColumn(c).getWidth(), Short.MAX_VALUE);
                h = Math.max(h, wrap.getPreferredSize().height);
            }
            if (table.getRowHeight(r) != h) table.setRowHeight(r, h);
        }
    }

    void refresh() {
        ExecutionHistoryList.Entry[] list = engine.getHistory(forward);
        model.set(list);
        fitRowHeights();
        oldest.setSelected(forward);
        newest.setSelected(!forward);
        count.setText(list.length == 0 ? "No events yet" : list.length + " event(s), " + (forward ? "oldest first" : "newest first"));
    }

    void clearInputs() { forward = true; }

    static final class HistoryModel extends AbstractTableModel {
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
