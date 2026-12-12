package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Rubric topics: <b>Heaps</b> (array-backed binary max-heap), used by the <b>Greedy</b> dispatcher.
 * <p>Role: holds READY jobs. On every idle hour the single core greedily takes extractMax(), the
 * highest-priority READY job (ties: earlier scheduledHour, then smaller jobId). projectedOrder() drains a
 * copy to predict the Order column (NEXT, #2, ...). Children of i are at 2i+1 and 2i+2.
 * <p>Big-O: insert / extractMax / removeById O(log n) (removeById finds the job in O(n) first),
 * peek O(1), projectedOrder O(n log n); space O(n).
 */
public class EmailPriorityHeap {
    private EmailJob[] heap = new EmailJob[16];
    private int size;

    /**
     * @return true if a should be dispatched before b. O(1).
     */
    public static boolean higher(EmailJob a, EmailJob b) {
        if (a.getPriority() != b.getPriority()) return a.getPriority() > b.getPriority();
        if (a.getScheduledHour() != b.getScheduledHour()) return a.getScheduledHour() < b.getScheduledHour();
        return a.getId().compareTo(b.getId()) < 0;
    }

    /** Inserts a job and sifts it up. O(log n) amortized. */
    public void insert(EmailJob job) {
        if (size == heap.length) {
            EmailJob[] next = new EmailJob[heap.length * 2];
            System.arraycopy(heap, 0, next, 0, size);
            heap = next;
        }
        heap[size] = job;
        siftUp(size++);
    }

    /** Removes and returns the highest-ranked job, or null if empty. O(log n). */
    public EmailJob extractMax() {
        if (size == 0) return null;
        EmailJob top = heap[0];
        heap[0] = heap[--size];
        heap[size] = null;
        if (size > 0) siftDown(0);
        return top;
    }

    /** @return the highest-ranked job without removing it, or null. O(1). */
    public EmailJob peek() { return size == 0 ? null : heap[0]; }

    /**
     * Removes a job by id (cancel). O(n) linear find + O(log n) re-heapify.
     * @return the removed job, or null if absent
     */
    public EmailJob removeById(String id) {
        for (int i = 0; i < size; i++) {
            if (heap[i].getId().equals(id)) {
                EmailJob removed = heap[i];
                heap[i] = heap[--size];
                heap[size] = null;
                if (i < size) {
                    siftUp(i);
                    siftDown(i);
                }
                return removed;
            }
        }
        return null;
    }

    /**
     * Non-destructive dispatch preview: copies the backing array into a scratch heap and calls
     * extractMax() on the copy until it is empty, so the result is exactly the order this heap
     * would dispatch in. This heap is not modified. O(n log n) time, O(n) space.
     */
    public EmailJob[] projectedOrder() {
        EmailPriorityHeap copy = new EmailPriorityHeap();
        copy.heap = new EmailJob[Math.max(1, size)];
        System.arraycopy(heap, 0, copy.heap, 0, size);
        copy.size = size;
        EmailJob[] out = new EmailJob[size];
        for (int i = 0; i < out.length; i++) out[i] = copy.extractMax();
        return out;
    }

    /** @return true if the id is in the heap. O(n). */
    public boolean contains(String id) {
        for (int i = 0; i < size; i++) if (heap[i].getId().equals(id)) return true;
        return false;
    }

    /** @return number of jobs. O(1). */
    public int size() { return size; }

    /** @return true if empty. O(1). */
    public boolean isEmpty() { return size == 0; }

    /** Removes everything. O(n). */
    public void clear() {
        heap = new EmailJob[16];
        size = 0;
    }

    /** @return ids in raw array (level) order, for visualising the tree. O(n). */
    public String[] toIdArray() {
        String[] out = new String[size];
        for (int i = 0; i < size; i++) out[i] = heap[i].getId();
        return out;
    }

    private void siftUp(int i) {
        while (i > 0) {
            int parent = (i - 1) / 2;
            if (!higher(heap[i], heap[parent])) break;
            swap(i, parent);
            i = parent;
        }
    }

    private void siftDown(int i) {
        while (true) {
            int l = 2 * i + 1, r = l + 1, best = i;
            if (l < size && higher(heap[l], heap[best])) best = l;
            if (r < size && higher(heap[r], heap[best])) best = r;
            if (best == i) return;
            swap(i, best);
            i = best;
        }
    }

    private void swap(int a, int b) {
        EmailJob t = heap[a];
        heap[a] = heap[b];
        heap[b] = t;
    }
}
