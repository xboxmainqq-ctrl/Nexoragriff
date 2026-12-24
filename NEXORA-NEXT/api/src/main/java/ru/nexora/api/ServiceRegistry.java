package ru.nexora.api;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe registry for platform services.
 *
 * Services are registered once during bootstrap and are read by modules.
 * Replacing a service silently is intentionally forbidden.
 */
public final class ServiceRegistry {
    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

    public <T> void register(Class<T> type, T service) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(service, "service");

        if (!type.isInstance(service)) {
            throw new IllegalArgumentException(
                "Service " + service.getClass().getName()
                    + " does not implement " + type.getName()
            );
        }

        Object previous = services.putIfAbsent(type, service);
        if (previous != null) {
            throw new IllegalStateException(
                "Service already registered: " + type.getName()
            );
        }
    }

    public <T> Optional<T> find(Class<T> type) {
        Objects.requireNonNull(type, "type");
        Object service = services.get(type);
        return service == null ? Optional.empty() : Optional.of(type.cast(service));
    }

    public <T> T require(Class<T> type) {
        return find(type).orElseThrow(() ->
            new IllegalStateException("Required service is not registered: " + type.getName())
        );
    }

    public boolean isRegistered(Class<?> type) {
        return services.containsKey(Objects.requireNonNull(type, "type"));
    }

    public int size() {
        return services.size();
    }

    public void clear() {
        services.clear();
    }
}
