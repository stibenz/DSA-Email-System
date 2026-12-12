package com.group7.emailscheduler.ui;

import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.SimulationMetrics;

import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;

/**
 * View 4: one card per official rubric DSA topic used in com.group7.emailscheduler, with its Java class,
 * role, defense justification, Big-O and a live element count read from the engine on every refresh.
 */
final class DsaGuidePanel extends JPanel {
    /** {topic, Java class(es), role in the system, defense justification, Big-O}. */
    private static final String[][] TOPICS = {
        { "Arrays", "dsa.GanttTimelineArray",
            "The Gantt Chart: slot t records which job ran in simulated hour t (null = idle). Arrays also back the heap and the circular queue.",
            "Direct index by hour is O(1), and a session is capped at 500 hours, so a fixed array never needs resizing.",
            "record O(1) · draw O(T) · space O(T)" },
        { "Linked Lists", "dsa.ExecutionHistoryList",
            "The Activity History log is a doubly linked list read oldest-first or newest-first. Linked nodes also form the hash chains, the undo stack and the graph adjacency lists.",
            "O(1) append at the tail and walking in both directions with no copying or shifting.",
            "append O(1) · traverse O(n) · space O(n)" },
        { "Stacks", "dsa.UndoActionStack",
            "Undo: every create / run / disable / edit / delete pushes a snapshot, and Undo pops the newest. Cleared each hour.",
            "Undo must reverse the most recent action first, which is exactly LIFO with O(1) push / pop.",
            "push / pop O(1) · space O(u)" },
        { "Queues", "dsa.IncomingEmailQueue",
            "Intake buffer: new jobs wait in arrival order and are drained into the schedule BST at the next hour.",
            "A circular array gives O(1) enqueue / dequeue with no shifting, unlike removing from the front of a plain array (O(n)).",
            "enqueue / dequeue O(1) · space O(n)" },
        { "Recursion", "dsa.CycleDetector · dsa.EmailMergeSorter · dsa.ScheduledTickBST",
            "The DFS calls itself on each dependent job; merge sort splits and sorts each half; the BST inserts, deletes and walks in order recursively.",
            "Each problem is self-similar (a subgraph, a half array, a subtree), so the recursive code is short and maps directly onto the proof of correctness.",
            "depth O(V) for DFS, O(log n) for merge sort, O(h) for the BST" },
        { "Searching", "dsa.EmailJobHashTable · dsa.ScheduledTickBST · EmailSchedulerEngine.searchByName / filterByStatus",
            "Search by ID uses a hash lookup, Search by Schedule a BST range search, and Search by Name / Filter by Status a linear search.",
            "Each search uses the cheapest method its key allows: exact IDs hash, hours are ordered, and substring or status matches need one pass.",
            "ID O(1) avg · Schedule O(h + k) · Name / Status O(n)" },
        { "Sorting", "dsa.EmailMergeSorter",
            "The Scheduler table's Sort by (Execution Order, Job ID, Priority, Schedule Hour) uses a stable merge sort; equal ranks in the Order column are tie-broken by an insertion sort.",
            "Merge sort is O(n log n) in every case and stable, so ties keep creation order. Insertion sort is fastest on the small, nearly sorted groups.",
            "merge sort O(n log n), space O(n) · insertion sort O(k²) per group" },
        { "Hashing", "dsa.EmailJobHashTable",
            "Master index job ID → job for Run / Disable / Edit / Delete and dependency lookups. Separate chaining, rehash at load factor 0.75.",
            "Average O(1) lookup instead of an O(n) scan of every job on each click.",
            "get / put / remove O(1) average, O(n) worst · space O(n + buckets)" },
        { "Trees", "dsa.ScheduledTickBST",
            "Binary search tree keyed by schedule hour. Each hour the engine searches it for jobs due now; Search by Schedule and the Order column use an in-order walk.",
            "The in-order range walk returns jobs already sorted by hour in O(h + k), instead of scanning and sorting every job.",
            "insert / search / delete O(h): O(log n) avg, O(n) worst · space O(n)" },
        { "Heaps", "dsa.EmailPriorityHeap",
            "Binary max-heap of READY jobs by priority. The dispatcher extracts the root; a copy is drained to predict the Order column (NEXT, #2, ...) and Up Next.",
            "O(log n) insert / extract beats re-sorting the ready list every hour (O(n log n)) or scanning for the max (O(n)).",
            "insert / extractMax O(log n) · peek O(1) · space O(n)" },
        { "Graphs", "dsa.EmailDependencyGraph",
            "Directed adjacency list of \"Requires (Jobs that must finish first)\" edges. When a job completes, its out-edges name the jobs to unlock.",
            "An adjacency list is O(V + E) space, far smaller than an O(V²) matrix for sparse dependencies.",
            "addEdge O(V + deg) · space O(V + E)" },
        { "BFS / DFS", "dsa.CycleDetector",
            "Recursive 3-colour DFS rejects any dependency that would close a cycle (Add and Edit). A second DFS lists jobs prerequisites-first.",
            "A cycle would block its jobs forever; one DFS detects it in linear time. DFS (not BFS) is used because a back edge to a vertex on the recursion stack is exactly a cycle.",
            "O(V + E) time · O(V) recursion stack" },
        { "Dynamic Programming", "dsa.EmailQuotaOptimizer",
            "Knapsack Quota Optimizer: for an hour budget W, dp[i][w] gives the best total priority of not-yet-started jobs that fit, then the table is walked back to list them.",
            "Exact in O(n × W), whereas trying every subset is O(2ⁿ) and a greedy pick can miss the best total.",
            "O(n × W) time and space" },
        { "Greedy Algorithms", "engine.EmailSchedulerEngine.stepHour + dsa.EmailPriorityHeap",
            "Dispatcher: whenever the single core is idle, it takes the locally best choice, the highest-priority READY job, and runs it to completion (non-preemptive).",
            "Priority-first is the scheduling policy itself; with a heap each greedy choice costs O(log n), and it needs no look-ahead.",
            "O(log n) per dispatch" },
    };

