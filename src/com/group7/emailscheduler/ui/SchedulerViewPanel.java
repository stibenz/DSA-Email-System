package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.JobStatus;
import com.group7.emailscheduler.model.SimulationMetrics;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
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
    private static final String[] SORTS = { "Execution Order (Next Up)", "Job ID", "Priority", "Schedule Hour" };
    private static final String[] SORT_KEYS = { "order", "id", "priority", "schedule" };
    private static final boolean[] SORT_ASC = { true, true, false, true };
    private static final String[] STATUSES = { "All", "PENDING", "READY", "RUNNING", "COMPLETED", "CANCELLED" };
    private static final String[][] SAMPLES = {
        { "juan.delacruz@school.edu.ph", "Enrollment confirmation for 2nd semester", "TRANSACTIONAL", "9", "1" },
        { "parents@school.edu.ph", "Reminder: PTA meeting on Friday, 3:00 PM", "NEWSLETTER", "4", "2" },
        { "accounting@school.edu.ph", "Tuition statement: balance due", "BILLING", "7", "2" },
        { "maria.santos@gmail.com", "Follow-up: library book overdue", "FOLLOW_UP", "3", "1" },
    };

    private final MainFrame frame;
    private final EmailSchedulerEngine engine;

    private final JLabel[] metricValues = new JLabel[5];
    private final JobFormPanel form = new JobFormPanel(4);
    private final JLabel formMsg = Theme.label(" ", Theme.SMALL, Theme.GREEN);
    private final FlatButton toggleForm = new FlatButton("Hide Form");
    private final JPanel formBody = Theme.transparent(new BorderLayout(0, 6));
    private final JPanel runningCard;
    private final JLabel runTitle = Theme.label("Core idle", Theme.BOLD, Theme.MUTED);
    private final JLabel runDetail = Theme.label(" ", Theme.SMALL, Theme.MUTED);
    private final JProgressBar runProgress = new JProgressBar();
    private final JLabel undoSize = Theme.label("Undo stack size: 0", Theme.SMALL, Theme.MUTED);
    private int sampleIdx;

    private final JTextField searchId = new JTextField(9);
    private final JTextField searchSchedule = new JTextField(9);
    private final JTextField searchName = new JTextField(12);
    private final JComboBox<String> filterStatus = new JComboBox<>(STATUSES);
    private final JComboBox<String> sortBy = new JComboBox<>(SORTS);
    private final JLabel searchInfo = Theme.label(" ", Theme.SMALL, Theme.MUTED);
    private final int[] statusCounts = new int[STATUSES.length];

    private final JLabel selInfo = Theme.label("Click a row to select a job.", Theme.BODY, Theme.MUTED);
    private final FlatButton actRun = new FlatButton("Run", null, Theme.hex(0x166534));
    private final FlatButton actDisable = new FlatButton("Disable");
    private final FlatButton actEdit = new FlatButton("Edit");
    private final FlatButton actDelete = new FlatButton("Delete", null, Theme.hex(0x7f1d1d));

    private final JobTableModel model = new JobTableModel();
    private final JTable table = new JTable(model) {
        /** Fill the width while every column fits at its minimum; otherwise scroll sideways instead of clipping. */
        @Override public boolean getScrollableTracksViewportWidth() {
            int min = 0;
            for (int i = 0; i < getColumnCount(); i++) min += getColumnModel().getColumn(i).getMinWidth();
            return getParent() == null || getParent().getWidth() >= min;
        }
    };
    private String selectedId;
    private boolean updating; // true while the table is rebuilt, so the selection listener ignores it

    SchedulerViewPanel(MainFrame frame, EmailSchedulerEngine engine) {
        super(new BorderLayout(0, 10));
        this.frame = frame;
        this.engine = engine;
        setBackground(Theme.BG);
        setBorder(Theme.pad(12, 14, 10, 14));

        JPanel top = Theme.transparent(new BorderLayout(0, 10));
        top.add(metrics(), BorderLayout.NORTH);
        runningCard = Theme.card("Running Job", runningBody());
        runningCard.setPreferredSize(new Dimension(300, 10));
        JPanel row = Theme.transparent(new BorderLayout(10, 0));
        row.add(Theme.card(null, formCard()), BorderLayout.CENTER);
        row.add(runningCard, BorderLayout.EAST);
        top.add(row, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(Theme.card("Job Dashboard", dashboard()), BorderLayout.CENTER);
        updateActionBar();
    }

    // ------------------------------------------------------------------ building

    private JComponent metrics() {
        String[] names = { "Total jobs", "Pending", "Ready", "Completed", "Cancelled" };
        JPanel p = Theme.transparent(new GridLayout(1, 5, 10, 0));
        for (int i = 0; i < names.length; i++) {
            metricValues[i] = Theme.label("0", Theme.TITLE, Theme.TEXT);
            JPanel m = Theme.transparent(new BorderLayout());
            m.add(Theme.label(names[i], Theme.SMALL, Theme.MUTED), BorderLayout.WEST);
            m.add(metricValues[i], BorderLayout.EAST);
            JPanel c = Theme.card(null, m);
            c.setBorder(Theme.pad(8, 14, 8, 14));
            p.add(c);
        }
        return p;
    }

    private JComponent formCard() {
        JPanel head = Theme.transparent(new BorderLayout());
        head.add(Theme.label("Add Email Job", Theme.TITLE, Theme.TEXT), BorderLayout.WEST);
        toggleForm.setFont(Theme.SMALL_BOLD);
        toggleForm.addActionListener(e -> setFormVisible(!formBody.isVisible()));
        head.add(toggleForm, BorderLayout.EAST);

        FlatButton sample = new FlatButton("Quick Fill Sample");
        FlatButton queue = new FlatButton("+ Queue Email Job", null, Theme.hex(0x2563eb));
        sample.addActionListener(e -> quickFill());
        queue.addActionListener(e -> queueJob());
        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(sample);
        buttons.add(queue);
        JPanel south = Theme.transparent(new BorderLayout());
        south.add(formMsg, BorderLayout.CENTER);
        south.add(buttons, BorderLayout.EAST);
        formBody.add(form, BorderLayout.CENTER);
        formBody.add(south, BorderLayout.SOUTH);

        JPanel p = Theme.transparent(new BorderLayout(0, 8));
        p.add(head, BorderLayout.NORTH);
        p.add(formBody, BorderLayout.CENTER);
        return p;
    }

    private JComponent runningBody() {
        runProgress.setStringPainted(true);
        runProgress.setVisible(false);
        JPanel p = Theme.transparent(new GridLayout(4, 1, 0, 4));
        p.add(runTitle);
        p.add(runDetail);
        p.add(runProgress);
        p.add(undoSize);
        return p;
    }

    private JComponent dashboard() {
        DocumentListener retype = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshTable(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshTable(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshTable(); }
        };
        searchId.setToolTipText("Exact job ID, e.g. EM-101 (EmailJobHashTable lookup, O(1) average)");
        searchSchedule.setToolTipText("Hour 0-23, a range like 8-12, or \"manual\" (ScheduledTickBST range search)");
        searchName.setToolTipText("Part of the subject or recipient (linear search)");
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
        FlatButton clear = new FlatButton("Clear");
        clear.addActionListener(e -> clearFilters());

        JPanel searchRow = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 6, 2));
        searchRow.add(Theme.label("Search by ID", Theme.SMALL_BOLD, Theme.MUTED));
        searchRow.add(searchId);
        searchRow.add(Theme.label("  Search by Schedule", Theme.SMALL_BOLD, Theme.MUTED));
        searchRow.add(searchSchedule);
        searchRow.add(Theme.label("  Search by Name", Theme.SMALL_BOLD, Theme.MUTED));
        searchRow.add(searchName);
        searchRow.add(clear);
        searchRow.add(searchInfo);

        JPanel filters = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 6, 2));
        filters.add(Theme.label("Filter by Status", Theme.SMALL_BOLD, Theme.MUTED));
        filters.add(filterStatus);
        filters.add(Theme.label("  Sort by", Theme.SMALL_BOLD, Theme.MUTED));
        filters.add(sortBy);
        JLabel caption = Theme.label("ID: hashing O(1) · Schedule: BST O(h + k) · Name / Status: linear O(n) · Sort: merge sort O(n log n)",
                Theme.SMALL, Theme.MUTED);
        caption.setToolTipText("Execution Order = copy of the Max-Heap emptied with extractMax + BST in-order walk; the live heap is never changed");
        JPanel infoRow = Theme.transparent(new BorderLayout());
        infoRow.add(filters, BorderLayout.WEST);
        caption.setHorizontalAlignment(JLabel.RIGHT);
        infoRow.add(caption, BorderLayout.CENTER); // CENTER truncates with "..." on narrow windows instead of overlapping

        actRun.setToolTipText("Manual bypass: run now, skipping schedule and priority (only when IDLE and its dependency is COMPLETED)");
        actDisable.setToolTipText("Mark CANCELLED and remove from the heap / BST");
        actEdit.setToolTipText("Edit a PENDING or READY job");
        actDelete.setToolTipText("Remove from every structure (Undo restores it)");
        actRun.addActionListener(e -> withSelected(id -> frame.perform("Run blocked", () -> {
            engine.manualBypassRun(id);
            if (engine.getJob(id).getStatus() == JobStatus.CANCELLED) return null; // Send Fail: MainFrame shows the failure
            return id + " is now RUNNING (manual bypass: skipped its schedule and the priority queue)";
        })));
        actDisable.addActionListener(e -> withSelected(id -> frame.perform("Disable blocked", () -> {
            engine.disableJob(id);
            return id + " disabled: CANCELLED and removed from the heap / BST";
        })));
        actDelete.addActionListener(e -> withSelected(id -> frame.perform("Delete blocked", () -> {
            engine.deleteJob(id);
            return "Deleted " + id + " (Undo to restore)";
        })));
        actEdit.addActionListener(e -> withSelected(this::openEdit));
        selInfo.setPreferredSize(new Dimension(430, 26)); // fixed, so the buttons do not jump when the selection changes
        selInfo.setToolTipText("Run / Disable / Edit / Delete act on this job");
        JPanel actions = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actions.add(selInfo);
        for (FlatButton b : new FlatButton[] { actRun, actDisable, actEdit, actDelete }) actions.add(b);

        JPanel tools = Theme.transparent(new GridLayout(3, 1, 0, 2));
        tools.add(searchRow);
        tools.add(infoRow);
        tools.add(actions);

        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        for (int i = 0; i < WIDTHS.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(WIDTHS[i]);
            // only Recipient and Subject give up width on narrow windows; the rest keep their full text
            table.getColumnModel().getColumn(i).setMinWidth(i == 2 || i == 3 ? 90 : WIDTHS[i]);
        }
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || updating) return;
            int row = table.getSelectedRow();
            selectedId = row < 0 ? null : model.rows[table.convertRowIndexToModel(row)].getId();
            updateActionBar();
        });
        BadgeCellRenderer r = new BadgeCellRenderer(COLUMNS.length,
                row -> model.rows[row].getStatus() == JobStatus.RUNNING, 0, 9);

        JPanel p = Theme.transparent(new BorderLayout(0, 8));
        p.add(tools, BorderLayout.NORTH);
        p.add(BadgeCellRenderer.style(table, r), BorderLayout.CENTER);
        return p;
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
        undoSize.setText("Undo stack size: " + engine.getUndoSize() + "  (LIFO, cleared every hour)");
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

    private void quickFill() {
        String[] s = SAMPLES[sampleIdx++ % SAMPLES.length];
        form.recipient.setText(s[0]);
        form.subject.setText(s[1]);
        form.category.setSelectedItem(s[2]);
        form.priority.setSelectedItem(Integer.parseInt(s[3]));
        form.duration.setValue(Integer.parseInt(s[4]));
        form.mode.setSelectedItem(JobFormPanel.SCHEDULED);
        form.hour.setSelectedIndex((engine.getCurrentHour() + 1) % EmailJob.HOURS_PER_DAY); // next hour, so it triggers soon
        formMsg.setForeground(Theme.ACCENT);
        formMsg.setText("Sample filled in. Review or change it, then press + Queue Email Job.");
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
        sampleIdx = 0;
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

    /** Read-only 13-column model over an array snapshot. */
    private static final class JobTableModel extends AbstractTableModel {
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
                case 4 -> j.getCategory().name();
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
