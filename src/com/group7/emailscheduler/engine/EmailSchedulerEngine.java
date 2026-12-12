package com.group7.emailscheduler.engine;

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
import com.group7.emailscheduler.dsa.UndoActionStack;
import com.group7.emailscheduler.model.EmailJob;
import com.group7.emailscheduler.model.JobStatus;
import com.group7.emailscheduler.model.SimulationMetrics;
import com.group7.emailscheduler.model.UndoRecord;

import java.util.NoSuchElementException;

/**
 * Single-threaded, whole-hour, non-preemptive priority scheduler for email jobs
 * (one simulated core: at most one RUNNING job). All public methods are synchronized as a
 * safety measure; the Swing UI calls them only on the Event Dispatch Thread, so there is no parallelism.
 *
 * <p>Clock: {@code currentHour} (0-23) and {@code dayCount} (1, 2, ...), starting at Day 1,
 * Hour 8 (8:00 AM). One step simulates the hour {@code currentHour}; at 23 it wraps to 0 and
 * the day advances. Start/finish times are absolute hours {@link #now()} = (day - 1) * 24 + hour.
 *
 * <p>Index invariant: a non-CANCELLED job is in at most one of {@link IncomingEmailQueue}
 * (created since the last step) or {@link ScheduledTickBST} (keyed by scheduledHour,
 * -1 = Manual); READY jobs are also in {@link EmailPriorityHeap}. CANCELLED jobs, and jobs
 * started by a manual bypass run, are in neither.
 *
 * <p>Errors: IllegalArgumentException = bad input, NoSuchElementException = unknown job,
 * IllegalStateException = operation not allowed in the current state.
 */
public final class EmailSchedulerEngine {
    /** Maximum simulated hours per session (Gantt capacity, about 20 days). */
    public static final int MAX_HOURS = GanttTimelineArray.MAX_TICKS;
    /** The clock starts at Hour 8 (8:00 AM) on Day 1, like a school/office workday. */
    public static final int START_HOUR = 8;
    /** Refusal for a non-empty recipient that is not shaped like johndoe@example.com. */
    public static final String INVALID_EMAIL = "Invalid email address format. Please enter a valid email (e.g., johndoe@example.com).";
    /** History message when a job is dispatched with no recipient address. */
    public static final String SEND_FAILED = "Send Failed: No recipient address detected";
    /** First auto-generated id number (EM-101, EM-102, ...). */
    private static final int FIRST_ID = 101;

    private final IncomingEmailQueue incoming = new IncomingEmailQueue();
    private final EmailPriorityHeap readyHeap = new EmailPriorityHeap();
    private final EmailJobHashTable table = new EmailJobHashTable();
    private final EmailDependencyGraph graph = new EmailDependencyGraph();
    private final UndoActionStack undoStack = new UndoActionStack();
    private final ExecutionHistoryList history = new ExecutionHistoryList();
    private final ScheduledTickBST hourIndex = new ScheduledTickBST();
    private final GanttTimelineArray gantt = new GanttTimelineArray();

    /** All jobs in creation order (plain growable array, used for listing). */
    private EmailJob[] allJobs = new EmailJob[16];
    private int jobCount;

    private int currentHour;   // clock hour 0-23
    private int dayCount;      // 1, 2, ...
    private int elapsedHours;  // hours simulated since reset (Gantt index)
    private int nextIdNumber = FIRST_ID;
    private EmailJob running;

    /** Creates an empty engine: 0 jobs, core IDLE, Day 1 Hour 8 (presets load only on request). */
    public EmailSchedulerEngine() { reset(); }

    // ------------------------------------------------------------------ mutations

    /**
     * Validates and creates a PENDING job and enqueues it in the FIFO arrival queue.
     * O(1) avg hash + O(V+E) DFS cycle check.
     *
     * @param id            optional explicit id (null/blank = auto "EM-###")
     * @param category      TRANSACTIONAL | BILLING | NEWSLETTER | FOLLOW_UP
     * @param scheduledHour clock hour 0-23 at which the job becomes due (Automatic), or {@link EmailJob#MANUAL}
     * @param dependsOn     optional prerequisite job id ("Requires")
     * @return the new job
     */
    public synchronized EmailJob createJob(String id, String recipient, String subject, String category,
                                           int priority, int duration, int scheduledHour, String dependsOn) {
        recipient = recipient == null ? "" : recipient.trim(); // "" = no address: allowed, it Send Fails at dispatch
        subject = trimToNull(subject);
        dependsOn = trimToNull(dependsOn);
        id = trimToNull(id);
        EmailJob.Category cat = validate(recipient, subject, category, priority, duration, scheduledHour);

        if (id == null) {
            do { id = "EM-" + nextIdNumber++; } while (table.containsKey(id));
        } else if (!id.matches("[A-Za-z0-9_-]{1,20}")) {
            throw new IllegalArgumentException("id must be 1-20 letters, digits, '_' or '-'");
        } else if (table.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate job id: " + id);
        }

        graph.addVertex(id);
        try {
            linkPrerequisite(id, dependsOn);
        } catch (IllegalArgumentException e) {
            graph.removeVertex(id);
            throw e;
        }

        EmailJob job = new EmailJob(id, recipient, subject, cat, priority, duration, scheduledHour, dependsOn);
        table.put(id, job);
        appendJob(job);
        incoming.enqueue(job); // indexed in the BST when drained at the next step
        undoStack.push(new UndoRecord(UndoRecord.Type.CREATE, job, true));
        log(now(), job, "CREATED", describe(job));
        return job;
    }

