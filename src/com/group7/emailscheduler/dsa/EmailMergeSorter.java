package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Rubric topics: <b>Sorting</b>, <b>Recursion</b> (top-down merge sort).
 * <p>Role: the Job Dashboard's "Sort by" for Job ID, Priority, Schedule Hour, Duration, Recipient, Status
 * and Execution Order. Stable, so ties keep creation order. Always sorts a copy, so the caller's array
 * (and the heap) are never mutated.
 * <p>Big-O: O(n log n) time in every case, O(n) extra space, O(log n) recursion depth.
 */
public final class EmailMergeSorter {

    private EmailMergeSorter() { }

    /**
     * Returns a sorted copy.
     * @param jobs      source array (unchanged)
     * @param by        order | priority | duration | recipient | status | schedule | id
     * @param ascending false for descending; equal keys keep their original order either way
     * @throws IllegalArgumentException for an unknown key
     */
    public static EmailJob[] sort(EmailJob[] jobs, String by, boolean ascending) {
        if (!isValidKey(by)) throw new IllegalArgumentException("Unknown sort key: " + by
                + " (use order, priority, duration, recipient, status, schedule or id)");
        EmailJob[] a = new EmailJob[jobs.length];
        System.arraycopy(jobs, 0, a, 0, jobs.length);
        EmailJob[] buf = new EmailJob[a.length];
        mergeSort(a, buf, 0, a.length - 1, by, ascending ? 1 : -1);
        return a;
    }

    /** @return true if {@code by} is a supported key. O(1). */
    public static boolean isValidKey(String by) {
        return by != null && switch (by) {
            case "priority", "duration", "recipient", "status", "schedule", "id", "order" -> true;
            default -> false;
        };
    }

    private static void mergeSort(EmailJob[] a, EmailJob[] buf, int lo, int hi, String by, int sign) {
        if (lo >= hi) return;
        int mid = (lo + hi) >>> 1;
        mergeSort(a, buf, lo, mid, by, sign);
        mergeSort(a, buf, mid + 1, hi, by, sign);
        merge(a, buf, lo, mid, hi, by, sign);
    }

    private static void merge(EmailJob[] a, EmailJob[] buf, int lo, int mid, int hi, String by, int sign) {
        for (int k = lo; k <= hi; k++) buf[k] = a[k];
        int i = lo, j = mid + 1;
        for (int k = lo; k <= hi; k++) {
            if (i > mid) a[k] = buf[j++];
            else if (j > hi) a[k] = buf[i++];
            // take from the right only if strictly smaller: this is what keeps the sort stable
            else if (sign * compare(buf[j], buf[i], by) < 0) a[k] = buf[j++];
            else a[k] = buf[i++];
        }
    }

    private static int compare(EmailJob x, EmailJob y, String by) {
        return switch (by) {
            case "priority" -> Integer.compare(x.getPriority(), y.getPriority());
            case "duration" -> Integer.compare(x.getDuration(), y.getDuration());
            case "recipient" -> x.getRecipient().compareToIgnoreCase(y.getRecipient());
            case "status" -> Integer.compare(x.getStatus().ordinal(), y.getStatus().ordinal());
            case "schedule" -> Integer.compare(x.getScheduledHour(), y.getScheduledHour());
            case "order" -> Integer.compare(x.getExecutionOrder(), y.getExecutionOrder());
            default -> x.getId().compareTo(y.getId());
        };
    }
}
