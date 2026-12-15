package ru.nexora.api.service;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe registry for services shared between NEXORA plugins.
 *
 * Services are registered by their public interface, not by implementation
 * class. Example: register(EconomyService.class, economyImplementation).
 */
public final class ServiceManager {

    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

    /**
     * Registers a service under its API type.
     *
     * @return false when a service is already registered for this type
     */
    public <T> boolean register(Class<T> serviceType, T implementation) {
        validate(serviceType, implementation);

        if (!serviceType.isInstance(implementation)) {
            throw new IllegalArgumentException(
                    implementation.getClass().getName() + " does not implement " + serviceType.getName()
            );
        }

        return services.putIfAbsent(serviceType, implementation) == null;
    }

    /**
     * Replaces the service registered under the given API type.
     *
     * @return the previous implementation, or null when none existed
     */
    public <T> T replace(Class<T> serviceType, T implementation) {
        validate(serviceType, implementation);

        if (!serviceType.isInstance(implementation)) {
            throw new IllegalArgumentException(
                    implementation.getClass().getName() + " does not implement " + serviceType.getName()
            );
        }

        Object previous = services.put(serviceType, implementation);
        return previous == null ? null : serviceType.cast(previous);
    }

    public <T> Optional<T> get(Class<T> serviceType) {
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type must not be null");
        }

        Object service = services.get(serviceType);
        return Optional.ofNullable(serviceType.cast(service));
    }

    public <T> T require(Class<T> serviceType) {
        return get(serviceType).orElseThrow(() ->
                new IllegalStateException("Service is not registered: " + serviceType.getName())
        );
    }

    public boolean unregister(Class<?> serviceType) {
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type must not be null");
        }
        return services.remove(serviceType) != null;
    }

    public boolean isRegistered(Class<?> serviceType) {
        return serviceType != null && services.containsKey(serviceType);
    }

    public Collection<Class<?>> getRegisteredTypes() {
        return Collections.unmodifiableSet(services.keySet());
    }

    public int size() {
        return services.size();
    }

    public void clear() {
        services.clear();
    }

    private <T> void validate(Class<T> serviceType, T implementation) {
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type must not be null");
        }
        if (implementation == null) {
            throw new IllegalArgumentException("Service implementation must not be null");
        }
    }
}
