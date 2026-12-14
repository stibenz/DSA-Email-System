package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.JobStatus;
import com.group7.emailscheduler.model.SimulationMetrics;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * View 1: summary counts, the collapsible "Add Email Job" form with the running-job card, the
 * search / filter / sort toolbar, the selected-row actions and the 13-column job table.
 *
 * <p>Table pipeline (each step works on a copy; the heap and BST are never reordered):
 * search (ID = hash lookup, Schedule = BST range search, Name = linear search; all filled boxes must match)
 * -> merge sort -> Filter by Status (linear search). The table has no RowSorter, so a view row is a model row.
 */
final class SchedulerViewPanel extends JPanel {
    private static final String[] COLUMNS = { "Order", "ID", "Recipient", "Subject", "Category", "Priority", "Duration",
        "Schedule", "Dependency", "Status", "Rem", "Start", "Finish" };
    private static final int[] WIDTHS = { 100, 66, 170, 210, 112, 68, 72, 100, 92, 108, 56, 104, 104 };
    private static final String[] SORTS = { "Default Order", "Job ID", "Priority", "Schedule Hour" };
    private static final String[] SORT_KEYS = { "order", "id", "priority", "schedule" };
    private static final boolean[] SORT_ASC = { true, true, false, true };
    private static final String[] STATUSES = { "All", "PENDING", "READY", "RUNNING", "COMPLETED", "CANCELLED" };

    private final MainFrame frame;
    private final EmailSchedulerEngine engine;

    private final JLabel[] metricValues;
    private JobFormPanel form;
    private JLabel formMsg;
    private FlatButton toggleForm;
    private JPanel formBody;
    private RoundPanel runningCard;
    private JLabel runTitle;
    private JLabel runDetail;
    private JProgressBar runProgress;
    private JLabel undoSize;

    private JTextField searchId;
    private JTextField searchSchedule;
    private JTextField searchName;
    private JComboBox<String> filterStatus;
    private JComboBox<String> sortBy;
    private JLabel searchInfo;
    private final int[] statusCounts = new int[STATUSES.length];

    private JLabel selInfo;
    private FlatButton actRun;
    private FlatButton actDisable;
    private FlatButton actEdit;
    private FlatButton actDelete;

    private JobTableModel model;
    private JobTable table;
    private String selectedId;
    private boolean updating; // true while the table is rebuilt, so the selection listener ignores it

