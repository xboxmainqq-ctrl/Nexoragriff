package ru.nexora.api.event;

import cn.nukkit.utils.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Synchronous, thread-safe event dispatcher for communication between NEXORA plugins.
 *
 * Events are dispatched on the thread that calls post(). Listeners are matched by
 * the exact event class. The bus does not automatically move work to Nukkit's
 * main thread; callers must schedule Bukkit/Nukkit world operations appropriately.
 */
public final class NEXORAEventBus {

    private final Logger logger;
    private final Map<Class<?>, CopyOnWriteArrayList<RegisteredListener<?>>> listeners =
            new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public NEXORAEventBus(Logger logger) {
        if (logger == null) {
            throw new IllegalArgumentException("Logger must not be null");
        }
        this.logger = logger;
    }

    public <T> EventSubscription subscribe(
            Class<T> eventType,
            EventListener<? super T> listener
    ) {
        return subscribe(eventType, EventPriority.NORMAL, false, listener);
    }

    public <T> EventSubscription subscribe(
            Class<T> eventType,
            EventPriority priority,
            boolean ignoreCancelled,
            EventListener<? super T> listener
    ) {
        if (eventType == null || listener == null || priority == null) {
            throw new IllegalArgumentException("Event type, priority and listener must not be null");
        }

        RegisteredListener<T> registered = new RegisteredListener<>(
                eventType, priority, ignoreCancelled, sequence.getAndIncrement(), listener
        );

        CopyOnWriteArrayList<RegisteredListener<?>> eventListeners =
                listeners.computeIfAbsent(eventType, ignored -> new CopyOnWriteArrayList<>());
        eventListeners.add(registered);
        eventListeners.sort(Comparator
                .comparing((RegisteredListener<?> item) -> item.priority)
                .thenComparingLong(item -> item.sequence));

        return registered;
    }

    /**
     * Dispatches an event synchronously and returns the same event instance.
     */
    public <T> T post(T event) {
        if (event == null) {
            throw new IllegalArgumentException("Event must not be null");
        }

        CopyOnWriteArrayList<RegisteredListener<?>> eventListeners =
                listeners.get(event.getClass());
        if (eventListeners == null || eventListeners.isEmpty()) {
            return event;
        }

        for (RegisteredListener<?> registered : eventListeners) {
            if (!registered.active.get()) {
                continue;
            }
            if (registered.ignoreCancelled
                    && event instanceof CancellableEvent cancellable
                    && cancellable.isCancelled()) {
                continue;
            }

            try {
                dispatch(registered, event);
            } catch (RuntimeException exception) {
                logger.error("NEXORA event listener failed for " + event.getClass().getName(), exception);
            }
        }
        return event;
    }

    public int getListenerCount(Class<?> eventType) {
        if (eventType == null) {
            return 0;
        }
        CopyOnWriteArrayList<RegisteredListener<?>> eventListeners = listeners.get(eventType);
        if (eventListeners == null) {
            return 0;
        }
        int count = 0;
        for (RegisteredListener<?> listener : eventListeners) {
            if (listener.active.get()) {
                count++;
            }
        }
        return count;
    }

    public void unregisterAll() {
        for (CopyOnWriteArrayList<RegisteredListener<?>> eventListeners : listeners.values()) {
            for (RegisteredListener<?> listener : eventListeners) {
                listener.close();
            }
        }
        listeners.clear();
    }

    @SuppressWarnings("unchecked")
    private <T> void dispatch(RegisteredListener<?> registered, Object event) {
        RegisteredListener<T> typed = (RegisteredListener<T>) registered;
        typed.listener.onEvent((T) event);
    }

    private final class RegisteredListener<T> implements EventSubscription {
        private final Class<T> eventType;
        private final EventPriority priority;
        private final boolean ignoreCancelled;
        private final long sequence;
        private final EventListener<? super T> listener;
        private final AtomicBoolean active = new AtomicBoolean(true);

        private RegisteredListener(
                Class<T> eventType,
                EventPriority priority,
                boolean ignoreCancelled,
                long sequence,
                EventListener<? super T> listener
        ) {
            this.eventType = eventType;
            this.priority = priority;
            this.ignoreCancelled = ignoreCancelled;
            this.sequence = sequence;
            this.listener = listener;
        }

        @Override
        public boolean isActive() {
            return active.get();
        }

        @Override
        public void close() {
            if (!active.compareAndSet(true, false)) {
                return;
            }
            CopyOnWriteArrayList<RegisteredListener<?>> eventListeners = listeners.get(eventType);
            if (eventListeners != null) {
                eventListeners.remove(this);
                if (eventListeners.isEmpty()) {
                    listeners.remove(eventType, eventListeners);
                }
            }
        }
    }
}