    /**
     * Edits a PENDING or READY job: updates the hash-table entry in place, re-keys it in the
     * BST, re-inserts it in the heap and swaps its dependency edge after a DFS cycle check.
     * O(V+E) cycle check + O(n) heap/queue removal + O(h) BST re-key.
     */
    public synchronized EmailJob editJob(String id, String recipient, String subject, String category,
                                         int priority, int duration, int scheduledHour, String dependsOn) {
        EmailJob job = require(id);
        if (job.getStatus() != JobStatus.PENDING && job.getStatus() != JobStatus.READY) {
            throw new IllegalStateException("Only PENDING or READY jobs can be edited (" + id + " is " + job.getStatus() + ")");
        }
        recipient = recipient == null ? "" : recipient.trim(); // "" = no address: allowed, it Send Fails at dispatch
        subject = trimToNull(subject);
        dependsOn = trimToNull(dependsOn);
        EmailJob.Category cat = validate(recipient, subject, category, priority, duration, scheduledHour);

        String oldDep = job.getDependsOn();
        boolean depChanged = oldDep == null ? dependsOn != null : !oldDep.equals(dependsOn);
        if (depChanged) {
            if (oldDep != null) graph.removeEdge(oldDep, id);
            try {
                linkPrerequisite(id, dependsOn);
            } catch (IllegalArgumentException e) {
                if (oldDep != null) graph.addEdge(oldDep, id);
                throw e;
            }
        }

        boolean inQueue = unindex(job); // BST is keyed by the hour, so remove before it changes
        undoStack.push(new UndoRecord(UndoRecord.Type.EDIT, job, inQueue));
        if (scheduledHour != job.getScheduledHour()) job.setDue(false); // a new schedule must be reached again
        job.setDetails(recipient, subject, cat, priority, duration, scheduledHour, dependsOn);
        job.setRemainingHours(duration); // never started (PENDING/READY), so Rem = Duration
        job.setStartHour(-1);
        job.setFinishHour(-1);
        if (job.getStatus() == JobStatus.READY && !prerequisiteDone(job)) job.setStatus(JobStatus.PENDING);
        index(job, inQueue);
        log(now(), job, "EDITED", describe(job));
        return job;
    }

    /**
     * Manual Run = priority-queue and schedule bypass. Checks, in order:
     * <ol>
     *   <li>the job must be PENDING or READY (not RUNNING / COMPLETED / CANCELLED);</li>
     *   <li>dependency guard: its prerequisite (hash-table lookup) must be COMPLETED
     *       ({@link IllegalArgumentException});</li>
     *   <li>single core must be idle: no other job RUNNING ({@link IllegalStateException}).</li>
     * </ol>
     * Then the job is removed from the arrival queue / ScheduledTickBST / EmailPriorityHeap (so it can
     * never be dispatched twice) and becomes the RUNNING job immediately. It works its first hour at
     * the next step; when it completes, its dependents unlock and normal heap dispatch resumes.
     * O(n) queue/heap removal + O(h) BST delete.
     */
    public synchronized void manualBypassRun(String id) {
        EmailJob job = require(id);
        JobStatus s = job.getStatus();
        if (s == JobStatus.RUNNING) throw new IllegalStateException(id + " is already RUNNING on the core.");
        if (s == JobStatus.COMPLETED) throw new IllegalStateException(id + " is already COMPLETED, so there is nothing left to run.");
        if (s == JobStatus.CANCELLED) {
            throw new IllegalStateException(id + " is CANCELLED, so it cannot run. Use Undo, or add it again as a new job.");
        }
        EmailJob pre = prerequisite(job);
        if (pre != null && pre.getStatus() != JobStatus.COMPLETED) {
            throw new IllegalArgumentException("Cannot run " + id + " yet: required dependency " + pre.getId() + " - "
                    + pre.getSubject() + " must be COMPLETED first (it is " + pre.getStatus() + ").");
        }
        if (running != null) {
            throw new IllegalStateException("System is currently busy running " + running.getId()
                    + ". Wait for it to finish or advance the clock before running another job.");
        }
        boolean inQueue = incoming.contains(id);
        undoStack.push(new UndoRecord(UndoRecord.Type.RUN, job, inQueue));
        if (!job.hasValidRecipient()) { // nothing to send to: the run fails at once and the core stays IDLE (Undo restores it)
            cancel(job, "SEND FAILED", SEND_FAILED);
            return;
        }
        unindex(job); // leaves queue, BST and heap: no duplicate dispatch is possible
        running = job;
        job.setStatus(JobStatus.RUNNING);
        if (job.getStartHour() == -1) job.setStartHour(now());
        log(now(), job, "MANUAL BYPASS RUN", "Skipped the schedule and priority queue; now RUNNING on the core");
    }

