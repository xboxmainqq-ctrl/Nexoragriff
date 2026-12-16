package ru.nexora.api.service;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Ownership handle for a service registered through ServiceManager.
 * Safe to close more than once.
 */
public final class ServiceRegistration<T> implements AutoCloseable {
    private final ServiceManager manager;
    private final Class<T> serviceType;
    private final T implementation;
    private final AtomicBoolean closed = new AtomicBoolean();

    ServiceRegistration(ServiceManager manager, Class<T> serviceType, T implementation) {
        this.manager = manager;
        this.serviceType = serviceType;
        this.implementation = implementation;
    }

    public Class<T> serviceType() {
        return serviceType;
    }

    public T implementation() {
        return implementation;
    }

    public boolean isClosed() {
        return closed.get();
    }

    /**
     * Removes the service only if this handle still owns the registered instance.
     * @return true when this call removed the service
     */
    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            manager.unregisterIfSame(serviceType, implementation);
        }
    }
}
