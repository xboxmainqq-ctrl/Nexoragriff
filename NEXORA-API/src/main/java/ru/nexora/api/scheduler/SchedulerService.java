package ru.nexora.api.scheduler;

import ru.nexora.api.service.NexoraService;

/**
 * Platform-neutral scheduling contract.
 *
 * Delays and periods are measured in server ticks (normally 20 ticks per
 * second). Sync tasks run on the server thread. Async tasks must not access
 * Nukkit world, entity, inventory or player state unless the implementation
 * explicitly documents that operation as thread-safe.
 */
public interface SchedulerService extends NexoraService {

    ScheduledTask runSync(Runnable task);

    ScheduledTask runLaterSync(Runnable task, long delayTicks);

    ScheduledTask runRepeatingSync(Runnable task, long delayTicks, long periodTicks);

    ScheduledTask runAsync(Runnable task);

    ScheduledTask runLaterAsync(Runnable task, long delayTicks);

    ScheduledTask runRepeatingAsync(Runnable task, long delayTicks, long periodTicks);
}
