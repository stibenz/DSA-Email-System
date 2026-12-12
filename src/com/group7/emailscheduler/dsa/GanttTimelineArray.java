package com.group7.emailscheduler.dsa;

/**
 * Rubric topic: <b>Arrays</b> (fixed-capacity, direct index by hour).
 * <p>Role: the Gantt Chart. Slot t holds the id of the job that ran during simulated hour t, or null when
 * the core was idle. Consecutive equal slots are merged into segments for drawing.
 * <p>Big-O: record O(1), segments O(T); space O(MAX_TICKS).
 */
public class GanttTimelineArray {
    /** Hard cap on simulated ticks. */
    public static final int MAX_TICKS = 500;

    /**
     * A maximal run of consecutive ticks with the same occupant.
     * @param jobId job id, or null for IDLE
     * @param start first tick (inclusive)
     * @param end   last tick + 1 (exclusive)
     */
    public record Segment(String jobId, int start, int end) { }

    private String[] slots = new String[MAX_TICKS];

    /**
     * Records the occupant of a tick. O(1).
     * @throws IndexOutOfBoundsException if tick is outside [0, MAX_TICKS)
     */
    public void record(int tick, String jobId) {
        if (tick < 0 || tick >= MAX_TICKS) throw new IndexOutOfBoundsException("tick " + tick);
        slots[tick] = jobId;
    }

    /** @return the job that ran at {@code tick}, or null for IDLE. O(1). */
    public String get(int tick) { return slots[tick]; }

    /**
     * Compresses ticks [0, upToTick) into segments. O(upToTick) time and space.
     */
    public Segment[] segments(int upToTick) {
        int limit = Math.min(upToTick, MAX_TICKS);
        int count = 0;
        for (int t = 0; t < limit; t++) if (t == 0 || !same(slots[t], slots[t - 1])) count++;
        Segment[] out = new Segment[count];
        int k = 0, start = 0;
        for (int t = 1; t <= limit; t++) {
            if (t == limit || !same(slots[t], slots[t - 1])) {
                out[k++] = new Segment(slots[start], start, t);
                start = t;
            }
        }
        return out;
    }

    private static boolean same(String a, String b) { return a == null ? b == null : a.equals(b); }

    /** Marks every slot IDLE. O(MAX_TICKS). */
    public void clear() { slots = new String[MAX_TICKS]; }
}
