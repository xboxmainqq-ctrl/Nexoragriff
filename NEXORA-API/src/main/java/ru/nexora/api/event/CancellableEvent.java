package ru.nexora.api.event;

/** Implement this interface when an event can be cancelled by listeners. */
public interface CancellableEvent {
    boolean isCancelled();
    void setCancelled(boolean cancelled);
}
