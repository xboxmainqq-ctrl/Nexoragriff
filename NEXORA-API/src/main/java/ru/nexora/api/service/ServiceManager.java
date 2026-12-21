package ru.nexora.api.service;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe registry for services shared between NEXORA plugins.
 *
 * Services are registered by their public interface, not by implementation
 * class. Use registerScoped when the provider owns the service lifecycle.
 */
public final class ServiceManager {
    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

    /** Registers a service. Returns false if another provider already owns the type. */
    public <T> boolean register(Class<T> serviceType, T implementation) {
        validate(serviceType, implementation);
        return services.putIfAbsent(serviceType, implementation) == null;
    }

    /**
     * Registers a service and returns an ownership handle.
     * Closing the handle unregisters the service only if it is still the same
     * implementation, so an old provider cannot remove its replacement.
     */
    public <T> Optional<ServiceRegistration<T>> registerScoped(Class<T> serviceType, T implementation) {
        validate(serviceType, implementation);
        if (services.putIfAbsent(serviceType, implementation) != null) {
            return Optional.empty();
        }
        return Optional.of(new ServiceRegistration<>(this, serviceType, implementation));
    }

    /** Replaces the service registered under the given API type. */
    public <T> T replace(Class<T> serviceType, T implementation) {
        validate(serviceType, implementation);
        Object previous = services.put(serviceType, implementation);
        return previous == null ? null : serviceType.cast(previous);
    }

    public <T> Optional<T> get(Class<T> serviceType) {
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type must not be null");
        }
        return Optional.ofNullable(serviceType.cast(services.get(serviceType)));
    }

    public <T> T require(Class<T> serviceType) {
        return get(serviceType).orElseThrow(() ->
                new IllegalStateException("Service is not registered: " + serviceType.getName()));
    }

    public boolean unregister(Class<?> serviceType) {
        if (serviceType == null) {
            throw new IllegalArgumentException("Service type must not be null");
        }
        return services.remove(serviceType) != null;
    }

    boolean unregisterIfSame(Class<?> serviceType, Object implementation) {
        return services.remove(serviceType, implementation);
    }

    public boolean isRegistered(Class<?> serviceType) {
        return serviceType != null && services.containsKey(serviceType);
    }

    /** Returns an immutable snapshot, not a live view of the registry. */
    public Collection<Class<?>> getRegisteredTypes() {
        Set<Class<?>> snapshot = new HashSet<>(services.keySet());
        return Collections.unmodifiableSet(snapshot);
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
        if (!serviceType.isInstance(implementation)) {
            throw new IllegalArgumentException(
                    implementation.getClass().getName() + " does not implement " + serviceType.getName());
        }
    }
}
