package ru.nexora.api.event;

/** Receives an event posted to the NEXORA event bus. */
@FunctionalInterface
public interface EventListener<T> {
    void onEvent(T event);
}
