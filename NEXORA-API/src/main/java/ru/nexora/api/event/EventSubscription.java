package ru.nexora.api.event;

/** Handle used to unregister a previously registered event listener. */
public interface EventSubscription extends AutoCloseable {
    boolean isActive();

    @Override
    void close();
}