    private final EmailSchedulerEngine engine;
    private final Pill[] live = new Pill[TOPICS.length];

    DsaGuidePanel(EmailSchedulerEngine engine) {
        super(new BorderLayout());
        this.engine = engine;
        setBackground(Theme.BG);

        ScrollStack s = new ScrollStack(2);
        JPanel intro = Theme.transparent(new BorderLayout(0, 4));
        intro.add(Theme.label("DSA Guide", Theme.TITLE, Theme.TEXT), BorderLayout.NORTH);
        intro.add(Theme.wrapText("The 14 official rubric topics used in com.group7.emailscheduler, each with its Java class, its role, "
                + "why we chose it, its Big-O and a live element count from the running engine. Dijkstra and MST are not used: "
                + "dependencies are unweighted \"must finish first\" edges, so there is no shortest path or spanning tree to compute.",
                Theme.SMALL, Theme.MUTED), BorderLayout.CENTER);
        s.addWide(intro);
        for (int i = 0; i < TOPICS.length; i++) s.add(card(i));
        add(s.finish(), BorderLayout.CENTER);
    }

    private JComponent card(int i) {
        String[] t = TOPICS[i];
        live[i] = new Pill("", Theme.GREEN);
        live[i].setToolTipText("Live Element Count, read from the engine");
        JPanel head = Theme.transparent(new BorderLayout(8, 0));
        head.add(Theme.label((i + 1) + ". " + t[0], Theme.TITLE, Theme.TEXT), BorderLayout.CENTER);
        head.add(live[i], BorderLayout.EAST);

        JPanel body = Theme.transparent(null);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        String[] names = { "Official DSA Topic", "Java Class", "Role in the System", "Defense Justification", "Big-O Complexity" };
        for (int f = 0; f < names.length; f++) {
            JComponent label = Theme.label(names[f], Theme.SMALL_BOLD, Theme.ACCENT);
            JComponent text = Theme.wrapText(f == 0 ? t[0] : t[f], f == 1 ? Theme.SMALL_BOLD : Theme.SMALL, f == 1 ? Theme.INDIGO : Theme.TEXT);
            label.setAlignmentX(Component.LEFT_ALIGNMENT);
            text.setAlignmentX(Component.LEFT_ALIGNMENT);
            label.setBorder(Theme.pad(f == 0 ? 0 : 8, 0, 2, 0));
            body.add(label);
            body.add(text);
        }
        JPanel card = Theme.card(null, body);
        card.add(head, BorderLayout.NORTH);
        return card;
    }

    void refresh() {
        for (int i = 0; i < live.length; i++) live[i].setText("Live: " + count(i));
    }

    /** Live element count for topic i. Sizes: {hash, queue, heap, bst, vertices, edges, undo, history, gantt, buckets}. */
    private String count(int i) {
        int[] z = engine.getStructureSizes();
        return switch (i) {
            case 0 -> z[8] + " / " + EmailSchedulerEngine.MAX_HOURS + " slots used";
            case 1 -> plural(z[7], "log entry", "log entries");
            case 2 -> z[6] + " action(s) undoable";
            case 3 -> z[1] + " job(s) waiting";
            case 4 -> "DFS over " + z[4] + " vertices";
            case 5 -> z[0] + " job(s) searchable";
            case 6 -> z[0] + " job(s) sortable";
            case 7 -> z[0] + " job(s) in " + z[9] + " buckets (load " + String.format("%.2f", z[0] / (double) z[9]) + ")";
            case 8 -> z[3] + " job(s) indexed";
            case 9 -> z[2] + " READY job(s)";
            case 10 -> z[4] + " vertices, " + z[5] + " edge(s)";
            case 11 -> "checks " + z[5] + " edge(s)";
            case 12 -> {
                SimulationMetrics m = engine.getMetrics();
                yield (m.pending() + m.ready()) + " candidate job(s)";
            }
            default -> {
                EmailJob r = engine.getRunning();
                yield r == null ? "core IDLE" : "running " + r.getId();
            }
        };
    }

    private static String plural(int n, String one, String many) { return n + " " + (n == 1 ? one : many); }
}
