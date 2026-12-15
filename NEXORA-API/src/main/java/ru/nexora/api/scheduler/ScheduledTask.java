package ru.nexora.api.scheduler;

/**
 * Handle for a task submitted through {@link SchedulerService}.
 */
public interface ScheduledTask {

    /** Unique task identifier within the scheduler implementation. */
    int getTaskId();

    /** Whether this task has been cancelled or has completed. */
    boolean isCancelled();

    /** Cancels this task. Repeated calls must be safe. */
    void cancel();
}
