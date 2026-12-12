package com.group7.emailscheduler.model;

/**
 * Immutable snapshot of the dashboard summary counts.
 *
 * @param currentHour clock hour 0-23
 * @param dayCount    simulated day (1, 2, ...)
 * @param totalJobs   jobs known to the engine
 * @param pending     PENDING count
 * @param ready       READY count
 * @param completed   COMPLETED count
 * @param cancelled   CANCELLED count
 */
public record SimulationMetrics(int currentHour, int dayCount, int totalJobs, int pending, int ready, int completed, int cancelled) {
}
