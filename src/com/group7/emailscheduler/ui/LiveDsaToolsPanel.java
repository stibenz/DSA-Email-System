package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.dsa.EmailQuotaOptimizer;
import com.group7.emailscheduler.dsa.GanttTimelineArray;
import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.CubicCurve2D;

/**
 * View 2: live pictures of the DSA structures inside the engine (queue, heap, dependency graph, schedule
 * BST, Gantt array) and the interactive Knapsack Quota Optimizer. Everything is re-read on each refresh.
 */
final class LiveDsaToolsPanel extends JPanel {
    private final MainFrame frame;
    private final EmailSchedulerEngine engine;

    private final ChipStrip queue = new ChipStrip("Empty");
    private final HeapView heapView = new HeapView();
    private final ChipStrip heapArray = new ChipStrip("Heap is empty");
    private final GraphView graphView = new GraphView();
    private final ChipStrip depOrder = new ChipStrip("No jobs");
    private final ChipStrip bst = new ChipStrip("Empty: no waiting jobs are indexed");
    private final GanttView gantt = new GanttView();

    private final JSpinner budget = new JSpinner(new SpinnerNumberModel(20, 0, 1000, 1));
    private final JLabel knapSummary = Theme.label(" ", Theme.BODY, Theme.TEXT);
    private final ChipStrip knapPicks = new ChipStrip("");
    private final DpModel dpModel = new DpModel();
    private final JTable dpTable = new JTable(dpModel);
    private final JScrollPane dpScroll;

