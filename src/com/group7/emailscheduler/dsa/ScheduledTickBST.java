package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Rubric topics: <b>Trees</b> (unbalanced binary search tree), <b>Searching</b>, <b>Recursion</b>.
 * <p>Role: indexes waiting jobs by schedule hour (0-23, Manual = -1). Each hour the engine does an exact
 * search for the current hour; Search by Schedule and the Order column use an in-order range walk, which
 * returns jobs already sorted by hour. Jobs sharing an hour are kept in a per-node linked list
 * (insertion order).
 * <p>Big-O: insert / search / delete O(h + k), rangeQuery O(h + k) for k results, where h is the tree
 * height: O(log n) average, O(n) worst; space O(n).
 */
public class ScheduledTickBST {

    private static final class JobNode {
        final EmailJob job;
        JobNode next;
        JobNode(EmailJob job) { this.job = job; }
    }

    private static final class TreeNode {
        int tick;
        JobNode jobs;
        int count;
        TreeNode left, right;
        TreeNode(int tick) { this.tick = tick; }
    }

    private TreeNode root;
    private int size;

    /** Inserts a job under its scheduledTick. O(h + k) where k = jobs at that tick. */
    public void insert(EmailJob job) {
        root = insert(root, job);
        size++;
    }

    private TreeNode insert(TreeNode node, EmailJob job) {
        int t = job.getScheduledHour();
        if (node == null) node = new TreeNode(t);
        if (t < node.tick) {
            node.left = insert(node.left, job);
        } else if (t > node.tick) {
            node.right = insert(node.right, job);
        } else {
            JobNode jn = new JobNode(job);
            if (node.jobs == null) {
                node.jobs = jn;
            } else {
                JobNode last = node.jobs;
                while (last.next != null) last = last.next;
                last.next = jn;
            }
            node.count++;
        }
        return node;
    }

    /**
     * Deletes a specific job (by identity). Removes the tree node when its list empties,
     * using the in-order successor. O(h + k).
     * @return true if the job was found
     */
    public boolean delete(EmailJob job) {
        TreeNode node = findNode(job.getScheduledHour());
        if (node == null) return false;
        JobNode prev = null;
        for (JobNode jn = node.jobs; jn != null; prev = jn, jn = jn.next) {
            if (jn.job == job) {
                if (prev == null) node.jobs = jn.next; else prev.next = jn.next;
                node.count--;
                size--;
                if (node.count == 0) root = deleteNode(root, node.tick);
                return true;
            }
        }
        return false;
    }

    private TreeNode deleteNode(TreeNode node, int tick) {
        if (node == null) return null;
        if (tick < node.tick) {
            node.left = deleteNode(node.left, tick);
        } else if (tick > node.tick) {
            node.right = deleteNode(node.right, tick);
        } else {
            if (node.left == null) return node.right;
            if (node.right == null) return node.left;
            TreeNode succ = node.right;
            while (succ.left != null) succ = succ.left;
            node.tick = succ.tick;
            node.jobs = succ.jobs;
            node.count = succ.count;
            node.right = deleteNode(node.right, succ.tick);
        }
        return node;
    }

    private TreeNode findNode(int tick) {
        TreeNode n = root;
        while (n != null && n.tick != tick) n = tick < n.tick ? n.left : n.right;
        return n;
    }

    /** @return jobs scheduled exactly at {@code tick}. O(h + k). */
    public EmailJob[] search(int tick) {
        TreeNode n = findNode(tick);
        if (n == null) return new EmailJob[0];
        EmailJob[] out = new EmailJob[n.count];
        int k = 0;
        for (JobNode jn = n.jobs; jn != null; jn = jn.next) out[k++] = jn.job;
        return out;
    }

    /**
     * @return jobs with lo &lt;= scheduledTick &lt;= hi in ascending tick order, via pruned
     *         in-order recursion. O(h + k) where k = matches.
     */
    public EmailJob[] rangeQuery(int lo, int hi) {
        int[] count = { 0 };
        countRange(root, lo, hi, count);
        EmailJob[] out = new EmailJob[count[0]];
        int[] idx = { 0 };
        collectRange(root, lo, hi, out, idx);
        return out;
    }

    private void countRange(TreeNode n, int lo, int hi, int[] count) {
        if (n == null) return;
        if (lo < n.tick) countRange(n.left, lo, hi, count);
        if (lo <= n.tick && n.tick <= hi) count[0] += n.count;
        if (hi > n.tick) countRange(n.right, lo, hi, count);
    }

    private void collectRange(TreeNode n, int lo, int hi, EmailJob[] out, int[] idx) {
        if (n == null) return;
        if (lo < n.tick) collectRange(n.left, lo, hi, out, idx);
        if (lo <= n.tick && n.tick <= hi) {
            for (JobNode jn = n.jobs; jn != null; jn = jn.next) out[idx[0]++] = jn.job;
        }
        if (hi > n.tick) collectRange(n.right, lo, hi, out, idx);
    }

    /** @return every job in ascending tick order. O(n). */
    public EmailJob[] inOrder() { return rangeQuery(Integer.MIN_VALUE, Integer.MAX_VALUE); }

    /** @return number of jobs stored. O(1). */
    public int size() { return size; }

    /** @return tree height (0 when empty). O(n). */
    public int height() { return height(root); }

    private int height(TreeNode n) { return n == null ? 0 : 1 + Math.max(height(n.left), height(n.right)); }

    /** Removes everything. O(1). */
    public void clear() {
        root = null;
        size = 0;
    }
}
