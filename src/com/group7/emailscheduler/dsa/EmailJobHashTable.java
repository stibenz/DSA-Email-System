package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Rubric topics: <b>Hashing</b>, <b>Searching</b> (separate chaining with <b>Linked Lists</b>).
 * <p>Role: the master index jobId -&gt; EmailJob. Every Run / Disable / Edit / Delete, Search by ID and
 * dependency lookup goes through it. Doubles and rehashes when the load factor would exceed 0.75;
 * duplicate ids are rejected.
 * <p>Big-O: put / get / remove O(1) average, O(n) worst case; rehash O(n); space O(n + capacity).
 */
public class EmailJobHashTable {
    private static final double MAX_LOAD = 0.75;

    private static final class Node {
        final String key;
        final EmailJob value;
        Node next;
        Node(String key, EmailJob value, Node next) { this.key = key; this.value = value; this.next = next; }
    }

    private Node[] buckets;
    private final int initialCapacity; // Reset returns to this, so a reset table matches a fresh one
    private int size;

    /** Creates a table with 16 buckets. O(1). */
    public EmailJobHashTable() { this(16); }

    /** Creates a table with the given bucket count (min 1). O(capacity). */
    public EmailJobHashTable(int capacity) {
        initialCapacity = Math.max(1, capacity);
        buckets = new Node[initialCapacity];
    }

    private int indexFor(String key, int capacity) {
        return (key.hashCode() & 0x7fffffff) % capacity;
    }

    /**
     * Inserts a new mapping. O(1) average, O(n) worst case or when rehashing.
     * @return false if the id already exists (nothing is changed)
     */
    public boolean put(String key, EmailJob value) {
        if (containsKey(key)) return false;
        if (size + 1 > MAX_LOAD * buckets.length) rehash();
        int i = indexFor(key, buckets.length);
        buckets[i] = new Node(key, value, buckets[i]);
        size++;
        return true;
    }

    /** @return the job for this id, or null. O(1) average. */
    public EmailJob get(String key) {
        for (Node n = buckets[indexFor(key, buckets.length)]; n != null; n = n.next) {
            if (n.key.equals(key)) return n.value;
        }
        return null;
    }

    /** @return true if the id is present. O(1) average. */
    public boolean containsKey(String key) { return get(key) != null; }

    /**
     * Removes a mapping. O(1) average.
     * @return the removed job, or null
     */
    public EmailJob remove(String key) {
        int i = indexFor(key, buckets.length);
        Node prev = null;
        for (Node n = buckets[i]; n != null; prev = n, n = n.next) {
            if (n.key.equals(key)) {
                if (prev == null) buckets[i] = n.next; else prev.next = n.next;
                size--;
                return n.value;
            }
        }
        return null;
    }

    /** @return number of entries. O(1). */
    public int size() { return size; }

    /** @return current bucket count (for tests). O(1). */
    public int capacity() { return buckets.length; }

    /** Removes everything and shrinks back to the initial bucket count. O(initial capacity). */
    public void clear() {
        buckets = new Node[initialCapacity];
        size = 0;
    }

    /** @return all stored jobs in bucket order. O(n + capacity). */
    public EmailJob[] values() {
        EmailJob[] out = new EmailJob[size];
        int k = 0;
        for (Node head : buckets) for (Node n = head; n != null; n = n.next) out[k++] = n.value;
        return out;
    }

    /** Doubles the bucket array and reinserts every node. O(n + capacity). */
    private void rehash() {
        Node[] old = buckets;
        buckets = new Node[old.length * 2];
        for (Node head : old) {
            Node n = head;
            while (n != null) {
                Node next = n.next;
                int i = indexFor(n.key, buckets.length);
                n.next = buckets[i];
                buckets[i] = n;
                n = next;
            }
        }
    }
}
