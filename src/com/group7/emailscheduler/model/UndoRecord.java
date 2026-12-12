package com.group7.emailscheduler.model;

/**
 * Snapshot of one reversible mutation, stored on the UndoActionStack.
 * CREATE is undone by removing the job; RUN / DISABLE / EDIT / DELETE by writing the saved
 * snapshot back into the job and re-indexing it in every structure.
 */
public final class UndoRecord {

    /** Kind of mutation recorded. */
    public enum Type { CREATE, RUN, DISABLE, EDIT, DELETE }

    private final Type type;
    private final EmailJob job;
    private final boolean wasInIncomingQueue;
    private final JobStatus prevStatus;
    private final int prevRemaining, prevStart, prevFinish;
    private final String prevRecipient, prevSubject, prevDependsOn;
    private final EmailJob.Category prevCategory;
    private final int prevPriority, prevDuration, prevScheduledHour;
    private final boolean prevDue;

    /** Captures every mutable field of the job. O(1). */
    public UndoRecord(Type type, EmailJob job, boolean wasInIncomingQueue) {
        this.type = type;
        this.job = job;
        this.wasInIncomingQueue = wasInIncomingQueue;
        this.prevStatus = job.getStatus();
        this.prevRemaining = job.getRemainingHours();
        this.prevStart = job.getStartHour();
        this.prevFinish = job.getFinishHour();
        this.prevRecipient = job.getRecipient();
        this.prevSubject = job.getSubject();
        this.prevCategory = job.getCategory();
        this.prevPriority = job.getPriority();
        this.prevDuration = job.getDuration();
        this.prevScheduledHour = job.getScheduledHour();
        this.prevDependsOn = job.getDependsOn();
        this.prevDue = job.isDue();
    }

    public Type getType() { return type; }
    public EmailJob getJob() { return job; }
    public boolean wasInIncomingQueue() { return wasInIncomingQueue; }

    /** Writes the snapshot back into the job. O(1). */
    public void restore() {
        job.setDetails(prevRecipient, prevSubject, prevCategory, prevPriority, prevDuration, prevScheduledHour, prevDependsOn);
        job.setStatus(prevStatus);
        job.setRemainingHours(prevRemaining);
        job.setStartHour(prevStart);
        job.setFinishHour(prevFinish);
        job.setDue(prevDue);
    }
}