    /**
     * Disable: marks a non-terminal job CANCELLED and removes it from the queue/heap/BST.
     * Dependents are cancelled lazily when they become due. O(n).
     */
    public synchronized void disableJob(String id) {
        EmailJob job = require(id);
        if (job.getStatus().isTerminal()) throw new IllegalStateException("Job " + id + " is already " + job.getStatus());
        undoStack.push(new UndoRecord(UndoRecord.Type.DISABLE, job, incoming.contains(id)));
        cancel(job, "DISABLED", "Disabled by user");
    }

    /**
     * Delete: removes the job from every structure (hash table, list, queue, BST, heap, graph).
     * Refused while another job still requires it, so no dangling dependency is left. O(V^2 + E).
     */
    public synchronized void deleteJob(String id) {
        EmailJob job = require(id);
        String[] dependents = graph.dependentsOf(id);
        if (dependents.length > 0) {
            throw new IllegalStateException("Cannot delete " + id + ": " + String.join(", ", dependents)
                    + " requires it. Edit or delete " + (dependents.length == 1 ? "that job" : "those jobs") + " first.");
        }
        boolean inQueue = unindex(job);
        undoStack.push(new UndoRecord(UndoRecord.Type.DELETE, job, inQueue));
        table.remove(id);
        removeJob(job);
        graph.removeVertex(id);
        log(now(), job, "DELETED", "Removed from all data structures");
    }

    /**
     * Reverses the most recent create/run/disable/edit/delete made since the last simulation step.
     * O(n) (plus the O(V+E) graph work for create/delete).
     * @return a human-readable description of what was undone
     * @throws IllegalStateException if there is nothing to undo
     */
    public synchronized String undo() {
        UndoRecord r = undoStack.pop();
        if (r == null) throw new IllegalStateException("Nothing to undo since the last simulation step");
        EmailJob job = r.getJob();
        String id = job.getId();
        String msg;
        switch (r.getType()) {
            case CREATE -> {
                unindex(job);
                table.remove(id);
                removeJob(job);
                graph.removeVertex(id);
                if (id.equals("EM-" + (nextIdNumber - 1))) nextIdNumber--;
                msg = "Undid creation of " + id;
            }
            case RUN -> {
                unindex(job); // frees the core
                r.restore();
                index(job, r.wasInIncomingQueue());
                msg = "Undid manual run of " + id + " (back to " + job.getStatus() + ")";
            }
            case DISABLE -> {
                r.restore();
                index(job, r.wasInIncomingQueue());
                msg = "Undid Disable of " + id + " (restored to " + job.getStatus() + ")";
            }
            case EDIT -> {
                if (job.getDependsOn() != null) graph.removeEdge(job.getDependsOn(), id);
                unindex(job);
                r.restore();
                if (job.getDependsOn() != null) graph.addEdge(job.getDependsOn(), id);
                index(job, r.wasInIncomingQueue());
                msg = "Undid edit of " + id;
            }
            default -> { // DELETE
                table.put(id, job);
                appendJob(job); // shortcut: restored job goes to the end of the list, not its old position
                graph.addVertex(id);
                if (job.getDependsOn() != null) graph.addEdge(job.getDependsOn(), id);
                index(job, r.wasInIncomingQueue());
                msg = "Undid deletion of " + id;
            }
        }
        log(now(), job, "UNDO", msg);
        return msg;
    }

