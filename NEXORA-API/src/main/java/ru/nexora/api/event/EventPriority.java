package ru.nexora.api.event;

/** Execution order for NEXORA event listeners. */
public enum EventPriority {
    LOWEST,
    LOW,
    NORMAL,
    HIGH,
    HIGHEST,
    MONITOR
}
