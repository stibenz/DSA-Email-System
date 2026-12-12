package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Rubric topics: <b>Queues</b> (FIFO) on a circular <b>Array</b> that doubles when full.
 * <p>Role: intake buffer. Newly created jobs wait here in arrival order and are drained into the
 * schedule BST at the start of the next hour, so jobs are indexed in the order they were submitted.
 * <p>Big-O: enqueue / dequeue O(1) (amortised with doubling), no element shifting; space O(n).
 */
public class IncomingEmailQueue {
    private EmailJob[] data;
    private final int initialCapacity;
    private int head;
    private int size;

    /** Creates a queue with the default capacity (8). O(1). */
    public IncomingEmailQueue() { this(8); }

    /** Creates a queue with the given initial capacity (min 1). O(capacity). */
    public IncomingEmailQueue(int capacity) {
        initialCapacity = Math.max(1, capacity);
        data = new EmailJob[initialCapacity];
    }

    /** Adds a job at the tail. O(1) amortized, O(n) when resizing. */
    public void enqueue(EmailJob job) {
        if (size == data.length) resize(data.length * 2);
        data[(head + size) % data.length] = job;
        size++;
    }

    /** Removes and returns the head job, or null if empty. O(1). */
    public EmailJob dequeue() {
        if (size == 0) return null;
        EmailJob job = data[head];
        data[head] = null;
        head = (head + 1) % data.length;
        size--;
        return job;
    }

    /** Returns the head job without removing it, or null. O(1). */
    public EmailJob peek() { return size == 0 ? null : data[head]; }

    /**
     * Removes the job with the given id (used by cancel and undo), preserving FIFO order
     * of the rest. O(n).
     * @return true if found
     */
    public boolean removeById(String id) {
        for (int i = 0; i < size; i++) {
            if (data[(head + i) % data.length].getId().equals(id)) {
                for (int j = i; j < size - 1; j++) {
                    data[(head + j) % data.length] = data[(head + j + 1) % data.length];
                }
                data[(head + size - 1) % data.length] = null;
                size--;
                return true;
            }
        }
        return false;
    }

    /** @return true if a job with this id is waiting. O(n). */
    public boolean contains(String id) {
        for (int i = 0; i < size; i++) if (data[(head + i) % data.length].getId().equals(id)) return true;
        return false;
    }

    /** @return number of queued jobs. O(1). */
    public int size() { return size; }

    /** @return true if empty. O(1). */
    public boolean isEmpty() { return size == 0; }

    /** @return current array capacity (for tests). O(1). */
    public int capacity() { return data.length; }

    /** Removes everything. O(capacity). */
    public void clear() {
        data = new EmailJob[initialCapacity];
        head = 0;
        size = 0;
    }

    /** @return job ids in FIFO order. O(n) time and space. */
    public String[] toIdArray() {
        String[] out = new String[size];
        for (int i = 0; i < size; i++) out[i] = data[(head + i) % data.length].getId();
        return out;
    }

    /** Copies elements in FIFO order into a new array of the given capacity. O(n). */
    private void resize(int newCapacity) {
        EmailJob[] next = new EmailJob[newCapacity];
        for (int i = 0; i < size; i++) next[i] = data[(head + i) % data.length];
        data = next;
        head = 0;
    }
}