    SchedulerViewPanel(MainFrame frame, EmailSchedulerEngine engine) {
        this.frame = frame;
        this.engine = engine;
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(12, 14, 10, 14));
        setLayout(new BorderLayout(0, 10));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BorderLayout(0, 10));
        add(top, BorderLayout.NORTH);

        // ---- summary counts
        JPanel metrics = new JPanel();
        metrics.setOpaque(false);
        metrics.setLayout(new GridLayout(1, 5, 10, 0));
        top.add(metrics, BorderLayout.NORTH);

        RoundPanel totalCard = new RoundPanel();
        totalCard.setBorder(new EmptyBorder(8, 14, 8, 14));
        totalCard.setLayout(new BorderLayout(0, 0));
        metrics.add(totalCard);

        JLabel lblTotal = new JLabel("Total jobs");
        lblTotal.setFont(Theme.SMALL);
        lblTotal.setForeground(Theme.MUTED);
        totalCard.add(lblTotal, BorderLayout.WEST);

        JLabel totalValue = new JLabel("0");
        totalValue.setFont(Theme.TITLE);
        totalValue.setForeground(Theme.TEXT);
        totalCard.add(totalValue, BorderLayout.EAST);

        RoundPanel pendingCard = new RoundPanel();
        pendingCard.setBorder(new EmptyBorder(8, 14, 8, 14));
        pendingCard.setLayout(new BorderLayout(0, 0));
        metrics.add(pendingCard);

        JLabel lblPending = new JLabel("Pending");
        lblPending.setFont(Theme.SMALL);
        lblPending.setForeground(Theme.MUTED);
        pendingCard.add(lblPending, BorderLayout.WEST);

        JLabel pendingValue = new JLabel("0");
        pendingValue.setFont(Theme.TITLE);
        pendingValue.setForeground(Theme.TEXT);
        pendingCard.add(pendingValue, BorderLayout.EAST);

        RoundPanel readyCard = new RoundPanel();
        readyCard.setBorder(new EmptyBorder(8, 14, 8, 14));
        readyCard.setLayout(new BorderLayout(0, 0));
        metrics.add(readyCard);

        JLabel lblReady = new JLabel("Ready");
        lblReady.setFont(Theme.SMALL);
        lblReady.setForeground(Theme.MUTED);
        readyCard.add(lblReady, BorderLayout.WEST);

        JLabel readyValue = new JLabel("0");
        readyValue.setFont(Theme.TITLE);
        readyValue.setForeground(Theme.TEXT);
        readyCard.add(readyValue, BorderLayout.EAST);

        RoundPanel completedCard = new RoundPanel();
        completedCard.setBorder(new EmptyBorder(8, 14, 8, 14));
        completedCard.setLayout(new BorderLayout(0, 0));
        metrics.add(completedCard);

        JLabel lblCompleted = new JLabel("Completed");
        lblCompleted.setFont(Theme.SMALL);
        lblCompleted.setForeground(Theme.MUTED);
        completedCard.add(lblCompleted, BorderLayout.WEST);

        JLabel completedValue = new JLabel("0");
        completedValue.setFont(Theme.TITLE);
        completedValue.setForeground(Theme.TEXT);
        completedCard.add(completedValue, BorderLayout.EAST);

        RoundPanel cancelledCard = new RoundPanel();
        cancelledCard.setBorder(new EmptyBorder(8, 14, 8, 14));
        cancelledCard.setLayout(new BorderLayout(0, 0));
        metrics.add(cancelledCard);

        JLabel lblCancelled = new JLabel("Cancelled");
        lblCancelled.setFont(Theme.SMALL);
        lblCancelled.setForeground(Theme.MUTED);
        cancelledCard.add(lblCancelled, BorderLayout.WEST);

        JLabel cancelledValue = new JLabel("0");
        cancelledValue.setFont(Theme.TITLE);
        cancelledValue.setForeground(Theme.TEXT);
        cancelledCard.add(cancelledValue, BorderLayout.EAST);

        // ---- Add Email Job form + Running Job card
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BorderLayout(10, 0));
        top.add(row, BorderLayout.CENTER);

        RoundPanel formCard = new RoundPanel();
        formCard.setLayout(new BorderLayout(0, 8));
        row.add(formCard, BorderLayout.CENTER);

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BorderLayout(0, 0));
        formCard.add(head, BorderLayout.NORTH);

        JLabel lblAddJob = new JLabel("Add Email Job");
        lblAddJob.setFont(Theme.TITLE);
        lblAddJob.setForeground(Theme.TEXT);
        head.add(lblAddJob, BorderLayout.WEST);

        toggleForm = new FlatButton("Hide Form");
        toggleForm.setFont(Theme.SMALL_BOLD);
        toggleForm.addActionListener(e -> setFormVisible(!formBody.isVisible()));
        head.add(toggleForm, BorderLayout.EAST);

        formBody = new JPanel();
        formBody.setOpaque(false);
        formBody.setLayout(new BorderLayout(0, 6));
        formCard.add(formBody, BorderLayout.CENTER);

        form = new JobFormPanel(4);
        formBody.add(form, BorderLayout.CENTER);

        JPanel formSouth = new JPanel();
        formSouth.setOpaque(false);
        formSouth.setLayout(new BorderLayout(0, 0));
        formBody.add(formSouth, BorderLayout.SOUTH);

        formMsg = new JLabel(" ");
        formMsg.setFont(Theme.SMALL);
        formMsg.setForeground(Theme.GREEN);
        formSouth.add(formMsg, BorderLayout.CENTER);

        JPanel formButtons = new JPanel();
        formButtons.setOpaque(false);
        formButtons.setLayout(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        formSouth.add(formButtons, BorderLayout.EAST);

        FlatButton queue = new FlatButton("+ Queue Email Job", null, new Color(0x2563eb));
        queue.addActionListener(e -> queueJob());
        formButtons.add(queue);

        runningCard = new RoundPanel();
        runningCard.setPreferredSize(new Dimension(300, 10));
        runningCard.setLayout(new BorderLayout(0, 8));
        row.add(runningCard, BorderLayout.EAST);

        JLabel lblRunning = new JLabel("Running Job");
        lblRunning.setFont(Theme.TITLE);
        lblRunning.setForeground(Theme.TEXT);
        runningCard.add(lblRunning, BorderLayout.NORTH);

        JPanel runningBody = new JPanel();
        runningBody.setOpaque(false);
        runningBody.setLayout(new GridLayout(4, 1, 0, 4));
        runningCard.add(runningBody, BorderLayout.CENTER);

        runTitle = new JLabel("Core idle");
        runTitle.setFont(Theme.BOLD);
        runTitle.setForeground(Theme.MUTED);
        runningBody.add(runTitle);

        runDetail = new JLabel(" ");
        runDetail.setFont(Theme.SMALL);
        runDetail.setForeground(Theme.MUTED);
        runningBody.add(runDetail);

        runProgress = new JProgressBar();
        runProgress.setStringPainted(true);
        runProgress.setVisible(false);
        runningBody.add(runProgress);

        undoSize = new JLabel("Undo stack size: 0");
        undoSize.setFont(Theme.SMALL);
        undoSize.setForeground(Theme.MUTED);
        runningBody.add(undoSize);

        // ---- Job Dashboard
        RoundPanel dashboardCard = new RoundPanel();
        dashboardCard.setLayout(new BorderLayout(0, 8));
        add(dashboardCard, BorderLayout.CENTER);

        JLabel lblDashboard = new JLabel("Job Dashboard");
        lblDashboard.setFont(Theme.TITLE);
        lblDashboard.setForeground(Theme.TEXT);
        dashboardCard.add(lblDashboard, BorderLayout.NORTH);

        JPanel dashboard = new JPanel();
        dashboard.setOpaque(false);
        dashboard.setLayout(new BorderLayout(0, 8));
        dashboardCard.add(dashboard, BorderLayout.CENTER);

        JPanel tools = new JPanel();
        tools.setOpaque(false);
        tools.setLayout(new GridLayout(3, 1, 0, 2));
        dashboard.add(tools, BorderLayout.NORTH);

        JPanel searchRow = new JPanel();
        searchRow.setOpaque(false);
        searchRow.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 2));
        tools.add(searchRow);

        JLabel lblSearchId = new JLabel("Search by ID");
        lblSearchId.setFont(Theme.SMALL_BOLD);
        lblSearchId.setForeground(Theme.MUTED);
        searchRow.add(lblSearchId);

        searchId = new JTextField();
        searchId.setColumns(9);
        searchId.setToolTipText("Exact job ID, e.g. EM-101");
        searchRow.add(searchId);

        JLabel lblSearchSchedule = new JLabel("  Search by Schedule");
        lblSearchSchedule.setFont(Theme.SMALL_BOLD);
        lblSearchSchedule.setForeground(Theme.MUTED);
        searchRow.add(lblSearchSchedule);

        searchSchedule = new JTextField();
        searchSchedule.setColumns(9);
        searchSchedule.setToolTipText("Hour 0-23, a range like 8-12, or \"manual\"");
        searchRow.add(searchSchedule);

        JLabel lblSearchName = new JLabel("  Search by Name");
        lblSearchName.setFont(Theme.SMALL_BOLD);
        lblSearchName.setForeground(Theme.MUTED);
        searchRow.add(lblSearchName);

        searchName = new JTextField();
        searchName.setColumns(12);
        searchName.setToolTipText("Part of the subject or recipient");
        searchRow.add(searchName);

        FlatButton clear = new FlatButton("Clear");
        clear.addActionListener(e -> clearFilters());
        searchRow.add(clear);

        searchInfo = new JLabel(" ");
        searchInfo.setFont(Theme.SMALL);
        searchInfo.setForeground(Theme.MUTED);
        searchRow.add(searchInfo);

        JPanel infoRow = new JPanel();
        infoRow.setOpaque(false);
        infoRow.setLayout(new BorderLayout(0, 0));
        tools.add(infoRow);

        JPanel filters = new JPanel();
        filters.setOpaque(false);
        filters.setLayout(new FlowLayout(FlowLayout.LEFT, 6, 2));
        infoRow.add(filters, BorderLayout.WEST);

        JLabel lblFilter = new JLabel("Filter by Status");
        lblFilter.setFont(Theme.SMALL_BOLD);
        lblFilter.setForeground(Theme.MUTED);
        filters.add(lblFilter);

        filterStatus = new JComboBox<>();
        filterStatus.setModel(new DefaultComboBoxModel<>(STATUSES));
        filters.add(filterStatus);

        JLabel lblSort = new JLabel("  Sort by");
        lblSort.setFont(Theme.SMALL_BOLD);
        lblSort.setForeground(Theme.MUTED);
        filters.add(lblSort);

        sortBy = new JComboBox<>();
        sortBy.setModel(new DefaultComboBoxModel<>(SORTS));
        filters.add(sortBy);


        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        tools.add(actions);

        selInfo = new JLabel("Click a row to select a job.");
        selInfo.setFont(Theme.BODY);
        selInfo.setForeground(Theme.MUTED);
        selInfo.setPreferredSize(new Dimension(430, 26)); // fixed, so the buttons do not jump when the selection changes
        selInfo.setToolTipText("Run / Disable / Edit / Delete act on this job");
        actions.add(selInfo);

        actRun = new FlatButton("Run", null, new Color(0x166534));
        actRun.setToolTipText("Manual bypass: run now, skipping schedule and priority (only when IDLE and its dependency is COMPLETED)");
        actRun.addActionListener(e -> withSelected(id -> frame.perform("Run blocked", () -> {
            engine.manualBypassRun(id);
            if (engine.getJob(id).getStatus() == JobStatus.CANCELLED) return null; // Send Fail: MainFrame shows the failure
            return id + " is now RUNNING (manual bypass: skipped its schedule and the priority queue)";
        })));
        actions.add(actRun);

        actDisable = new FlatButton("Disable");
        actDisable.setToolTipText("Mark the job CANCELLED so it never runs");
        actDisable.addActionListener(e -> withSelected(id -> frame.perform("Disable blocked", () -> {
            engine.disableJob(id);
            return id + " disabled: it is now CANCELLED and will not run";
        })));
        actions.add(actDisable);

        actEdit = new FlatButton("Edit");
        actEdit.setToolTipText("Edit a PENDING or READY job");
        actEdit.addActionListener(e -> withSelected(this::openEdit));
        actions.add(actEdit);

        actDelete = new FlatButton("Delete", null, new Color(0x7f1d1d));
        actDelete.setToolTipText("Remove from every structure (Undo restores it)");
        actDelete.addActionListener(e -> withSelected(id -> frame.perform("Delete blocked", () -> {
            engine.deleteJob(id);
            return "Deleted " + id + " (Undo to restore)";
        })));
        actions.add(actDelete);

        JScrollPane tableScroll = new JScrollPane();
        tableScroll.setBorder(new LineBorder(Theme.BORDER));
        tableScroll.getViewport().setBackground(Theme.PANEL);
        dashboard.add(tableScroll, BorderLayout.CENTER);

        model = new JobTableModel();
        table = new JobTable();
        table.setModel(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tableScroll.setViewportView(table);

        // ---- behaviour (not part of the visual design)
        metricValues = new JLabel[] { totalValue, pendingValue, readyValue, completedValue, cancelledValue };
        DocumentListener retype = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshTable(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshTable(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshTable(); }
        };
        for (JTextField f : new JTextField[] { searchId, searchSchedule, searchName }) f.getDocument().addDocumentListener(retype);
        filterStatus.addActionListener(e -> refreshTable());
        sortBy.addActionListener(e -> refreshTable());
        ListCellRenderer<? super String> base = filterStatus.getRenderer();
        filterStatus.setRenderer((list, v, i, sel, foc) -> {
            int k = 0;
            while (k < STATUSES.length && !STATUSES[k].equals(v)) k++;
            String text = k < STATUSES.length ? v + " (" + statusCounts[k] + ")" : v;
            return base.getListCellRendererComponent(list, text, i, sel, foc);
        });
        for (int i = 0; i < WIDTHS.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(WIDTHS[i]);
            // only Recipient and Subject give up width on narrow windows; the rest keep their full text
            table.getColumnModel().getColumn(i).setMinWidth(i == 2 || i == 3 ? 90 : WIDTHS[i]);
        }
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || updating) return;
            int r = table.getSelectedRow();
            selectedId = r < 0 ? null : model.rows[table.convertRowIndexToModel(r)].getId();
            updateActionBar();
        });
        BadgeCellRenderer.style(table, new BadgeCellRenderer(COLUMNS.length,
                r -> model.rows[r].getStatus() == JobStatus.RUNNING, 0, 9));
        updateActionBar();
    }

    // ------------------------------------------------------------------ refresh

    void refresh() {
        SimulationMetrics m = engine.getMetrics();
        int[] values = { m.totalJobs(), m.pending(), m.ready(), m.completed(), m.cancelled() };
        for (int i = 0; i < values.length; i++) metricValues[i].setText(String.valueOf(values[i]));
        int[] counts = { m.totalJobs(), m.pending(), m.ready(), engine.getRunning() == null ? 0 : 1, m.completed(), m.cancelled() };
        System.arraycopy(counts, 0, statusCounts, 0, counts.length);
        filterStatus.repaint();

        form.fillRequires(engine.getJobs(), null, null);
        EmailJob run = engine.getRunning();
        if (run == null) {
            runTitle.setText("Core idle");
            runTitle.setForeground(Theme.MUTED);
            runDetail.setText("No job is running. The highest-priority READY job starts next hour.");
            runProgress.setVisible(false);
        } else {
            int done = run.getDuration() - run.getRemainingHours();
            runTitle.setText(run.getId() + "  ·  RUNNING  ·  priority " + run.getPriority());
            runTitle.setForeground(Theme.GREEN);
            runDetail.setText(run.getSubject() + " → " + run.getRecipient());
            runDetail.setToolTipText(runDetail.getText());
            runProgress.setMaximum(run.getDuration());
            runProgress.setValue(done);
            runProgress.setString(Theme.hrs(run.getRemainingHours()) + " left of " + Theme.hrs(run.getDuration())
                    + " (started " + Theme.time(run.getStartHour()) + ")");
            runProgress.setVisible(true);
        }
        undoSize.setText("Undo stack size: " + engine.getUndoSize() + "  (cleared every hour)");
        refreshTable();
    }

    /** search -> sort -> filter, then restores the selected row by id. */
    private void refreshTable() {
        EmailJob[] order = engine.getProjectedExecutionOrder(); // fresh Order labels / ranks for every job
        EmailJob[] jobs = engine.getJobs();
        String error = null;
        boolean searching = false;
        try {
            String id = searchId.getText().trim();
            if (!id.isEmpty()) { jobs = intersect(jobs, engine.searchById(id)); searching = true; }
            String sch = searchSchedule.getText().trim();
            if (!sch.isEmpty()) {
                int[] range = parseHours(sch);
                jobs = intersect(jobs, engine.searchBySchedule(range[0], range[1]));
                searching = true;
            }
            String name = searchName.getText().trim();
            if (!name.isEmpty()) { jobs = intersect(jobs, engine.searchByName(name)); searching = true; }
        } catch (IllegalArgumentException ex) {
            error = ex.getMessage();
            jobs = new EmailJob[0];
        }
        int s = sortBy.getSelectedIndex();
        jobs = EmailSchedulerEngine.sortJobs(jobs, SORT_KEYS[s], SORT_ASC[s]);
        String status = (String) filterStatus.getSelectedItem();
        jobs = EmailSchedulerEngine.filterByStatus(jobs, status);

        if (error != null) {
            searchInfo.setForeground(Theme.AMBER);
            searchInfo.setText(error);
        } else {
            searchInfo.setForeground(Theme.MUTED);
            searchInfo.setText(order.length == 0 ? "No jobs yet: add one above, or click Presets in the top bar."
                    : searching || !"All".equals(status) ? "Showing " + jobs.length + " of " + order.length + " jobs"
                    : "Showing all " + order.length + " jobs");
        }

        updating = true;
        model.setRows(jobs);
        int keep = -1;
        for (int i = 0; i < jobs.length; i++) if (jobs[i].getId().equals(selectedId)) keep = i;
        if (keep >= 0) table.setRowSelectionInterval(keep, keep);
        else selectedId = null; // deleted, undone, or hidden by the search / filter
        updating = false;
        updateActionBar();
    }

    private void updateActionBar() {
        EmailJob j = selectedId == null ? null : engine.getJob(selectedId);
        if (j == null) {
            selInfo.setText("Click a row to select a job.");
            selInfo.setForeground(Theme.MUTED);
        } else {
            String subj = j.getSubject().length() > 34 ? j.getSubject().substring(0, 34) + "…" : j.getSubject();
            selInfo.setText("Selected: " + j.getId() + " — " + subj + "  [" + j.getStatus() + "]");
            selInfo.setForeground(Theme.TEXT);
        }
        // every action stays clickable for any selected job, so a blocked action always explains itself
        for (FlatButton b : new FlatButton[] { actRun, actDisable, actEdit, actDelete }) b.setEnabled(j != null);
    }

    // ------------------------------------------------------------------ actions

    private void withSelected(java.util.function.Consumer<String> action) {
        if (selectedId != null) action.accept(selectedId);
    }

    private void openEdit(String id) {
        EmailJob j = engine.getJob(id);
        if (j == null) return;
        if (j.getStatus() != JobStatus.PENDING && j.getStatus() != JobStatus.READY) {
            frame.warn("Edit blocked", id + " is " + j.getStatus() + ". Only PENDING or READY jobs can be edited.");
            return;
        }
        new EditJobDialog(frame, engine, j).setVisible(true);
    }

    private void queueJob() {
        String err = form.check();
        if (err != null) {
            frame.warn("Job not added", err);
            if (form.recipientInvalid()) form.recipient.requestFocusInWindow(); // back to the red field after the popup
            return;
        }
        EmailJob[] created = new EmailJob[1];
        boolean ok = frame.perform("Job not added", () -> {
            created[0] = engine.createJob(null, form.recipient.getText(), form.subject.getText(), form.categoryName(),
                    form.priorityValue(), form.durationValue(), form.scheduledHour(engine.getCurrentHour()), form.requiresId());
            return "Created " + created[0].getId();
        });
        if (ok) {
            EmailJob j = created[0];
            formMsg.setForeground(j.hasRecipient() ? Theme.GREEN : Theme.AMBER);
            formMsg.setText("Added " + j.getId() + " — " + j.getSubject() + " · " + Theme.schedule(j)
                    + (j.getDependsOn() == null ? "" : " · requires " + j.getDependsOn())
                    + (j.hasRecipient() ? "" : " · no address: it will Send Fail when dispatched"));
            form.recipient.setText("");
            form.subject.setText("");
        }
    }

    private void setFormVisible(boolean show) {
        formBody.setVisible(show);
        runningCard.setVisible(show);
        toggleForm.setText(show ? "Hide Form" : "Show Form");
        revalidate();
    }

    private void clearFilters() {
        searchId.setText("");
        searchSchedule.setText("");
        searchName.setText("");
        filterStatus.setSelectedIndex(0);
        sortBy.setSelectedIndex(0);
        refreshTable();
    }

    /** Used by Reset / Reload: empties every input and the selection. */
    void clearInputs() {
        selectedId = null;
        form.clear();
        formMsg.setText(" ");
        clearFilters();
        setFormVisible(true);
    }

    // ------------------------------------------------------------------ helpers

    /** "13" -> {13,13}; "8-12" -> {8,12}; "manual" -> {-1,-1}. */
    private static int[] parseHours(String s) {
        if (s.equalsIgnoreCase("manual")) return new int[] { EmailJob.MANUAL, EmailJob.MANUAL };
        String bad = "Schedule search: enter an hour 0-23, a range like 8-12, or \"manual\"";
        try {
            int dash = s.indexOf('-', 1);
            int a = Integer.parseInt((dash < 0 ? s : s.substring(0, dash)).trim());
            int b = dash < 0 ? a : Integer.parseInt(s.substring(dash + 1).trim());
            if (a < 0 || b > 23 || a > b) throw new IllegalArgumentException(bad);
            return new int[] { a, b };
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(bad);
        }
    }

    /** Jobs of {@code a} that are also in {@code b}, keeping a's order. O(|a|·|b|), both are small. */
    private static EmailJob[] intersect(EmailJob[] a, EmailJob[] b) {
        EmailJob[] tmp = new EmailJob[a.length];
        int k = 0;
        for (EmailJob x : a) for (EmailJob y : b) if (x == y) { tmp[k++] = x; break; }
        EmailJob[] out = new EmailJob[k];
        System.arraycopy(tmp, 0, out, 0, k);
        return out;
    }

    /** Fills the width while every column fits at its minimum; otherwise scrolls sideways instead of clipping. */
    static final class JobTable extends JTable {
        @Override public boolean getScrollableTracksViewportWidth() {
            int min = 0;
            for (int i = 0; i < getColumnCount(); i++) min += getColumnModel().getColumn(i).getMinWidth();
            return getParent() == null || getParent().getWidth() >= min;
        }
    }

    /** Read-only 13-column model over an array snapshot. */
    static final class JobTableModel extends AbstractTableModel {
        EmailJob[] rows = new EmailJob[0];

        void setRows(EmailJob[] r) {
            rows = r;
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return rows.length; }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int c) { return COLUMNS[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            EmailJob j = rows[r];
            return switch (c) {
                case 0 -> j.getOrderLabel();
                case 1 -> j.getId();
                case 2 -> j.hasRecipient() ? j.getRecipient() : "(no address)";
                case 3 -> j.getSubject();
                case 4 -> j.getCategory().label();
                case 5 -> j.getPriority();
                case 6 -> Theme.hrs(j.getDuration());
                case 7 -> Theme.schedule(j);
                case 8 -> j.getDependsOn() == null ? "None" : j.getDependsOn();
                case 9 -> j.getStatus().name();
                case 10 -> Theme.hrs(j.getRemainingHours());
                case 11 -> Theme.time(j.getStartHour());
                // Finish = Start + Duration: non-preemptive single core, so a RUNNING job's finish is already fixed
                default -> j.getFinishHour() >= 0 ? Theme.time(j.getFinishHour())
                        : j.getStatus() == JobStatus.RUNNING ? Theme.time(j.getStartHour() + j.getDuration()) : "-";
            };
        }
    }
}
