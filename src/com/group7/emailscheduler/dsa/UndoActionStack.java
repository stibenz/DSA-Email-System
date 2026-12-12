package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.UndoRecord;

/**
 * Rubric topic: <b>Stacks</b> (LIFO, singly <b>Linked List</b> with push/pop at the head).
 * <p>Role: Undo. Every Create / Run / Disable / Edit / Delete pushes an {@link UndoRecord} snapshot;
 * Undo pops the newest one first, which is exactly LIFO. Cleared at each hour step.
 * <p>Big-O: push / pop / peek O(1); space O(n).
 */
public class UndoActionStack {
    private static final class Node {
        final UndoRecord record;
        final Node next;
        Node(UndoRecord record, Node next) { this.record = record; this.next = next; }
    }

    private Node top;
    private int size;

    /** Pushes a record. O(1). */
    public void push(UndoRecord record) {
        top = new Node(record, top);
        size++;
    }

    /** Pops the most recent record, or null if empty. O(1). */
    public UndoRecord pop() {
        if (top == null) return null;
        UndoRecord r = top.record;
        top = top.next;
        size--;
        return r;
    }

    /** @return the most recent record without removing it, or null. O(1). */
    public UndoRecord peek() { return top == null ? null : top.record; }

    /** @return number of records. O(1). */
    public int size() { return size; }

    /** @return true if empty. O(1). */
    public boolean isEmpty() { return top == null; }

    /** Removes all records. O(1). */
    public void clear() {
        top = null;
        size = 0;
    }
}