    /**
     * Advances the clock by one hour: drain queue, mark jobs scheduled at this hour as due (BST),
     * promote due jobs, dispatch from the heap if the core is idle, run one hour, finish.
     * An idle hour is allowed (the Live Clock keeps ticking). Clears the undo stack. O(n + k log n).
     * @throws IllegalStateException if MAX_HOURS is reached
     */
    public synchronized void stepHour() {
        if (elapsedHours >= MAX_HOURS) throw new IllegalStateException("Reached the " + MAX_HOURS + "-hour simulation limit; press Reset");
        undoStack.clear();

        // (a) drain arrivals in FIFO order into the BST index
        while (!incoming.isEmpty()) hourIndex.insert(incoming.dequeue());

        // (b1) BST lookup: every PENDING job scheduled at this clock hour is now due (Manual = -1 never matches)
        for (EmailJob j : hourIndex.search(currentHour)) {
            if (j.getStatus() == JobStatus.PENDING) j.setDue(true);
        }
        // (b2) promote due PENDING jobs whose prerequisite is COMPLETED; cancel those whose prerequisite was cancelled
        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            if (j.getStatus() != JobStatus.PENDING || !j.isDue()) continue;
            EmailJob pre = prerequisite(j);
            if (pre != null && pre.getStatus() == JobStatus.CANCELLED) {
                cancel(j, "DISABLED", "Prerequisite " + pre.getId() + " was cancelled");
            } else if (pre == null || pre.getStatus() == JobStatus.COMPLETED) {
                j.setStatus(JobStatus.READY);
                readyHeap.insert(j);
            } // else: stays PENDING until the prerequisite completes
        }

        // (c) GREEDY dispatch (non-preemptive, single core): take the locally best choice, the highest-priority
        //     READY job (heap max), and never revisit it. A job with no address Send Fails without using the core.
        while (running == null && !readyHeap.isEmpty()) {
            EmailJob next = readyHeap.extractMax();
            if (!next.hasValidRecipient()) {
                cancel(next, "SEND FAILED", next.hasRecipient() ? "Send Failed: invalid recipient " + next.getRecipient() : SEND_FAILED);
                continue;
            }
            running = next;
            next.setStatus(JobStatus.RUNNING);
            if (next.getStartHour() == -1) next.setStartHour(now()); // set once, never overwritten
            log(now(), next, "STARTED", "Sending to " + next.getRecipient());
        }

