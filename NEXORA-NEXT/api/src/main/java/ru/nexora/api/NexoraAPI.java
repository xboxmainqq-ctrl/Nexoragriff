package ru.nexora.api;

import java.util.Objects;

/**
 * Public entry point exposed to NEXORA modules.
 */
public final class NexoraAPI {
    public static final String API_VERSION = "1.0.0";

    private final ServiceRegistry services;

    public NexoraAPI(ServiceRegistry services) {
        this.services = Objects.requireNonNull(services, "services");
    }

    public ServiceRegistry services() {
        return services;
    }

    public <T> T service(Class<T> serviceType) {
        return services.require(serviceType);
    }
}
