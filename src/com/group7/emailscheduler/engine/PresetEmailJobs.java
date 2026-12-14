package com.group7.emailscheduler.engine;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Curated sample workload, loaded only when the user clicks Load Presets (never at startup or
 * on Reset). Shows all three trigger kinds:
 * <ul>
 *   <li>Automatic (Scheduled Time): hours are offsets from the hour the presets are loaded, so
 *       the demo always starts "now" (loaded at 8:00 AM they land on hours 8-12);</li>
 *   <li>Automatic (Event Dependency): the chain Billing Notice -> Payment Receipt -> Thank-you;</li>
 *   <li>Manual: the survey, which only runs when the user presses Run.</li>
 * </ul>
 * One job has no recipient address, so it deterministically Send Fails (CANCELLED) at dispatch.
 * Ids come from the engine (next free EM-###), and dependencies use the ids actually returned,
 * so loading presets after other jobs, or loading them twice, never collides or mis-links.
 */
public final class PresetEmailJobs {
    private PresetEmailJobs() { }

    /** Number of sample jobs. */
    static final int COUNT = 8;

    /** Creates the sample jobs relative to clock hour {@code start}. O(p) engine creates. */
    static EmailJob[] load(EmailSchedulerEngine e, int start) {
        EmailJob[] out = new EmailJob[COUNT];
        out[0] = e.createJob(null, "billing@acme-corp.com", "Meralco Billing Notice", "Billing", 8, 3, at(start, 0), null);
        out[1] = e.createJob(null, "billing@acme-corp.com", "Payment receipt for Meralco bill", "Billing", 7, 2, at(start, 1), out[0].getId());
        out[2] = e.createJob(null, "billing@acme-corp.com", "Thank you for your payment", "Follow Up", 4, 2, at(start, 2), out[1].getId());
        out[3] = e.createJob(null, "maria.santos@gmail.com", "Password reset code", "Transactional", 10, 1, at(start, 2), null);
        out[4] = e.createJob(null, "subscribers@lists.group7.dev", "Weekly product newsletter", "Newsletter", 2, 4, at(start, 0), null);
        out[5] = e.createJob(null, "juan.cruz@yahoo.com", "Order #5531 confirmation", "Transactional", 9, 2, at(start, 4), null);
        out[6] = e.createJob(null, "", "December promo blast", "Newsletter", 5, 2, at(start, 3), null);
        out[7] = e.createJob(null, "ana.reyes@outlook.com", "How was your order? Quick survey", "Follow Up", 3, 3, EmailJob.MANUAL, null);
        return out;
    }

    private static int at(int start, int offset) { return (start + offset) % EmailJob.HOURS_PER_DAY; }
}
