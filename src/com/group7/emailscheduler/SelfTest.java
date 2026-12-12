package com.group7.emailscheduler;

import com.group7.emailscheduler.dsa.CycleDetector;
import com.group7.emailscheduler.dsa.EmailDependencyGraph;
import com.group7.emailscheduler.dsa.EmailJobHashTable;
import com.group7.emailscheduler.dsa.EmailMergeSorter;
import com.group7.emailscheduler.dsa.EmailPriorityHeap;
import com.group7.emailscheduler.dsa.EmailQuotaOptimizer;
import com.group7.emailscheduler.dsa.ExecutionHistoryList;
import com.group7.emailscheduler.dsa.GanttTimelineArray;
import com.group7.emailscheduler.dsa.IncomingEmailQueue;
import com.group7.emailscheduler.dsa.ScheduledTickBST;
import com.group7.emailscheduler.engine.EmailSchedulerEngine;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.JobStatus;
import com.group7.emailscheduler.model.SimulationMetrics;

/**
 * Dependency-free self-check. Run: java -cp bin com.group7.emailscheduler.SelfTest
 * Exits with status 1 on the first failure.
 */
public final class SelfTest {
    private static int passed;

    private SelfTest() { }

    public static void main(String[] args) {
        try {
            heapOrdering();
            hashRehash();
            cycleRejection();
            bstRange();
            mergeSortStability();
            knapsack();
            queueWraparound();
            historyBothWays();
            gantt();
            emptySystem();
            engineUndo();
            executionOrder();
            presetRun();
            emailValidation();
            System.out.println("ALL " + passed + " CHECKS PASSED");
        } catch (AssertionError e) {
            System.out.println("FAILED: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
        passed++;
    }

    private static EmailJob job(String id, int prio, int duration, int hour) {
        return new EmailJob(id, id.toLowerCase() + "@x.com", "s", EmailJob.Category.NEWSLETTER, prio, duration, hour, null);
    }

    private static void heapOrdering() {
        EmailPriorityHeap h = new EmailPriorityHeap();
        h.insert(job("C", 5, 1, 3));
        h.insert(job("A", 9, 1, 0));
        h.insert(job("B", 5, 1, 1));
        h.insert(job("D", 5, 1, 1));
        h.insert(job("E", 1, 1, 0));
        for (int i = 0; i < 40; i++) h.insert(job("Z" + i, 2, 1, i)); // force a resize
        check(h.removeById("Z7") != null && !h.contains("Z7"), "heap removeById");
        String order = "";
        for (int i = 0; i < 4; i++) order += h.extractMax().getId();
        check(order.equals("ABDC"), "heap order priority>tick>id, got " + order);
        int before = h.size();
        EmailJob[] proj = h.projectedOrder();
        check(h.size() == before && proj.length == before, "projection leaves the heap untouched");
        boolean sameAsDispatch = true;
        for (EmailJob p : proj) sameAsDispatch &= h.extractMax() == p;
        check(sameAsDispatch && h.isEmpty(), "projected order == real extractMax order");
        for (EmailJob p : proj) h.insert(p);
        EmailJob prev = h.extractMax();
        while (!h.isEmpty()) {
            EmailJob cur = h.extractMax();
            check(!EmailPriorityHeap.higher(cur, prev), "heap invariant after removals");
            prev = cur;
        }
        check(prev.getId().equals("E"), "lowest priority last");
    }

    private static void hashRehash() {
        EmailJobHashTable t = new EmailJobHashTable(4);
        for (int i = 0; i < 100; i++) check(t.put("J" + i, job("J" + i, 1, 1, 0)), "put J" + i);
        check(t.capacity() >= 134, "rehashed to keep load <= 0.75, capacity=" + t.capacity());
        check(!t.put("J5", job("J5", 1, 1, 0)), "duplicate rejected");
        check(t.size() == 100 && t.get("J42").getId().equals("J42"), "lookup after rehash");
        check(t.remove("J42") != null && t.get("J42") == null && t.size() == 99, "remove");
        check(t.values().length == 99, "values length");
        t.clear();
        check(t.size() == 0 && t.capacity() == 4 && t.get("J1") == null, "clear shrinks back to the initial 4 buckets");
    }

    private static void cycleRejection() {
        EmailDependencyGraph g = new EmailDependencyGraph();
        for (String v : new String[] { "A", "B", "C", "D" }) g.addVertex(v);
        g.addEdge("A", "B");
        g.addEdge("B", "C");
        g.addEdge("A", "D");
        check(!CycleDetector.hasCycle(g), "acyclic graph");
        check(CycleDetector.wouldCreateCycle(g, "C", "A"), "C->A closes a cycle");
        check(CycleDetector.wouldCreateCycle(g, "B", "B"), "self loop is a cycle");
        check(!CycleDetector.wouldCreateCycle(g, "D", "C"), "D->C is fine");
        check(g.edgeCount() == 3, "graph unchanged after checks");
        String[] order = CycleDetector.dependencyOrder(g);
        check(indexOf(order, "A") < indexOf(order, "B") && indexOf(order, "B") < indexOf(order, "C")
                && indexOf(order, "A") < indexOf(order, "D"), "DFS dependency order: prerequisites first");
        g.removeVertex("B");
        check(g.edgeCount() == 1 && g.vertexCount() == 3, "removeVertex drops incident edges");
    }

    private static void bstRange() {
        ScheduledTickBST t = new ScheduledTickBST();
        int[] ticks = { 7, 3, 12, 3, 9, 0, 15, 7, 5 };
        EmailJob[] jobs = new EmailJob[ticks.length];
        for (int i = 0; i < ticks.length; i++) t.insert(jobs[i] = job("T" + i, 1, 1, ticks[i]));
        check(t.search(7).length == 2 && t.search(4).length == 0, "exact search with duplicates");
        EmailJob[] r = t.rangeQuery(3, 9);
        check(r.length == 6, "range 3..9 size, got " + r.length);
        for (int i = 1; i < r.length; i++) check(r[i - 1].getScheduledHour() <= r[i].getScheduledHour(), "range sorted");
        check(t.delete(jobs[0]) && t.search(7).length == 1, "delete one duplicate");
        check(t.delete(jobs[7]) && t.search(7).length == 0, "delete last at tick removes node");
        check(t.delete(jobs[1]) && t.delete(jobs[3]) && t.inOrder().length == 5, "delete node with children");
        EmailJob[] all = t.inOrder();
        for (int i = 1; i < all.length; i++) check(all[i - 1].getScheduledHour() <= all[i].getScheduledHour(), "inorder sorted after deletes");
    }

    private static void mergeSortStability() {
        EmailJob[] src = { job("A", 5, 3, 0), job("B", 3, 1, 0), job("C", 5, 2, 0), job("D", 3, 9, 0), job("E", 5, 1, 0) };
        EmailJob[] asc = EmailMergeSorter.sort(src, "priority", true);
        check(ids(asc).equals("BDACE"), "stable asc, got " + ids(asc));
        EmailJob[] desc = EmailMergeSorter.sort(src, "priority", false);
        check(ids(desc).equals("ACEBD"), "stable desc, got " + ids(desc));
        check(ids(src).equals("ABCDE"), "source not mutated");
        check(ids(EmailMergeSorter.sort(src, "duration", true)).equals("BECAD"), "sort by duration");
        src[3].setStatus(JobStatus.COMPLETED);
        src[1].setStatus(JobStatus.CANCELLED);
        check(ids(EmailSchedulerEngine.filterByStatus(src, "COMPLETED")).equals("D")
                && ids(EmailSchedulerEngine.filterByStatus(src, "pending")).equals("ACE")
                && EmailSchedulerEngine.filterByStatus(src, "ALL") == src
                && EmailSchedulerEngine.filterByStatus(src, "RUNNING").length == 0, "filter by status (predicate, O(n))");
        boolean bad = false;
        try { EmailSchedulerEngine.filterByStatus(src, "DONE"); } catch (IllegalArgumentException e) { bad = true; }
        check(bad && ids(src).equals("ABCDE"), "unknown status rejected, source untouched");
        boolean threw = false;
        try { EmailMergeSorter.sort(src, "bogus", true); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "unknown key rejected");
    }

    private static void knapsack() {
        // classic case: weights 1,3,4,5 values 1,4,5,7, W=7 -> best 9 by taking items 2 and 3
        EmailJob[] items = { job("K1", 1, 1, 0), job("K2", 4, 3, 0), job("K3", 5, 4, 0), job("K4", 7, 5, 0) };
        EmailQuotaOptimizer.Result r = EmailQuotaOptimizer.optimize(items, 7);
        check(r.totalValue() == 9 && r.totalWeight() == 7, "knapsack value 9 weight 7, got " + r.totalValue() + "/" + r.totalWeight());
        check(ids(r.selected()).equals("K2K3"), "knapsack selection, got " + ids(r.selected()));
        check(r.table().length == 5 && r.table()[0].length == 8 && r.table()[4][7] == 9, "dp table shape");
        check(r.tableRows()[0].equals("-") && r.tableRows()[4].equals("K4"), "table labels");
        EmailQuotaOptimizer.Result big = EmailQuotaOptimizer.optimize(items, 500);
        check(big.table()[0].length == 101 && big.totalValue() == 17, "table column cap");
    }

    private static void queueWraparound() {
        IncomingEmailQueue q = new IncomingEmailQueue(4);
        for (int i = 0; i < 3; i++) q.enqueue(job("Q" + i, 1, 1, 0));
        q.dequeue();
        q.dequeue();
        for (int i = 3; i < 6; i++) q.enqueue(job("Q" + i, 1, 1, 0)); // wraps past the end
        check(q.capacity() == 4 && q.size() == 4, "wrapped without resize");
        q.enqueue(job("Q6", 1, 1, 0));
        check(q.capacity() == 8, "resized when full");
        check(String.join(",", q.toIdArray()).equals("Q2,Q3,Q4,Q5,Q6"), "FIFO order kept, got " + String.join(",", q.toIdArray()));
        check(q.removeById("Q4") && String.join(",", q.toIdArray()).equals("Q2,Q3,Q5,Q6"), "removeById");
        check(q.dequeue().getId().equals("Q2"), "dequeue head");
    }

    private static void historyBothWays() {
        ExecutionHistoryList h = new ExecutionHistoryList();
        h.append(0, "A", "s", "CREATED", "");
        h.append(1, "B", "s", "COMPLETED", "");
        h.append(2, "C", "s", "DELETED", "");
        check(h.forward()[0].getJobId().equals("A") && h.backward()[0].getJobId().equals("C") && h.size() == 3, "forward/backward");
    }

    private static void gantt() {
        GanttTimelineArray g = new GanttTimelineArray();
        g.record(0, "A"); g.record(1, "A"); g.record(2, null); g.record(3, "B");
        GanttTimelineArray.Segment[] s = g.segments(4);
        check(s.length == 3 && s[0].end() == 2 && s[1].jobId() == null && s[2].start() == 3, "gantt segments");
    }

    private static void engineUndo() {
        EmailSchedulerEngine e = presetEngine();
        check(e.getUndoSize() == 0 && e.getJobs().length == 8, "presets loaded, undo empty");
        check(e.getCurrentHour() == 8 && e.getDayCount() == 1 && e.now() == 8, "clock starts Day 1 Hour 8");
        EmailJob j = e.createJob(null, "a@b.com", "Re: invoice: 50% off, \"today\"!", "BILLING", 5, 2, 9, "EM-101");
        check(j.getId().equals("EM-109") && e.getIncomingQueueIds().length == 9, "auto id + queued");
        check(j.getRemainingHours() == 2 && j.getStartHour() == -1 && j.getFinishHour() == -1, "new job: Rem = Duration, Start/Finish -1");
        e.disableJob("EM-105");
        check(e.getJob("EM-105").getStatus() == JobStatus.CANCELLED && e.getJob("EM-105").getFinishHour() == -1
                && e.getIncomingQueueIds().length == 8, "disable removes from queue, Finish stays -");
        check(e.undo().contains("EM-105") && e.getJob("EM-105").getStatus() == JobStatus.PENDING && e.getIncomingQueueIds().length == 9, "undo disable");
        e.undo();
        check(e.getJob("EM-109") == null && e.getJobs().length == 8 && e.getGraphEdges().length == 2, "undo create");
        check(e.createJob(null, "a@b.com", "s", "BILLING", 5, 1, 9, null).getId().equals("EM-109"), "id reused after undo");
        e.undo();
        boolean threw = false;
        try { e.undo(); } catch (IllegalStateException ex) { threw = true; }
        check(threw, "empty undo rejected");
        threw = false;
        try { e.createJob("X1", "a@b.com", "s", "BILLING", 5, 1, 9, "X1"); } catch (IllegalArgumentException ex) { threw = ex.getMessage().contains("cycle"); }
        check(threw && e.getJob("X1") == null && e.getGraphNodes().length == 8, "self-dependency rejected as cycle");
        threw = false;
        try { e.createJob("EM-101", "a@b.com", "s", "BILLING", 5, 1, 9, null); } catch (IllegalArgumentException ex) { threw = true; }
        check(threw, "duplicate id rejected");
        for (int bad : new int[] { 24, -2, 100 }) {
            threw = false;
            try { e.createJob(null, "a@b.com", "s", "BILLING", 5, 1, bad, null); } catch (IllegalArgumentException ex) { threw = ex.getMessage().contains("0-23"); }
            check(threw, "schedule hour " + bad + " rejected");
        }
        check(e.createJob(null, "a@b.com", "s", "BILLING", 5, 1, 3, null).getScheduledHour() == 3, "earlier hour allowed (runs tomorrow)");
        e.undo();

        // edit: cycle EM-101 -> EM-102 -> EM-103, so EM-101 may not require EM-103
        threw = false;
        try { e.editJob("EM-101", "a@b.com", "s", "BILLING", 5, 1, 8, "EM-103"); } catch (IllegalArgumentException ex) { threw = ex.getMessage().contains("cycle"); }
        check(threw && e.getJob("EM-101").getDependsOn() == null && e.getGraphEdges().length == 2, "edit cycle blocked, graph unchanged");
        e.editJob("EM-104", "x@y.com", "Reset v2", "TRANSACTIONAL", 6, 4, 15, "EM-106");
        EmailJob ed = e.getJob("EM-104");
        check(ed.getDuration() == 4 && ed.getRemainingHours() == 4 && ed.getScheduledHour() == 15 && e.getGraphEdges().length == 3, "edit applied, Rem = new Duration");
        e.undo();
        check(ed.getSubject().equals("Password reset code") && ed.getScheduledHour() == 10 && ed.getRemainingHours() == 1
                && ed.getDependsOn() == null && e.getGraphEdges().length == 2, "undo edit");

        // delete: refused while required; allowed for a leaf; undo restores it everywhere
        threw = false;
        try { e.deleteJob("EM-101"); } catch (IllegalStateException ex) { threw = ex.getMessage().contains("EM-102"); }
        check(threw, "delete refused while another job requires it");
        e.deleteJob("EM-103");
        check(e.getJob("EM-103") == null && e.getJobs().length == 7 && e.getGraphNodes().length == 7 && e.getIncomingQueueIds().length == 7, "delete");
        e.undo();
        check(e.getJob("EM-103") != null && e.getGraphEdges().length == 2 && e.getIncomingQueueIds().length == 8, "undo delete");

        e.stepHour(); // simulates hour 8
        check(e.getCurrentHour() == 9 && e.searchBySchedule(8, 8).length == 2 && e.getIncomingQueueIds().length == 0, "step drains FIFO queue into BST");
        check(e.searchBySchedule(EmailJob.MANUAL, EmailJob.MANUAL).length == 1, "search Manual schedule");
        check(e.searchById("em-101").length == 1 && e.searchByName("meralco").length == 2, "search by id / name");
        threw = false;
        try { e.undo(); } catch (IllegalStateException ex) { threw = true; }
        check(threw, "undo not allowed after a step");
        // running job disable + undo
        e.disableJob("EM-101");
        check(e.getRunning() == null, "disable running");
        e.undo();
        check(e.getRunning() != null && e.getRunning().getId().equals("EM-101") && e.getRunning().getStartHour() == 8, "undo restores running job");
        // manual run rule 1: dependency guard (400) beats everything else
        String msg = "";
        try { e.manualBypassRun("EM-102"); } catch (IllegalArgumentException ex) { msg = ex.getMessage(); }
        check(msg.startsWith("Cannot run EM-102 yet: required dependency EM-101 - Meralco Billing Notice must be COMPLETED first")
                && e.getJob("EM-102").getStatus() == JobStatus.PENDING, "dependency guard blocks, status unchanged: " + msg);
        // rule 2: single core busy (409)
        msg = "";
        try { e.manualBypassRun("EM-108"); } catch (IllegalStateException ex) { msg = ex.getMessage(); }
        check(msg.contains("busy running EM-101") && e.getJob("EM-108").getStatus() == JobStatus.PENDING, "busy core blocks manual run");
        threw = false;
        try { e.manualBypassRun("EM-101"); } catch (IllegalStateException ex) { threw = ex.getMessage().contains("already RUNNING"); }
        check(threw, "running job cannot be run again");
        // rule 3: bypass a READY job -> leaves the heap, RUNNING immediately; undo puts it back
        e.disableJob("EM-101"); // frees the core
        check(e.getJob("EM-105").getStatus() == JobStatus.READY && e.getHeapIds().length == 1, "EM-105 waiting in heap");
        e.manualBypassRun("EM-105");
        check(e.getRunning().getId().equals("EM-105") && e.getHeapIds().length == 0 && e.getJob("EM-105").getStartHour() == 9,
                "READY job bypassed: removed from heap, RUNNING, Start = now");
        e.undo();
        check(e.getRunning() == null && e.getJob("EM-105").getStatus() == JobStatus.READY && e.getHeapIds().length == 1
                && e.getJob("EM-105").getStartHour() == -1, "undo bypass restores READY in heap");
        // bypass a PENDING Manual job -> leaves the BST; heap order resumes after it completes
        e.manualBypassRun("EM-108");
        check(e.getRunning().getId().equals("EM-108") && e.searchBySchedule(EmailJob.MANUAL, EmailJob.MANUAL).length == 0
                && e.getHistory(false)[0].getAction().equals("MANUAL BYPASS RUN"), "PENDING job bypassed: removed from BST, logged");
        threw = false;
        try { e.manualBypassRun("EM-101"); } catch (IllegalStateException ex) { threw = ex.getMessage().contains("CANCELLED"); }
        check(threw, "cancelled job cannot run");
        e.stepHour(); e.stepHour(); e.stepHour(); // hours 9, 10, 11
        EmailJob m = e.getJob("EM-108");
        check(m.getStatus() == JobStatus.COMPLETED && m.getStartHour() == 9 && m.getFinishHour() == 12 && e.getRunning() == null, "bypassed job completes");
        threw = false;
        try { e.manualBypassRun("EM-108"); } catch (IllegalStateException ex) { threw = ex.getMessage().contains("COMPLETED"); }
        check(threw, "completed job cannot run again");
        e.stepHour(); // hour 12: back to normal priority order (EM-104 p10 beats EM-106 p9, EM-107 p5, EM-105 p2)
        check(e.getJob("EM-104").getStartHour() == 12 && e.getJob("EM-104").getStatus() == JobStatus.COMPLETED, "dispatcher resumes from the heap");
    }

    private static EmailSchedulerEngine presetEngine() {
        EmailSchedulerEngine e = new EmailSchedulerEngine();
        e.loadPresets();
        return e;
    }

    /** Every structure must behave on a blank system: startup, after Reset, and stepping while empty. */
    private static void emptySystem() {
        EmailSchedulerEngine e = new EmailSchedulerEngine();
        for (int round = 0; round < 2; round++) {
            check(e.getJobs().length == 0 && e.getCurrentHour() == 8 && e.getDayCount() == 1 && e.getRunning() == null, "starts empty at Day 1 Hour 8");
            check(e.getProjectedExecutionOrder().length == 0 && e.getHeapIds().length == 0 && e.getIncomingQueueIds().length == 0, "empty order / heap / queue");
            check(e.getGraphNodes().length == 0 && e.getGraphEdges().length == 0 && e.getDependencyOrder().length == 0, "empty graph + DFS");
            check(e.getHistory(true).length == 0 && e.getHistory(false).length == 0 && e.getGantt().length == 0, "empty history + gantt");
            check(e.searchBySchedule(0, 23).length == 0 && e.searchByName("x").length == 0 && e.searchById("EM-101").length == 0, "searches on empty");
            check(EmailSchedulerEngine.filterByStatus(e.getJobs(), "PENDING").length == 0 && e.optimizeKnapsack(10).selected().length == 0, "filter + knapsack on empty");
            check(e.isFinished() && e.getUndoSize() == 0 && e.getMetrics().totalJobs() == 0, "nothing to run, nothing to undo");
            boolean threw = false;
            try { e.undo(); } catch (IllegalStateException ex) { threw = true; }
            check(threw, "undo on empty is a clean error");
            e.stepHour(); e.stepHour(); // idle hours are fine
            check(e.getCurrentHour() == 10 && e.getGantt().length == 1 && e.getGantt()[0].jobId() == null, "idle steps on empty system");
            e.createJob(null, "a@b.com", "s", "BILLING", 5, 1, 10, null);
            e.stepHour();
            check(e.getJob("EM-101").getStatus() == JobStatus.COMPLETED, "added job runs");
            e.reset();
        }
        // Reset while jobs are in every status at once leaves nothing behind
        e.loadPresets();
        e.disableJob("EM-108");
        e.stepHour(); e.stepHour(); e.stepHour(); e.stepHour(); // 8-11: EM-101 and EM-104 complete, others wait
        e.manualBypassRun("EM-102");               // RUNNING via bypass
        SimulationMetrics mm = e.getMetrics();
        check(e.getRunning() != null && mm.completed() > 0 && mm.cancelled() > 0 && mm.pending() + mm.ready() > 0, "mixed statuses before reset");
        e.reset();
        check(e.getJobs().length == 0 && e.getHeapIds().length == 0 && e.getIncomingQueueIds().length == 0 && e.searchBySchedule(0, 23).length == 0
                && e.searchBySchedule(EmailJob.MANUAL, EmailJob.MANUAL).length == 0 && e.getGraphNodes().length == 0 && e.getHistory(true).length == 0
                && e.getGantt().length == 0 && e.getUndoSize() == 0 && e.getRunning() == null && e.getCurrentHour() == 8 && e.getDayCount() == 1,
                "reset with PENDING/READY/RUNNING/COMPLETED/CANCELLED jobs wipes every structure");
        int[] sizes = e.getStructureSizes();
        int sizeSum = 0;
        for (int i = 0; i < sizes.length - 1; i++) sizeSum += sizes[i]; // last = bucket capacity, never 0
        check(sizeSum == 0 && sizes[9] == 16 && e.getScheduleIndex().length == 0, "every structure size is 0 after reset");
        for (int i = 0; i < 3; i++) e.loadPresets(); // 24 jobs: table rehashes past 16 buckets
        e.reset();
        check(e.getStructureSizes()[9] == 16, "reset after growth: hash table back to 16 buckets, same as startup");
        e.loadPresets();
        int[] z = e.getStructureSizes(); // hashTable, queue, heap, bst, V, E, undo, history, gantt
        check(z[0] == 8 && z[1] == 8 && z[2] == 0 && z[3] == 0 && z[4] == 8 && z[5] == 2 && z[6] == 0 && z[7] == 9 && z[8] == 0, "live structure sizes after presets");
        e.stepHour();
        z = e.getStructureSizes();
        check(z[1] == 0 && z[3] == 8 && z[2] == 1 && z[8] == 1, "queue drained into BST/heap after one hour");
        EmailJob[] idx = e.getScheduleIndex();
        boolean sortedByHour = idx.length == 8;
        for (int i = 1; i < idx.length; i++) sortedByHour &= idx[i - 1].getScheduledHour() <= idx[i].getScheduledHour();
        check(sortedByHour && idx[0].isManual(), "BST in-order walk lists jobs by hour, Manual first");
        e.reset();
        // presets after a user job: next free ids, and dependencies point at the right jobs
        e.createJob(null, "me@x.com", "My own job", "BILLING", 5, 1, 9, null);
        EmailJob[] p = e.getProjectedExecutionOrder().length == 1 ? e.loadPresets() : null;
        check(p != null && p[0].getId().equals("EM-102") && p[7].getId().equals("EM-109"), "presets take the next free ids");
        check(p[1].getDependsOn().equals("EM-102") && p[2].getDependsOn().equals("EM-103") && e.getGraphEdges().length == 2, "preset dependencies follow the real ids");
        check(e.getUndoSize() == 1 && e.undo().contains("EM-101"), "presets not on the undo stack; user's own undo kept");
        e.loadPresets();
        check(e.getJobs().length == 16 && e.getJob("EM-117") != null, "loading twice never collides");
        e.stepHour(); e.stepHour(); e.stepHour(); e.stepHour(); // hours 8-11
        e.reset();
        e.loadPresets(); // loaded at 8:00 AM again
        check(e.getJob("EM-101").getScheduledHour() == 8 && e.getJob("EM-106").getScheduledHour() == 12, "preset hours relative to load time");
        e.stepHour(); e.stepHour(); e.stepHour(); // to 11:00 AM
        e.reset();
        for (int i = 0; i < 3; i++) e.stepHour();
        e.loadPresets(); // loaded at 11:00 AM
        check(e.getJob("EM-101").getScheduledHour() == 11 && e.getJob("EM-106").getScheduledHour() == 15
                && e.getJob("EM-108").isManual(), "presets loaded later start at the current hour");
    }

    private static String orderOf(EmailJob[] jobs) {
        StringBuilder sb = new StringBuilder();
        for (EmailJob j : jobs) sb.append(j.getId()).append('=').append(j.getOrderLabel()).append(' ');
        return sb.toString().trim();
    }

    private static void executionOrder() {
        EmailSchedulerEngine e = presetEngine();
        String o = orderOf(e.getProjectedExecutionOrder());
        check(o.equals("EM-101=Sched Hr 8 EM-105=Sched Hr 8 EM-104=Sched Hr 10 EM-107=Sched Hr 11 EM-106=Sched Hr 12 "
                + "EM-102=After EM-101 EM-103=After EM-102 EM-108=Manual"), "initial order (BST in-order, ties by priority): " + o);
        e.stepHour(); // hour 8: EM-101 runs, EM-105 waits in the heap
        EmailJob[] ord = e.getProjectedExecutionOrder();
        o = orderOf(ord);
        check(o.startsWith("EM-101=NOW EM-105=NEXT EM-104=Sched Hr 10"), "NOW / NEXT after a step: " + o);
        for (int i = 0; i < ord.length; i++) check(ord[i].getExecutionOrder() == i + 1, "rank " + (i + 1));
        check(e.getHeapIds().length == 1, "heap not consumed by the prediction");
        e.createJob(null, "a@b.com", "early", "BILLING", 9, 1, 7, null);
        check(orderOf(e.getProjectedExecutionOrder()).contains("EM-106=Sched Hr 12 EM-109=Sched Hr 7 (tmrw)"), "passed hour wraps to tomorrow");
        e.undo();
        e.stepHour(); e.stepHour(); // hours 9, 10: EM-101 completes at 11; EM-104 (p10) joins the heap at 10
        o = orderOf(e.getProjectedExecutionOrder());
        check(o.startsWith("EM-104=NEXT EM-102=#2 EM-105=#3"), "idle core: heap order NEXT, #2, #3: " + o);
        e.manualBypassRun("EM-105"); // bypass jumps the lowest-priority job to NOW; previous NEXT stays NEXT
        o = orderOf(e.getProjectedExecutionOrder());
        check(o.startsWith("EM-105=NOW EM-104=NEXT EM-102=#2"), "bypass reorders: " + o);
        e.undo();
        e.editJob("EM-102", "billing@acme-corp.com", "Payment receipt for Meralco bill", "BILLING", 10, 2, 9, "EM-101");
        o = orderOf(e.getProjectedExecutionOrder());
        check(o.startsWith("EM-102=NEXT EM-104=#2"), "priority edit reorders (tie broken by earlier hour): " + o);
        e.disableJob("EM-102");
        o = orderOf(e.getProjectedExecutionOrder());
        check(o.startsWith("EM-104=NEXT") && o.contains("EM-103=Blocked: EM-102 cancelled") && o.endsWith("EM-102=—"), "disable: " + o);
        int n = e.getJobs().length;
        check(e.getProjectedExecutionOrder().length == n, "every job ranked exactly once");
    }

    /** Real-time format rule, strict rejection on add / edit, and Send Fail for a missing address. */
    private static void emailValidation() {
        for (String ok : new String[] { "johndoe@example.com", "a.b+c_d-e@sub.example.co", "juan.delacruz@school.edu.ph" }) {
            check(EmailJob.isValidEmail(ok), "valid email: " + ok);
        }
        for (String bad : new String[] { "johndoe", "johndoe@", "johndoe@example", "@example.com", "john doe@example.com",
                "abc", "a@b.c", "a@@b.com", "", null }) {
            check(!EmailJob.isValidEmail(bad), "invalid email: " + bad);
        }
        EmailSchedulerEngine e = new EmailSchedulerEngine();
        for (String bad : new String[] { "johndoe@", "abc", "john doe@example.com" }) {
            String msg = "";
            try { e.createJob(null, bad, "s", "BILLING", 5, 1, 8, null); } catch (IllegalArgumentException ex) { msg = ex.getMessage(); }
            check(msg.equals(EmailSchedulerEngine.INVALID_EMAIL), "create refuses " + bad);
        }
        check(e.getJobs().length == 0 && e.getIncomingQueueIds().length == 0 && e.getHistory(true).length == 0, "refused job left no trace");
        EmailJob good = e.createJob(null, " johndoe@example.com ", "Hello", "BILLING", 5, 1, 8, null);
        check(good.getRecipient().equals("johndoe@example.com") && good.getId().equals("EM-101"), "valid email accepted (trimmed)");
        String msg = "";
        try { e.editJob("EM-101", "johndoe@example", "Hello", "BILLING", 5, 1, 8, null); } catch (IllegalArgumentException ex) { msg = ex.getMessage(); }
        check(msg.equals(EmailSchedulerEngine.INVALID_EMAIL) && good.getRecipient().equals("johndoe@example.com"), "edit refuses malformed, job unchanged");

        // empty address: accepted, then Send Fail at dispatch without using the core
        EmailJob none = e.createJob(null, "   ", "No address", "NEWSLETTER", 9, 2, 8, null);
        check(none.getRecipient().isEmpty() && !none.hasRecipient(), "empty recipient accepted as no address");
        e.stepHour(); // hour 8: EM-102 (p9) is dispatched first and Send Fails, then EM-101 runs
        check(none.getStatus() == JobStatus.CANCELLED && none.getStartHour() == -1, "no-address job CANCELLED at dispatch");
        check(good.getStartHour() == 8 && good.getStatus() == JobStatus.COMPLETED, "core went to the next job (1 hr, done this hour), not the failed one");
        boolean logged = false;
        for (ExecutionHistoryList.Entry h : e.getHistory(true)) {
            if (h.getJobId().equals(none.getId())) logged |= h.getAction().equals("SEND FAILED") && h.getMessage().equals(EmailSchedulerEngine.SEND_FAILED);
        }
        check(logged, "SEND FAILED logged in history");

        // manual Run of a no-address job fails at once; Undo restores it
        EmailJob manual = e.createJob(null, "", "Manual no address", "BILLING", 5, 1, EmailJob.MANUAL, null);
        e.manualBypassRun(manual.getId());
        check(manual.getStatus() == JobStatus.CANCELLED && e.getRunning() == null, "manual Run with no address Send Fails, core IDLE");
        check(e.getHistory(false)[0].getAction().equals("SEND FAILED"), "manual Send Fail logged");
        e.undo();
        check(manual.getStatus() == JobStatus.PENDING && e.searchBySchedule(EmailJob.MANUAL, EmailJob.MANUAL).length == 1, "undo restores the failed run");
    }

    private static void presetRun() {
        EmailSchedulerEngine e = presetEngine();
        check(e.getHistory(true).length == 9 && e.getHistory(false)[0].getAction().equals("PRESETS"), "8 CREATED events + 1 PRESETS event");
        e.stepHour(); // hour 8
        EmailJob a = e.getJob("EM-101");
        check(e.getRunning() == a && a.getStartHour() == 8 && a.getRemainingHours() == 2 && a.getFinishHour() == -1, "hour 8: EM-101 starts, Rem 3 -> 2");
        e.stepHour(); // hour 9
        check(a.getStartHour() == 8 && a.getRemainingHours() == 1, "start not overwritten, Rem 1");
        check(e.getJob("EM-102").getStatus() == JobStatus.PENDING && e.getJob("EM-102").isDue(), "EM-102 due at 9 but waits for EM-101");
        e.stepHour(); // hour 10
        check(a.getStatus() == JobStatus.COMPLETED && a.getRemainingHours() == 0 && a.getFinishHour() == 11, "3 hrs from 8 finishes at 11");
        check(e.getJob("EM-102").getStatus() == JobStatus.READY, "EM-102 unlocked when EM-101 completed");
        e.runAll();
        check(e.isFinished(), "run stops when only Manual jobs remain");
        for (EmailJob j : e.getJobs()) {
            JobStatus want = j.getId().equals("EM-107") ? JobStatus.CANCELLED
                    : j.getId().equals("EM-108") ? JobStatus.PENDING : JobStatus.COMPLETED;
            check(j.getStatus() == want, j.getId() + " expected " + want + " got " + j.getStatus());
            if (want == JobStatus.COMPLETED) check(j.getFinishHour() - j.getStartHour() == j.getDuration(), j.getId() + " Finish - Start == Duration");
        }
        String order = "";
        for (ExecutionHistoryList.Entry h : e.getHistory(true)) if (h.getAction().equals("COMPLETED")) order += h.getJobId() + " ";
        check(order.equals("EM-101 EM-104 EM-106 EM-102 EM-103 EM-105 "), "completion order, got " + order);
        check(e.getJob("EM-106").getStartHour() == 12 && e.getJob("EM-106").getFinishHour() == 14, "2 hrs from 12 finishes at 14");
        check(e.getJob("EM-107").getFinishHour() == -1 && e.getJob("EM-107").getStartHour() == -1, "EM-107 cancelled at dispatch, Start/Finish -");
        SimulationMetrics m = e.getMetrics();
        check(m.currentHour() == 22 && m.dayCount() == 1 && m.completed() == 6 && m.cancelled() == 1 && m.pending() == 1, "metrics " + m);
        e.manualBypassRun("EM-108");
        check(e.getRunning().getId().equals("EM-108") && e.getJob("EM-108").getStartHour() == 22, "bypass on an idle core");
        e.runAll(); // 3 hrs from 22: hours 22, 23, 0 (Day 2) -> finishes Day 2 Hour 1
        EmailJob mj = e.getJob("EM-108");
        check(mj.getStatus() == JobStatus.COMPLETED && mj.getStartHour() == 22 && mj.getFinishHour() == 25, "manual job wraps past midnight");
        check(e.getCurrentHour() == 1 && e.getDayCount() == 2 && e.now() == 25, "clock wrapped to Day 2 Hour 1");
        check(e.getGantt().length > 0 && e.getElapsedHours() == 17, "gantt over elapsed hours");
        // a job scheduled at an hour that already passed today runs tomorrow
        e.createJob(null, "a@b.com", "Tomorrow", "BILLING", 5, 1, 0, null);
        e.runAll();
        EmailJob t = e.getJob("EM-109");
        check(t.getStartHour() == 48 && t.getFinishHour() == 49 && e.getDayCount() == 3, "hour 0 job ran on Day 3 at 12:00 AM");
        String[] depOrder = e.getDependencyOrder();
        check(indexOf(depOrder, "EM-101") < indexOf(depOrder, "EM-102") && indexOf(depOrder, "EM-102") < indexOf(depOrder, "EM-103"), "preset DFS dependency order");
        check(e.optimizeKnapsack(10).selected().length == 0, "nothing pending after run");
        check(ids(EmailSchedulerEngine.filterByStatus(e.getJobs(), "CANCELLED")).equals("EM-107"), "filter CANCELLED");
        e.reset();
        check(e.getCurrentHour() == 8 && e.getDayCount() == 1 && e.getElapsedHours() == 0 && e.getJobs().length == 0
                && e.getHistory(true).length == 0 && e.getGantt().length == 0 && e.getRunning() == null, "reset erases everything");
        e.loadPresets();
        check(e.getJobs()[0].getId().equals("EM-101"), "ids restart at EM-101 after reset");
        for (EmailJob r : e.getJobs()) check(r.getRemainingHours() == r.getDuration() && r.getStartHour() == -1 && r.getFinishHour() == -1, "fresh preset " + r.getId());
        check(e.optimizeKnapsack(5).totalWeight() <= 5, "optimize respects budget");
    }

    private static int indexOf(String[] a, String s) {
        for (int i = 0; i < a.length; i++) if (a[i].equals(s)) return i;
        return -1;
    }

    private static String ids(EmailJob[] jobs) {
        StringBuilder sb = new StringBuilder();
        for (EmailJob j : jobs) sb.append(j.getId());
        return sb.toString();
    }
}
