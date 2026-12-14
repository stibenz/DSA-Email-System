package com.group7.emailscheduler.model;

import java.util.regex.Pattern;

/**
 * One email dispatch job. All fields are mutated only by the engine (Edit changes the
 * descriptive fields; the simulation changes status / remaining / start / finish hours).
 * Time is whole simulated hours: scheduledHour is a clock hour 0-23 (or MANUAL); startHour and
 * finishHour are absolute timeline hours ((day - 1) * 24 + hour), so Finish - Start == Duration.
 */
public class EmailJob {

    /** Business category of the email. The UI shows {@link #label()}, never the raw enum name. */
    public enum Category {
        TRANSACTIONAL("Transactional"), BILLING("Billing"), NEWSLETTER("Newsletter"), FOLLOW_UP("Follow Up");

        private final String label;

        Category(String label) { this.label = label; }

        /** @return the display label: words separated by spaces, no underscores ("Follow Up"). */
        public String label() { return label; }
    }

    /** scheduledHour value meaning "Manual": the job only becomes READY when the user presses Run. */
    public static final int MANUAL = -1;
    /** Hours per simulated day; Automatic jobs are scheduled at a clock hour 0-23. */
    public static final int HOURS_PER_DAY = 24;
    /** Address shape johndoe@example.com: local part, '@', domain, '.', a top-level domain of 2+ letters, no spaces. */
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final String id;
    private String recipient;
    private String subject;
    private Category category;
    private int priority;
    private int duration;
    private int scheduledHour;
    private String dependsOn;

    private JobStatus status = JobStatus.PENDING;
    private int remainingHours;
    private int startHour = -1;
    private int finishHour = -1;
    /** True once the clock has reached scheduledHour; a due job waits only for its prerequisite. */
    private boolean due;
    /** Derived display data, recomputed by EmailSchedulerEngine.getProjectedExecutionOrder(). */
    private int executionOrder;
    private String orderLabel = "";

    /** Creates a PENDING job. Validation is done by the engine. O(1). */
    public EmailJob(String id, String recipient, String subject, Category category,
                    int priority, int duration, int scheduledHour, String dependsOn) {
        this.id = id;
        this.recipient = recipient;
        this.subject = subject;
        this.category = category;
        this.priority = priority;
        this.duration = duration;
        this.scheduledHour = scheduledHour;
        this.dependsOn = dependsOn;
        this.remainingHours = duration;
    }

    public String getId() { return id; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public Category getCategory() { return category; }
    public int getPriority() { return priority; }
    public int getDuration() { return duration; }
    public int getScheduledHour() { return scheduledHour; }
    public boolean isManual() { return scheduledHour == MANUAL; }
    public String getDependsOn() { return dependsOn; }
    public JobStatus getStatus() { return status; }
    public int getRemainingHours() { return remainingHours; }
    public int getStartHour() { return startHour; }
    public int getFinishHour() { return finishHour; }
    public boolean isDue() { return due; }
    public int getExecutionOrder() { return executionOrder; }
    public String getOrderLabel() { return orderLabel; }

    public void setStatus(JobStatus status) { this.status = status; }
    public void setRemainingHours(int remainingHours) { this.remainingHours = remainingHours; }
    public void setStartHour(int startHour) { this.startHour = startHour; }
    public void setFinishHour(int finishHour) { this.finishHour = finishHour; }
    public void setDue(boolean due) { this.due = due; }
    public void setExecutionOrder(int executionOrder) { this.executionOrder = executionOrder; }
    public void setOrderLabel(String orderLabel) { this.orderLabel = orderLabel; }

    /** Overwrites every editable field (used by Edit and by Undo of an edit). O(1). */
    public void setDetails(String recipient, String subject, Category category, int priority,
                           int duration, int scheduledHour, String dependsOn) {
        this.recipient = recipient;
        this.subject = subject;
        this.category = category;
        this.priority = priority;
        this.duration = duration;
        this.scheduledHour = scheduledHour;
        this.dependsOn = dependsOn;
    }

    /** @return true if {@code email} has the johndoe@example.com shape (null and "" are not valid). O(len). */
    public static boolean isValidEmail(String email) {
        return email != null && EMAIL.matcher(email).matches();
    }

    /** @return true if an address was entered ("" means none: the job will Send Fail at dispatch). */
    public boolean hasRecipient() { return !recipient.isEmpty(); }

    /** Delivery rule: the job can be sent only to a well-formed address. O(len). */
    public boolean hasValidRecipient() { return isValidEmail(recipient); }

    @Override
    public String toString() {
        return id + "(p" + priority + ",h" + scheduledHour + "," + status + ")";
    }
}
