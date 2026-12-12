package com.group7.emailscheduler.model;

/**
 * Lifecycle states of an {@link EmailJob}.
 *
 * <pre>
 * PENDING -> READY -> RUNNING -> COMPLETED
 *   (PENDING = waiting for its scheduled hour, a manual Run, or its prerequisite)
 * any non-terminal -> CANCELLED (Disable, Send Fail: no recipient at dispatch, or prerequisite cancelled)
 * </pre>
 * The declaration order is the "natural" status order used by the merge sort.
 */
public enum JobStatus {
    PENDING, READY, RUNNING, COMPLETED, CANCELLED;

    /** @return true if the job will never change state again. O(1). */
    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