        // (d) run one hour of work on the single core
        if (running != null) {
            gantt.record(elapsedHours, running.getId());
            running.setRemainingHours(Math.max(0, running.getRemainingHours() - 1));
            // (e) finish, and unlock due dependents immediately
            if (running.getRemainingHours() == 0) {
                EmailJob done = running;
                running = null;
                done.setStatus(JobStatus.COMPLETED);
                done.setFinishHour(now() + 1); // e.g. 2 hrs started at 8 -> works hours 8 and 9 -> finishes at 10
                log(now() + 1, done, "COMPLETED", "Sent to " + done.getRecipient());
                for (String depId : graph.dependentsOf(done.getId())) {
                    EmailJob dep = table.get(depId);
                    if (dep != null && dep.getStatus() == JobStatus.PENDING && dep.isDue()) {
                        dep.setStatus(JobStatus.READY);
                        readyHeap.insert(dep);
                    }
                }
            }
        } else {
            gantt.record(elapsedHours, null);
        }
        // (f) advance the clock; 23 wraps to 0 on the next day
        elapsedHours++;
        if (++currentHour == EmailJob.HOURS_PER_DAY) {
            currentHour = 0;
            dayCount++;
        }
    }

    /** Steps until nothing can progress without the user, or MAX_HOURS is reached. O(T * step). */
    public synchronized void runAll() {
        while (!isFinished() && elapsedHours < MAX_HOURS) stepHour();
    }

    /**
     * Reset: erases every job and returns to a blank system. Clears all eight DSA structures
     * (hash table, heap, BST, graph, FIFO queue, undo stack, Gantt array, history list), sets the
     * core IDLE, the next id back to EM-101 and the clock to Day 1, Hour 8. Does not reload presets.
     * O(capacity) for the array-backed structures, O(1) for the linked ones.
     */
    public synchronized void reset() {
        incoming.clear();
        readyHeap.clear();
        table.clear();
        graph.clear();
        undoStack.clear();
        history.clear();
        hourIndex.clear();
        gantt.clear();
        allJobs = new EmailJob[16];
        jobCount = 0;
        currentHour = START_HOUR;
        dayCount = 1;
        elapsedHours = 0;
        nextIdNumber = FIRST_ID;
        running = null;
    }

    /**
     * Load Presets: adds the curated sample jobs (Manual, Automatic scheduled, Automatic dependency)
     * at the current hour. Ids are the next free EM-### numbers, so it never collides with jobs that
     * already exist. Presets are a bulk demo action: they are removed with Reset, not Undo, so their
     * undo records are dropped and the user's earlier undo records are kept. O(p · (V + E)).
     * @return the created jobs
     */
    public synchronized EmailJob[] loadPresets() {
        int undoBefore = undoStack.size();
        EmailJob[] loaded = PresetEmailJobs.load(this, currentHour);
        while (undoStack.size() > undoBefore) undoStack.pop();
        history.append(now(), loaded[0].getId() + "–" + loaded[loaded.length - 1].getId(), "Sample preset jobs", "PRESETS",
                "Preset jobs loaded: " + loaded.length + " sample jobs (Manual, Scheduled Time, Event Dependency)");
        return loaded;
    }

    // ------------------------------------------------------------------ queries

    /**
     * @return true if no job can change state without a user action: nothing READY/RUNNING, and
     *         every PENDING job is Manual or waits (through its chain) on a Manual job. An Automatic job's
     *         hour always comes round within 24 hours, so it counts as able to progress. O(n * depth).
     */
    public synchronized boolean isFinished() {
        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            JobStatus s = j.getStatus();
            if (s == JobStatus.READY || s == JobStatus.RUNNING) return false;
            if (s == JobStatus.PENDING && !j.isManual() && !waitsOnManualRun(j)) return false;
        }
        return true;
    }

    /** @return the job with this id, or null. O(1) average. */
    public synchronized EmailJob getJob(String id) { return table.get(id); }

    /** @return a copy of all jobs in creation order. O(n). */
    public synchronized EmailJob[] getJobs() {
        EmailJob[] out = new EmailJob[jobCount];
        System.arraycopy(allJobs, 0, out, 0, jobCount);
        return out;
    }

    /** @return clock hour 0-23. */
    public synchronized int getCurrentHour() { return currentHour; }
    /** @return simulated day, starting at 1. */
    public synchronized int getDayCount() { return dayCount; }
    /** @return hours simulated since the last reset. */
    public synchronized int getElapsedHours() { return elapsedHours; }
    /** @return absolute timeline hour (day - 1) * 24 + hour, used for Start / Finish / History. */
    public synchronized int now() { return (dayCount - 1) * EmailJob.HOURS_PER_DAY + currentHour; }
    public synchronized EmailJob getRunning() { return running; }
    public synchronized String[] getIncomingQueueIds() { return incoming.toIdArray(); }
    public synchronized String[] getHeapIds() { return readyHeap.toIdArray(); }
    public synchronized String[] getGraphNodes() { return graph.vertexIds(); }
    public synchronized String[][] getGraphEdges() { return graph.edges(); }
    /** @return job ids prerequisites-first, from a recursive DFS over the dependency graph. O(V + E). */
    public synchronized String[] getDependencyOrder() { return CycleDetector.dependencyOrder(graph); }
    /** @return waiting jobs from an in-order walk of the schedule BST (Manual first, then hour 0-23). O(n). */
    public synchronized EmailJob[] getScheduleIndex() { return hourIndex.inOrder(); }
    public synchronized int getUndoSize() { return undoStack.size(); }

    /**
     * Live element count of every DSA structure, for the DSA Guide page. O(1) each.
     * @return {hashTable, queue, heap, bst, graphVertices, graphEdges, undo, history, ganttSlots, hashBuckets}
     */
    public synchronized int[] getStructureSizes() {
        return new int[] { table.size(), incoming.size(), readyHeap.size(), hourIndex.size(), graph.vertexIds().length,
                graph.edgeCount(), undoStack.size(), history.size(), elapsedHours, table.capacity() };
    }

    /** @return history oldest-first (forward) or newest-first (backward). O(n). */
    public synchronized ExecutionHistoryList.Entry[] getHistory(boolean forward) {
        return forward ? history.forward() : history.backward();
    }

    /** @return Gantt segments for elapsed hours [0, elapsedHours); add the start time to get clock hours. O(T). */
    public synchronized GanttTimelineArray.Segment[] getGantt() { return gantt.segments(elapsedHours); }

    /** Counts jobs per status. O(n). */
    public synchronized SimulationMetrics getMetrics() {
        int pending = 0, ready = 0, completed = 0, cancelled = 0;
        for (int i = 0; i < jobCount; i++) {
            switch (allJobs[i].getStatus()) {
                case PENDING -> pending++;
                case READY -> ready++;
                case COMPLETED -> completed++;
                case CANCELLED -> cancelled++;
                default -> { }
            }
        }
        return new SimulationMetrics(currentHour, dayCount, jobCount, pending, ready, completed, cancelled);
    }

    /**
     * Execution Sequence Predictor ("Sort by Order"). Assigns every job an executionOrder rank
     * (1 = first) and an orderLabel, and returns all jobs in that order. Read-only: the live heap
     * and BST are never modified.
     * <ol>
     *   <li>RUNNING job: "NOW".</li>
     *   <li>READY jobs in exact dispatch order, from {@link EmailPriorityHeap#projectedOrder()}
     *       (a copy of the heap emptied with extractMax): "NEXT", "#2", "#3", ... A READY job with an
     *       missing recipient keeps its heap position but is labelled "No address" (it will Send Fail
     *       cancelled at dispatch, not sent).</li>
     *   <li>PENDING Automatic jobs whose prerequisite is done: a scratch {@link ScheduledTickBST} is
     *       read in-order starting from the current hour and wrapping past midnight
     *       (rangeQuery(now..23) then rangeQuery(0..now-1)), so the soonest hour comes first;
     *       an adaptive insertion sort then breaks same-hour ties by priority DESC. "Sched Hr 10".</li>
     *   <li>PENDING jobs waiting on a prerequisite: fewest unfinished ancestors first (walk of the
     *       single-parent chain in the dependency graph), then priority DESC. "After EM-101".</li>
     *   <li>PENDING Manual jobs by priority DESC: "Manual".</li>
     *   <li>COMPLETED / CANCELLED in creation order: "—".</li>
     * </ol>
     * O(n log n) heap projection + O(n·h) scratch BST + O(n·depth) chain walks + O(n + t) insertion sorts.
     */
    public synchronized EmailJob[] getProjectedExecutionOrder() {
        EmailJob[] out = new EmailJob[jobCount];
        int[] key = new int[jobCount];
        int k = 0;
        if (running != null) { running.setOrderLabel("NOW"); out[k++] = running; }

        int queuePos = 0;
        for (EmailJob j : readyHeap.projectedOrder()) {
            if (!j.hasValidRecipient()) j.setOrderLabel("No address");
            else j.setOrderLabel(queuePos++ == 0 ? "NEXT" : "#" + queuePos);
            out[k++] = j;
        }

        // scheduled PENDING jobs: scratch BST in-order, rotated to start at the current hour
        ScheduledTickBST scratch = new ScheduledTickBST();
        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            if (j.getStatus() == JobStatus.PENDING && !j.isManual() && prerequisiteDone(j)) scratch.insert(j);
        }
        int from = k;
        EmailJob[][] halves = { scratch.rangeQuery(currentHour, EmailJob.HOURS_PER_DAY - 1), scratch.rangeQuery(0, currentHour - 1) };
        for (EmailJob[] half : halves) {
            for (EmailJob j : half) {
                boolean tomorrow = !j.isDue() && j.getScheduledHour() < currentHour;
                key[k] = j.isDue() ? -1 : (j.getScheduledHour() - currentHour + EmailJob.HOURS_PER_DAY) % EmailJob.HOURS_PER_DAY;
                j.setOrderLabel(j.isDue() ? "Due now" : "Sched Hr " + j.getScheduledHour() + (tomorrow ? " (tmrw)" : ""));
                out[k++] = j;
            }
        }
        insertionSort(out, key, from, k);

        // dependency-blocked PENDING jobs: closest to unblocking first
        from = k;
        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            if (j.getStatus() != JobStatus.PENDING || j.isManual() || prerequisiteDone(j)) continue;
            EmailJob pre = prerequisite(j);
            int unfinished = 0;
            for (EmailJob p = pre; p != null && p.getStatus() != JobStatus.COMPLETED; p = prerequisite(p)) unfinished++;
            key[k] = unfinished;
            j.setOrderLabel(pre.getStatus() == JobStatus.CANCELLED ? "Blocked: " + pre.getId() + " cancelled" : "After " + pre.getId());
            out[k++] = j;
        }
        insertionSort(out, key, from, k);

        // Manual PENDING jobs by priority
        from = k;
        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            if (j.getStatus() != JobStatus.PENDING || !j.isManual()) continue;
            key[k] = 0;
            j.setOrderLabel("Manual");
            out[k++] = j;
        }
        insertionSort(out, key, from, k);

        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            if (j.getStatus().isTerminal()) { j.setOrderLabel("—"); out[k++] = j; }
        }
        for (int i = 0; i < k; i++) out[i].setExecutionOrder(i + 1);
        return out;
    }

    /**
     * Stable insertion sort of a[from..to) by key ascending, then priority descending.
     * Adaptive: O(n + inversions), so O(n) when the input is already in key order (as after the BST walk).
     */
    private static void insertionSort(EmailJob[] a, int[] key, int from, int to) {
        for (int i = from + 1; i < to; i++) {
            EmailJob x = a[i];
            int kx = key[i], j = i - 1;
            while (j >= from && (key[j] > kx || (key[j] == kx && a[j].getPriority() < x.getPriority()))) {
                a[j + 1] = a[j];
                key[j + 1] = key[j];
                j--;
            }
            a[j + 1] = x;
            key[j + 1] = kx;
        }
    }

    /** Merge-sorts a copy of the given jobs (all jobs, or search results). O(n log n). */
    public static EmailJob[] sortJobs(EmailJob[] jobs, String by, boolean ascending) {
        return EmailMergeSorter.sort(jobs, by, ascending);
    }

    /**
     * Filter by Status: linear search with a predicate (status == wanted) over the given list,
     * two passes (count, then copy) into a new exact-size array. The hash table, heap and BST
     * are never touched. "ALL" or blank returns the list unchanged. O(n) time, O(k) space.
     */
    public static EmailJob[] filterByStatus(EmailJob[] jobs, String status) {
        if (status == null || status.isBlank() || status.trim().equalsIgnoreCase("ALL")) return jobs;
        JobStatus want;
        try {
            want = JobStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("status must be ALL, PENDING, READY, RUNNING, COMPLETED or CANCELLED");
        }
        int k = 0;
        for (EmailJob j : jobs) if (j.getStatus() == want) k++;
        EmailJob[] out = new EmailJob[k];
        k = 0;
        for (EmailJob j : jobs) if (j.getStatus() == want) out[k++] = j;
        return out;
    }

    /** Search by ID: hash-table lookup (exact, then upper-cased). O(1) average. */
    public synchronized EmailJob[] searchById(String id) {
        id = trimToNull(id);
        if (id == null) throw new IllegalArgumentException("Enter a job ID");
        EmailJob j = table.get(id);
        if (j == null) j = table.get(id.toUpperCase());
        return j == null ? new EmailJob[0] : new EmailJob[] { j };
    }

    /**
     * Search by Schedule: BST range search over [from, to] (from = to = -1 finds Manual jobs),
     * plus a scan of jobs still waiting in the arrival queue. Cancelled jobs are not indexed.
     * O(h + k + q).
     */
    public synchronized EmailJob[] searchBySchedule(int from, int to) {
        if (from > to) throw new IllegalArgumentException("from must be <= to");
        EmailJob[] tree = hourIndex.rangeQuery(from, to);
        String[] q = incoming.toIdArray();
        int extra = 0;
        for (String id : q) if (inRange(table.get(id), from, to)) extra++;
        EmailJob[] out = new EmailJob[tree.length + extra];
        System.arraycopy(tree, 0, out, 0, tree.length);
        int k = tree.length;
        for (String id : q) if (inRange(table.get(id), from, to)) out[k++] = table.get(id);
        return out;
    }

    /** Search by Name: case-insensitive substring match on subject or recipient. O(n * len). */
    public synchronized EmailJob[] searchByName(String text) {
        text = trimToNull(text);
        if (text == null) throw new IllegalArgumentException("Enter a name to search");
        String needle = text.toLowerCase();
        EmailJob[] tmp = new EmailJob[jobCount];
        int k = 0;
        for (int i = 0; i < jobCount; i++) {
            EmailJob j = allJobs[i];
            if (j.getSubject().toLowerCase().contains(needle) || j.getRecipient().toLowerCase().contains(needle)) tmp[k++] = j;
        }
        EmailJob[] out = new EmailJob[k];
        System.arraycopy(tmp, 0, out, 0, k);
        return out;
    }

    /** Knapsack over not-yet-started (PENDING / READY) jobs. O(n * budget). */
    public synchronized EmailQuotaOptimizer.Result optimizeKnapsack(int budget) {
        if (budget < 0 || budget > 1000) throw new IllegalArgumentException("budget must be 0-1000");
        int n = 0;
        for (int i = 0; i < jobCount; i++) if (notStarted(allJobs[i])) n++;
        EmailJob[] pending = new EmailJob[n];
        int k = 0;
        for (int i = 0; i < jobCount; i++) if (notStarted(allJobs[i])) pending[k++] = allJobs[i];
        return EmailQuotaOptimizer.optimize(pending, budget);
    }

    // ------------------------------------------------------------------ helpers

    private EmailJob require(String id) {
        EmailJob job = id == null ? null : table.get(id);
        if (job == null) throw new NoSuchElementException("Job not found: " + id);
        return job;
    }

    private EmailJob prerequisite(EmailJob j) {
        return j.getDependsOn() == null ? null : table.get(j.getDependsOn());
    }

    private boolean prerequisiteDone(EmailJob j) {
        EmailJob pre = prerequisite(j);
        return pre == null || pre.getStatus() == JobStatus.COMPLETED;
    }

    /** Walks up the single-parent chain; acyclic, so it terminates. O(depth). */
    private boolean waitsOnManualRun(EmailJob j) {
        for (EmailJob p = prerequisite(j); p != null && p.getStatus() == JobStatus.PENDING; p = prerequisite(p)) {
            if (p.isManual()) return true;
        }
        return false;
    }

    /**
     * Checks that the prerequisite exists and is not cancelled, then runs the DFS cycle check
     * before adding edge dependsOn -> id. The graph is unchanged on failure. O(V + E).
     */
    private void linkPrerequisite(String id, String dependsOn) {
        if (dependsOn == null) return;
        if (dependsOn.equals(id)) {
            // still verified by the DFS below; this only gives a friendlier message
            if (CycleDetector.wouldCreateCycle(graph, dependsOn, id)) {
                throw new IllegalArgumentException("A job cannot require itself (" + id + " -> " + id + " would create a cycle)");
            }
        }
        EmailJob pre = table.get(dependsOn);
        if (pre == null) throw new IllegalArgumentException("Required job not found: " + dependsOn);
        if (pre.getStatus() == JobStatus.CANCELLED) throw new IllegalArgumentException("Cannot require " + dependsOn + ": it is CANCELLED");
        if (CycleDetector.wouldCreateCycle(graph, dependsOn, id)) {
            throw new IllegalArgumentException("Circular dependency blocked: " + dependsOn + " already requires " + id
                    + " (directly or indirectly), so " + id + " -> " + dependsOn + " would create a cycle");
        }
        graph.addEdge(dependsOn, id);
    }

    /** Removes the job from queue / BST / heap / core. @return true if it was in the arrival queue. O(n). */
    private boolean unindex(EmailJob job) {
        boolean inQueue = incoming.removeById(job.getId());
        if (!inQueue) hourIndex.delete(job);
        readyHeap.removeById(job.getId());
        if (running == job) running = null;
        return inQueue;
    }

    /** Puts a job back into the structures its status calls for (inverse of unindex). O(log n + h). */
    private void index(EmailJob job, boolean inQueue) {
        if (job.getStatus() == JobStatus.CANCELLED) return;
        if (inQueue) incoming.enqueue(job); else hourIndex.insert(job);
        if (job.getStatus() == JobStatus.READY) readyHeap.insert(job);
        if (job.getStatus() == JobStatus.RUNNING) running = job;
    }

    private void cancel(EmailJob j, String action, String reason) {
        unindex(j);
        j.setStatus(JobStatus.CANCELLED); // Finish stays -1: a cancelled job never completes
        log(now(), j, action, reason);
    }

    private void log(int hour, EmailJob j, String action, String message) {
        history.append(hour, j.getId(), j.getSubject(), action, message);
    }

    private static String describe(EmailJob j) {
        return "Priority " + j.getPriority() + ", " + j.getDuration() + " hrs, "
                + (j.isManual() ? "Manual" : "Automatic at hour " + j.getScheduledHour())
                + (j.getDependsOn() == null ? "" : ", requires " + j.getDependsOn());
    }

    private static boolean inRange(EmailJob j, int from, int to) {
        return j != null && j.getScheduledHour() >= from && j.getScheduledHour() <= to;
    }

    private static boolean notStarted(EmailJob j) {
        return j.getStatus() == JobStatus.PENDING || j.getStatus() == JobStatus.READY;
    }

    /** Validates the editable fields. @return the parsed category. */
    private EmailJob.Category validate(String recipient, String subject, String category, int priority,
                                       int duration, int scheduledHour) {
        if (recipient.length() > 254) throw new IllegalArgumentException("recipient must be at most 254 chars");
        if (!recipient.isEmpty() && !EmailJob.isValidEmail(recipient)) throw new IllegalArgumentException(INVALID_EMAIL);
        if (subject == null || subject.length() > 200) throw new IllegalArgumentException("subject is required (max 200 chars)");
        EmailJob.Category cat = parseCategory(category);
        if (priority < 1 || priority > 10) throw new IllegalArgumentException("priority must be 1-10");
        if (duration < 1 || duration > 100) throw new IllegalArgumentException("duration must be 1-100 hours");
        if (scheduledHour != EmailJob.MANUAL && (scheduledHour < 0 || scheduledHour >= EmailJob.HOURS_PER_DAY)) {
            throw new IllegalArgumentException("schedule hour must be a whole number 0-23 (or Manual)");
        }
        return cat;
    }

    private void appendJob(EmailJob job) {
        if (jobCount == allJobs.length) {
            EmailJob[] next = new EmailJob[allJobs.length * 2];
            System.arraycopy(allJobs, 0, next, 0, jobCount);
            allJobs = next;
        }
        allJobs[jobCount++] = job;
    }

    private void removeJob(EmailJob job) {
        for (int i = 0; i < jobCount; i++) {
            if (allJobs[i] == job) {
                System.arraycopy(allJobs, i + 1, allJobs, i, jobCount - i - 1);
                allJobs[--jobCount] = null;
                return;
            }
        }
    }

    private static EmailJob.Category parseCategory(String c) {
        if (c != null) {
            for (EmailJob.Category cat : EmailJob.Category.values()) if (cat.name().equalsIgnoreCase(c.trim())) return cat;
        }
        throw new IllegalArgumentException("category must be TRANSACTIONAL, BILLING, NEWSLETTER or FOLLOW_UP");
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }
}
