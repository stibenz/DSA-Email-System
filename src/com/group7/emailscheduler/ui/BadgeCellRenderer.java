package com.group7.emailscheduler.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.function.IntPredicate;

/**
 * One renderer for every cell of the dark tables: striped rows, a green tint for the RUNNING row,
 * and rounded badges in the badge columns (Order, Status, Event). Badge text with no colour
 * (e.g. "Sched Hr 10", "Manual", "—") is drawn as muted plain text instead.
 * Columns are given as model indexes; the tables have no RowSorter and no column moves, so view == model.
 */
final class BadgeCellRenderer implements TableCellRenderer {
    private final boolean[] badge;
    private final IntPredicate highlightRow;
    private final JLabel text = new JLabel();
    private final JPanel holder = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final Pill pill = new Pill("", Theme.MUTED);
    private static final VectorIcon PLAY = new VectorIcon(VectorIcon.Kind.PLAY, 9);

    /** @param highlightRow true for rows to tint green (the RUNNING job); may be null */
    BadgeCellRenderer(int columnCount, IntPredicate highlightRow, int... badgeColumns) {
        badge = new boolean[columnCount];
        for (int c : badgeColumns) badge[c] = true;
        this.highlightRow = highlightRow;
        text.setOpaque(true);
        text.setBorder(Theme.pad(0, 8, 0, 6));
        holder.add(pill);
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int col) {
        String s = value == null ? "" : String.valueOf(value);
        Color bg = selected ? Theme.SELECTED_ROW
                : highlightRow != null && highlightRow.test(row) ? Theme.RUNNING_ROW
                : row % 2 == 0 ? Theme.PANEL : Theme.ALT_ROW;
        Color c = badge[col] ? Theme.badgeColor(s) : null;
        if (c != null) {
            pill.setText(s);
            pill.setIcon("NOW".equals(s) ? PLAY : null);
            pill.setColor(c, "NOW".equals(s));
            pill.setToolTipText("No address".equals(s) ? "No recipient address: Send Fails at dispatch" : null);
            holder.setBackground(bg);
            return holder;
        }
        text.setText(s);
        text.setToolTipText(s.length() > 18 ? s : null);
        text.setFont(col == 1 ? Theme.BOLD : Theme.BODY);
        text.setForeground(badge[col] ? Theme.MUTED : Theme.TEXT);
        text.setBackground(bg);
        return text;
    }

    /** Applies the shared dark table look and installs a renderer for every column. */
    static JScrollPane style(JTable t, BadgeCellRenderer r) {
        t.setDefaultRenderer(Object.class, r);
        t.setRowHeight(32);
        t.setShowGrid(false);
        t.setIntercellSpacing(new java.awt.Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setBackground(Theme.PANEL);
        t.setForeground(Theme.TEXT);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.getTableHeader().setReorderingAllowed(false);
        JLabel head = new JLabel();
        head.setOpaque(true);
        head.setBackground(Theme.CARD);
        head.setForeground(Theme.MUTED);
        head.setFont(Theme.SMALL_BOLD);
        head.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), Theme.pad(8, 8, 8, 6)));
        t.getTableHeader().setDefaultRenderer((tbl, v, s, f, row, col) -> {
            head.setText(v == null ? "" : v.toString().toUpperCase());
            return head;
        });
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        sp.getViewport().setBackground(Theme.PANEL);
        return sp;
    }
}
