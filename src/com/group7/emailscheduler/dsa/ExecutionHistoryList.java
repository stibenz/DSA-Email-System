package com.group7.emailscheduler.dsa;

/**
 * Rubric topic: <b>Linked Lists</b> (doubly linked, head and tail pointers).
 * <p>Role: the Activity History audit log of job events (CREATED, RUN, STARTED, COMPLETED, EDITED,
 * DISABLED, DELETED, UNDO, MANUAL BYPASS RUN, PRESETS), read oldest-first (head to tail) or newest-first
 * (tail to head) without reversing a copy.
 * <p>Big-O: append O(1), traverse either direction O(n), clear O(1); space O(n).
 */
public class ExecutionHistoryList {

    /** One history event (node of the list). */
    public static final class Entry {
        private final int hour;
        private final String jobId;
        private final String subject;
        private final String action;
        private final String message;
        private Entry prev, next;

        Entry(int hour, String jobId, String subject, String action, String message) {
            this.hour = hour;
            this.jobId = jobId;
            this.subject = subject;
            this.action = action;
            this.message = message;
        }

        public int getHour() { return hour; }
        public String getJobId() { return jobId; }
        /** Subject at the time of the event (kept even if the job is later deleted). */
        public String getSubject() { return subject; }
        public String getAction() { return action; }
        public String getMessage() { return message; }
    }

    private Entry head, tail;
    private int size;

    /** Appends an event at the tail. O(1). */
    public void append(int hour, String jobId, String subject, String action, String message) {
        Entry e = new Entry(hour, jobId, subject, action, message);
        if (tail == null) {
            head = tail = e;
        } else {
            tail.next = e;
            e.prev = tail;
            tail = e;
        }
        size++;
    }

    /** @return events from oldest to newest, walking next pointers from head. O(n). */
    public Entry[] forward() {
        Entry[] out = new Entry[size];
        int k = 0;
        for (Entry e = head; e != null; e = e.next) out[k++] = e;
        return out;
    }

    /** @return events from newest to oldest, walking prev pointers from tail. O(n). */
    public Entry[] backward() {
        Entry[] out = new Entry[size];
        int k = 0;
        for (Entry e = tail; e != null; e = e.prev) out[k++] = e;
        return out;
    }

    /** @return number of events. O(1). */
    public int size() { return size; }

    /** Removes all events. O(1). */
    public void clear() {
        head = tail = null;
        size = 0;
    }
}