    LiveDsaToolsPanel(MainFrame frame, EmailSchedulerEngine engine) {
        super(new BorderLayout());
        this.frame = frame;
        this.engine = engine;
        setBackground(Theme.BG);

        ScrollStack s = new ScrollStack(2);
        s.add(section("Incoming FIFO Queue (Queues)",
                "Circular-array FIFO queue: enqueue / dequeue O(1). New jobs wait here in arrival order and are drained "
                        + "into the schedule BST at the start of the next hour.", queue));

        JPanel heapBody = Theme.transparent(new BorderLayout(0, 8));
        heapBody.add(bare(heapView), BorderLayout.CENTER);
        heapBody.add(heapArray, BorderLayout.SOUTH);
        s.add(section("Ready Max-Heap (Heaps & Greedy Algorithms)",
                "Binary max-heap (array) by priority: insert / extractMax O(log n), peek O(1); children of i are 2i+1 and 2i+2. "
                        + "When the single core is idle it greedily runs the root, the highest-priority READY job.", heapBody));

        JPanel graphBody = Theme.transparent(new BorderLayout(0, 6));
        graphBody.add(bare(graphView), BorderLayout.NORTH);
        graphBody.add(Theme.label("DFS / BFS Dependency Order (prerequisites first, from a recursive DFS):",
                Theme.BOLD, Theme.TEXT), BorderLayout.CENTER);
        graphBody.add(depOrder, BorderLayout.SOUTH);
        s.addWide(section("Dependency Graph (Graphs, BFS / DFS, & Recursion)",
                "Adjacency-list graph of \"Requires\" edges. A recursive DFS cycle check, O(V + E), runs on every Add and Edit. "
                        + "Columns are dependency levels: level = longest chain of prerequisites above the job.", graphBody));

        s.addWide(section("Schedule Index (Trees & Searching)",
                "Binary search tree keyed by schedule hour (Manual = -1). Every hour: exact search O(h). Search by Schedule: "
                        + "in-order range walk O(h + k). Shown as a recursive in-order walk (hours ascending).", bst));

        s.addWide(section("Gantt Chart (Arrays)",
                "Fixed-size timeline array, one slot per simulated hour: record O(1), equal neighbouring slots merged into bars O(T). "
                        + "Grey = idle. Axis = clock hour.", gantt));

        FlatButton optimize = new FlatButton("Optimize", null, Theme.hex(0x2563eb));
        optimize.addActionListener(e -> optimize());
        ((JSpinner.DefaultEditor) budget.getEditor()).getTextField().setColumns(5);
        JPanel controls = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.add(Theme.label("Hour budget (0-1000)", Theme.SMALL_BOLD, Theme.MUTED));
        controls.add(budget);
        controls.add(optimize);
        BadgeCellRenderer.style(dpTable, new BadgeCellRenderer(1, null)); // re-installed per result (column count changes)
        dpTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        dpTable.setRowHeight(24);
        dpScroll = new JScrollPane(dpTable);
        dpScroll.setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDER));
        dpScroll.getViewport().setBackground(Theme.PANEL);
        dpScroll.setPreferredSize(new Dimension(400, 230));
        JPanel knapBody = Theme.transparent(new BorderLayout(0, 8));
        knapBody.add(controls, BorderLayout.NORTH);
        JPanel result = Theme.transparent(new BorderLayout(0, 6));
        result.add(knapSummary, BorderLayout.NORTH);
        result.add(knapPicks, BorderLayout.CENTER);
        knapBody.add(result, BorderLayout.CENTER);
        knapBody.add(dpScroll, BorderLayout.SOUTH);
        s.addWide(section("Knapsack Quota Optimizer (Dynamic Programming)",
                "0/1 knapsack over not-yet-started (PENDING / READY) jobs: value = priority, weight = duration in hours. "
                        + "dp[i][w] = best total priority using the first i jobs within w hours. O(n × W) time and space.", knapBody));

        add(s.finish(), BorderLayout.CENTER);
        clearInputs();
    }

    private static JComponent section(String title, String caption, JComponent content) {
        JPanel body = Theme.transparent(new BorderLayout(0, 8));
        body.add(Theme.wrapText(caption, Theme.SMALL, Theme.MUTED), BorderLayout.NORTH);
        body.add(content, BorderLayout.CENTER);
        return Theme.card(title, body);
    }

    /**
     * Scroll pane for a drawing that may be wider than the card. Reports a narrow preferred width (so a
     * wide heap or graph never forces the card grid into minimum-size layout) and room for the scrollbar.
     */
    private static JScrollPane bare(JComponent view) {
        JScrollPane sp = new JScrollPane(view, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED) {
            @Override public Dimension getPreferredSize() {
                return new Dimension(200, view.getPreferredSize().height + getHorizontalScrollBar().getPreferredSize().height);
            }
        };
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        return sp;
    }

    void refresh() {
        String[] q = engine.getIncomingQueueIds();
        if (q.length == 0) {
            queue.setItems(new String[0], new Color[0], "Empty");
        } else {
            String[] items = new String[q.length * 2 + 1];
            Color[] colors = new Color[items.length];
            items[0] = "front →";
            for (int i = 0; i < q.length; i++) {
                items[2 * i + 1] = q[i];
                colors[2 * i + 1] = Theme.ACCENT;
                items[2 * i + 2] = i == q.length - 1 ? "← rear" : "→";
            }
            queue.setItems(items, colors, "Empty");
        }

        String[] h = engine.getHeapIds();
        int[] prio = new int[h.length];
        String[] arr = new String[h.length];
        Color[] arrColors = new Color[h.length];
        for (int i = 0; i < h.length; i++) {
            EmailJob j = engine.getJob(h[i]);
            prio[i] = j == null ? 0 : j.getPriority();
            arr[i] = "[" + i + "] " + h[i];
            arrColors[i] = Theme.INDIGO;
        }
        heapView.setHeap(h, prio);
        heapArray.setItems(arr, arrColors, "Heap is empty");

        String[] order = engine.getDependencyOrder();
        Color[] orderColors = new Color[order.length];
        for (int i = 0; i < order.length; i++) orderColors[i] = Theme.TEAL;
        depOrder.setItems(order, orderColors, "No jobs");
        graphView.setGraph(engine);

        EmailJob[] idx = engine.getScheduleIndex();
        String[] groups = new String[idx.length];
        int n = 0;
        for (int i = 0; i < idx.length; i++) {
            int hr = idx[i].getScheduledHour();
            if (i > 0 && idx[i - 1].getScheduledHour() == hr) groups[n - 1] += ", " + idx[i].getId();
            else groups[n++] = (hr == EmailJob.MANUAL ? "Manual" : "Hr " + hr) + ": " + idx[i].getId();
        }
        String[] g = new String[n];
        Color[] gc = new Color[n];
        System.arraycopy(groups, 0, g, 0, n);
        for (int i = 0; i < n; i++) gc[i] = Theme.AMBER;
        bst.setItems(g, gc, "Empty: no waiting jobs are indexed");

        gantt.setData(engine.getGantt(), engine.getElapsedHours());
    }

    private void optimize() {
        int w = (Integer) budget.getValue();
        frame.perform("Optimize blocked", () -> {
            EmailQuotaOptimizer.Result r = engine.optimizeKnapsack(w);
            EmailJob[] sel = r.selected();
            String[] items = new String[sel.length];
            Color[] colors = new Color[sel.length];
            for (int i = 0; i < sel.length; i++) {
                items[i] = sel[i].getId() + " (p" + sel[i].getPriority() + ", " + Theme.hrs(sel[i].getDuration()) + ")";
                colors[i] = Theme.GREEN;
            }
            knapPicks.setItems(items, colors, "No unstarted jobs fit the budget.");
            knapSummary.setText("Budget " + Theme.hrs(w) + " → total priority score " + r.totalValue()
                    + ", total duration " + Theme.hrs(r.totalWeight()) + ", " + sel.length + " job(s) chosen");
            dpModel.set(r);
            dpTable.setDefaultRenderer(Object.class, new BadgeCellRenderer(dpModel.getColumnCount(), null));
            for (int c = 0; c < dpModel.getColumnCount(); c++) dpTable.getColumnModel().getColumn(c).setPreferredWidth(c == 0 ? 80 : 38);
            dpScroll.setVisible(true);
            revalidate();
            return "Knapsack: best total priority " + r.totalValue() + " within " + Theme.hrs(w);
        });
    }

    /** Used by Reset / Reload. */
    void clearInputs() {
        budget.setValue(20);
        knapSummary.setText("Pick an hour budget and press Optimize.");
        knapPicks.setItems(new String[0], new Color[0], "");
        dpModel.set(null);
        dpScroll.setVisible(false);
    }

    // ------------------------------------------------------------------ drawings

    /** DP table (truncated by the engine to 30 rows x 101 capacities). */
    private static final class DpModel extends AbstractTableModel {
        private int[][] t = new int[0][];
        private String[] rows = new String[0];

        void set(EmailQuotaOptimizer.Result r) {
            t = r == null ? new int[0][] : r.table();
            rows = r == null ? new String[0] : r.tableRows();
            fireTableStructureChanged();
        }

        @Override public int getRowCount() { return t.length; }
        @Override public int getColumnCount() { return t.length == 0 ? 1 : t[0].length + 1; }
        @Override public String getColumnName(int c) { return c == 0 ? "job \\ w" : String.valueOf(c - 1); }
        @Override public Object getValueAt(int r, int c) { return c == 0 ? rows[r] : t[r][c - 1]; }
    }

    /** Heap array drawn as a binary tree: node i sits on level floor(log2(i+1)). */
    private static final class HeapView extends JComponent {
        private String[] ids = new String[0];
        private int[] prio = new int[0];

        void setHeap(String[] ids, int[] prio) {
            this.ids = ids;
            this.prio = prio;
            revalidate();
            repaint();
        }

        private int levels() { return ids.length == 0 ? 1 : 32 - Integer.numberOfLeadingZeros(ids.length); }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(240, (1 << (levels() - 1)) * 76), ids.length == 0 ? 40 : levels() * 64);
        }

        private double[] pos(int i, int width) {
            int lvl = 31 - Integer.numberOfLeadingZeros(i + 1);
            int idx = i - ((1 << lvl) - 1);
            return new double[] { (idx + 0.5) * width / (1 << lvl), 30 + lvl * 64 };
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            if (ids.length == 0) {
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.BODY);
                g2.drawString("Heap is empty: no READY jobs", 0, 24);
                g2.dispose();
                return;
            }
            int w = getWidth();
            g2.setColor(Theme.BORDER);
            g2.setStroke(new BasicStroke(1.5f));
            for (int i = 1; i < ids.length; i++) {
                double[] a = pos((i - 1) / 2, w), b = pos(i, w);
                g2.drawLine((int) a[0], (int) a[1], (int) b[0], (int) b[1]);
            }
            g2.setFont(Theme.SMALL_BOLD);
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i < ids.length; i++) {
                double[] p = pos(i, w);
                int x = (int) p[0], y = (int) p[1];
                g2.setColor(i == 0 ? Theme.hex(0x1e3a8a) : Theme.CARD);
                g2.fillOval(x - 26, y - 26, 52, 52);
                g2.setColor(i == 0 ? Theme.ACCENT : Theme.INDIGO);
                g2.drawOval(x - 26, y - 26, 52, 52);
                g2.setColor(Theme.TEXT);
                g2.drawString(ids[i], x - fm.stringWidth(ids[i]) / 2, y - 2);
                g2.setColor(Theme.MUTED);
                String pr = "p" + prio[i];
                g2.drawString(pr, x - fm.stringWidth(pr) / 2, y + 12);
            }
            g2.dispose();
        }
    }

    /** Dependency DAG laid out in columns by level, edges as curves with arrowheads. */
    private static final class GraphView extends JComponent {
        private static final int COL_W = 140, ROW_H = 52, NW = 42;
        private String[] order = new String[0];
        private String[][] edges = new String[0][];
        private int[] level = new int[0], row = new int[0];
        private boolean[] terminal = new boolean[0];
        private Color[] color = new Color[0];
        private int cols, rows;

        void setGraph(EmailSchedulerEngine e) {
            String[] ord = e.getDependencyOrder();
            order = ord.length > 0 ? ord : e.getGraphNodes();
            edges = e.getGraphEdges();
            int n = order.length;
            level = new int[n];
            // prerequisites come first in DFS order, so one pass settles every level
            for (int u = 0; u < n; u++) {
                for (String[] ed : edges) {
                    if (!ed[0].equals(order[u])) continue;
                    int v = indexOf(ed[1]);
                    if (v >= 0) level[v] = Math.max(level[v], level[u] + 1);
                }
            }
            cols = 0;
            for (int lv : level) cols = Math.max(cols, lv + 1);
            int[] filled = new int[Math.max(cols, 1)];
            row = new int[n];
            terminal = new boolean[n];
            color = new Color[n];
            rows = 0;
            for (int i = 0; i < n; i++) {
                row[i] = filled[level[i]]++;
                rows = Math.max(rows, row[i] + 1);
                EmailJob j = e.getJob(order[i]);
                terminal[i] = j != null && j.getStatus().isTerminal();
                Color c = j == null ? null : Theme.badgeColor(j.getStatus().name());
                color[i] = c == null ? Theme.MUTED : c;
            }
            revalidate();
            repaint();
        }

        private int indexOf(String id) {
            for (int i = 0; i < order.length; i++) if (order[i].equals(id)) return i;
            return -1;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(240, cols * COL_W), order.length == 0 ? 30 : rows * ROW_H + 10);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            if (order.length == 0) {
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.BODY);
                g2.drawString("No jobs", 0, 20);
                g2.dispose();
                return;
            }
            g2.setStroke(new BasicStroke(1.6f));
            for (String[] ed : edges) {
                int a = indexOf(ed[0]), b = indexOf(ed[1]);
                if (a < 0 || b < 0) continue;
                int x1 = cx(a) + NW, y1 = cy(a), x2 = cx(b) - NW, y2 = cy(b);
                g2.setColor(Theme.MUTED);
                g2.draw(new CubicCurve2D.Double(x1, y1, x1 + 30, y1, x2 - 30, y2, x2, y2));
                g2.fillPolygon(new int[] { x2, x2 - 8, x2 - 8 }, new int[] { y2, y2 - 4, y2 + 4 }, 3);
            }
            g2.setFont(Theme.SMALL_BOLD);
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i < order.length; i++) {
                int x = cx(i), y = cy(i);
                Color c = terminal[i] ? color[i].darker().darker() : color[i];
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 50));
                g2.fillRoundRect(x - NW, y - 16, NW * 2, 32, 10, 10);
                g2.setColor(c);
                g2.drawRoundRect(x - NW, y - 16, NW * 2, 32, 10, 10);
                g2.setColor(terminal[i] ? Theme.MUTED : Theme.TEXT);
                g2.drawString(order[i], x - fm.stringWidth(order[i]) / 2, y + fm.getAscent() / 2 - 1);
            }
            g2.dispose();
        }

        private int cx(int i) { return level[i] * COL_W + COL_W / 2; }
        private int cy(int i) { return row[i] * ROW_H + ROW_H / 2 + 5; }
    }

    /** One bar per Gantt segment, scaled to the hours simulated so far. */
    private static final class GanttView extends JComponent {
        private GanttTimelineArray.Segment[] segs = new GanttTimelineArray.Segment[0];
        private int total;

        void setData(GanttTimelineArray.Segment[] segs, int total) {
            this.segs = segs;
            this.total = total;
            repaint();
        }

        @Override
        public Dimension getPreferredSize() { return new Dimension(300, 78); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            g2.setFont(Theme.SMALL_BOLD);
            if (total == 0 || segs.length == 0) {
                g2.setColor(Theme.MUTED);
                g2.setFont(Theme.BODY);
                g2.drawString("No hours simulated yet. Press +1 Hr, Live or Run All.", 0, 24);
                g2.dispose();
                return;
            }
            int w = getWidth() - 20, top = 4, h = 40;
            FontMetrics fm = g2.getFontMetrics();
            for (GanttTimelineArray.Segment s : segs) {
                int x = 10 + s.start() * w / total, x2 = 10 + s.end() * w / total;
                boolean idle = s.jobId() == null;
                g2.setColor(idle ? Theme.hex(0x334155) : Theme.jobColor(s.jobId()));
                g2.fillRoundRect(x, top, Math.max(2, x2 - x - 2), h, 6, 6);
                String label = idle ? "IDLE" : s.jobId();
                if (fm.stringWidth(label) + 6 < x2 - x) {
                    g2.setColor(idle ? Theme.MUTED : Theme.hex(0x0b1120));
                    g2.drawString(label, x + (x2 - x - fm.stringWidth(label)) / 2, top + h / 2 + fm.getAscent() / 2 - 1);
                }
            }
            g2.setColor(Theme.MUTED);
            g2.setFont(Theme.SMALL);
            int step = Math.max(1, (total + 11) / 12);
            for (int t = 0; t <= total; t += step) {
                int x = 10 + t * w / total;
                String lbl = String.valueOf((EmailSchedulerEngine.START_HOUR + t) % EmailJob.HOURS_PER_DAY);
                g2.drawLine(x, top + h + 2, x, top + h + 6);
                g2.drawString(lbl, x - g2.getFontMetrics().stringWidth(lbl) / 2, top + h + 20);
            }
            g2.dispose();
        }
    }
}
