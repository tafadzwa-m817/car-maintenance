package zw.co.clins.entity;

/**
 * Lifecycle of a maintenance job.
 * REQUESTED  -> created by a customer, awaiting triage
 * ASSIGNED   -> a manager assigned a mechanic
 * IN_PROGRESS-> mechanic is working on it
 * COMPLETED  -> work finished
 * CANCELLED  -> request withdrawn / rejected
 */
public enum JobStatus {
    REQUESTED,
    ASSIGNED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED
}
