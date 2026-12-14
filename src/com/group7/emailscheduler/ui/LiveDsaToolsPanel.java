package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.geom.CubicCurve2D;

/**
 * View 2: live pictures of the DSA structures inside the engine (arrival queue, ready heap,
 * dependency graph, schedule index). Everything is re-read on each refresh.
 */
final class LiveDsaToolsPanel extends JPanel {
    private final EmailSchedulerEngine engine;

    private ChipStrip queue;
    private HeapView heapView;
    private ChipStrip heapArray;
    private GraphView graphView;
    private ChipStrip depOrder;
    private ChipStrip bst;

    LiveDsaToolsPanel(EmailSchedulerEngine engine) {
        this.engine = engine;
        setBackground(Theme.BG);
        setLayout(new BorderLayout(0, 0));

        JScrollPane scrollPane = new JScrollPane();
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(Theme.BG);
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        add(scrollPane, BorderLayout.CENTER);

        ScrollStack stack = new ScrollStack();
        stack.setLayout(new GridBagLayout());
        scrollPane.setViewportView(stack);

        // ---- Incoming FIFO Queue
        RoundPanel queueCard = new RoundPanel();
        queueCard.setLayout(new BorderLayout(0, 8));
        GridBagConstraints gbc_queueCard = new GridBagConstraints();
        gbc_queueCard.fill = GridBagConstraints.BOTH;
        gbc_queueCard.weightx = 1.0;
        gbc_queueCard.insets = new Insets(0, 0, 12, 12);
        gbc_queueCard.gridx = 0;
        gbc_queueCard.gridy = 0;
        stack.add(queueCard, gbc_queueCard);

        JLabel lblQueue = new JLabel("Incoming FIFO Queue");
        lblQueue.setFont(Theme.TITLE);
        lblQueue.setForeground(Theme.TEXT);
        queueCard.add(lblQueue, BorderLayout.NORTH);

        queue = new ChipStrip("Empty");
        queueCard.add(queue, BorderLayout.CENTER);

        // ---- Ready Max-Heap
        RoundPanel heapCard = new RoundPanel();
        heapCard.setLayout(new BorderLayout(0, 8));
        GridBagConstraints gbc_heapCard = new GridBagConstraints();
        gbc_heapCard.fill = GridBagConstraints.BOTH;
        gbc_heapCard.weightx = 1.0;
        gbc_heapCard.insets = new Insets(0, 0, 12, 12);
        gbc_heapCard.gridx = 1;
        gbc_heapCard.gridy = 0;
        stack.add(heapCard, gbc_heapCard);

        JLabel lblHeap = new JLabel("Ready Max-Heap");
        lblHeap.setFont(Theme.TITLE);
        lblHeap.setForeground(Theme.TEXT);
        heapCard.add(lblHeap, BorderLayout.NORTH);

        JPanel heapContent = new JPanel();
        heapContent.setOpaque(false);
        heapContent.setLayout(new BorderLayout(0, 8));
        heapCard.add(heapContent, BorderLayout.CENTER);

        DrawingScrollPane heapScroll = new DrawingScrollPane();
        heapContent.add(heapScroll, BorderLayout.CENTER);

        heapView = new HeapView();
        heapScroll.setViewportView(heapView);

        heapArray = new ChipStrip("Heap is empty");
        heapContent.add(heapArray, BorderLayout.SOUTH);

        // ---- Dependency Graph (full width)
        RoundPanel graphCard = new RoundPanel();
        graphCard.setLayout(new BorderLayout(0, 8));
        GridBagConstraints gbc_graphCard = new GridBagConstraints();
        gbc_graphCard.fill = GridBagConstraints.BOTH;
        gbc_graphCard.weightx = 1.0;
        gbc_graphCard.gridwidth = 2;
        gbc_graphCard.insets = new Insets(0, 0, 12, 12);
        gbc_graphCard.gridx = 0;
        gbc_graphCard.gridy = 1;
        stack.add(graphCard, gbc_graphCard);

        JLabel lblGraph = new JLabel("Dependency Graph");
        lblGraph.setFont(Theme.TITLE);
        lblGraph.setForeground(Theme.TEXT);
        graphCard.add(lblGraph, BorderLayout.NORTH);

        JPanel graphContent = new JPanel();
        graphContent.setOpaque(false);
        graphContent.setLayout(new BorderLayout(0, 6));
        graphCard.add(graphContent, BorderLayout.CENTER);

        DrawingScrollPane graphScroll = new DrawingScrollPane();
        graphContent.add(graphScroll, BorderLayout.NORTH);

        graphView = new GraphView();
        graphScroll.setViewportView(graphView);

        JLabel lblDepOrder = new JLabel("Dependency Order (prerequisites first):");
        lblDepOrder.setFont(Theme.BOLD);
        lblDepOrder.setForeground(Theme.TEXT);
        graphContent.add(lblDepOrder, BorderLayout.CENTER);

        depOrder = new ChipStrip("No jobs");
        graphContent.add(depOrder, BorderLayout.SOUTH);

        // ---- Schedule Index (full width)
        RoundPanel bstCard = new RoundPanel();
        bstCard.setLayout(new BorderLayout(0, 8));
        GridBagConstraints gbc_bstCard = new GridBagConstraints();
        gbc_bstCard.fill = GridBagConstraints.BOTH;
        gbc_bstCard.weightx = 1.0;
        gbc_bstCard.gridwidth = 2;
        gbc_bstCard.insets = new Insets(0, 0, 12, 12);
        gbc_bstCard.gridx = 0;
        gbc_bstCard.gridy = 2;
        stack.add(bstCard, gbc_bstCard);

        JLabel lblBst = new JLabel("Schedule Index");
        lblBst.setFont(Theme.TITLE);
        lblBst.setForeground(Theme.TEXT);
        bstCard.add(lblBst, BorderLayout.NORTH);

        bst = new ChipStrip("Empty: no waiting jobs are indexed");
        bstCard.add(bst, BorderLayout.CENTER);

        JPanel filler = new JPanel(); // pushes the cards to the top
        filler.setOpaque(false);
        filler.setLayout(null);
        GridBagConstraints gbc_filler = new GridBagConstraints();
        gbc_filler.weighty = 1.0;
        gbc_filler.gridx = 0;
        gbc_filler.gridy = 3;
        stack.add(filler, gbc_filler);
    }

    /**
     * Scroll pane for a drawing that may be wider than the card. Reports a narrow preferred width (so a
     * wide heap or graph never forces the card grid into minimum-size layout) and room for the scrollbar.
     */
    static final class DrawingScrollPane extends JScrollPane {
        DrawingScrollPane() {
            setVerticalScrollBarPolicy(VERTICAL_SCROLLBAR_NEVER);
            setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_AS_NEEDED);
            setBorder(null);
            setOpaque(false);
            getViewport().setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            Component view = getViewport().getView();
            int h = view == null ? 0 : view.getPreferredSize().height;
            return new Dimension(200, h + getHorizontalScrollBar().getPreferredSize().height);
        }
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
    }

    // ------------------------------------------------------------------ drawings

    /** Heap array drawn as a binary tree: node i sits on level floor(log2(i+1)). */
    static final class HeapView extends JComponent {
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
    static final class GraphView extends JComponent {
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
}
