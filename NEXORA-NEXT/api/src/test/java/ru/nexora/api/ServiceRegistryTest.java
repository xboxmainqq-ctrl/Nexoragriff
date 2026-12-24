package ru.nexora.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ServiceRegistryTest {
    interface ExampleService {
        String value();
    }

    static final class ExampleServiceImpl implements ExampleService {
        @Override
        public String value() {
            return "ready";
        }
    }

    @Test
    void registersAndResolvesService() {
        ServiceRegistry registry = new ServiceRegistry();
        ExampleService service = new ExampleServiceImpl();

        registry.register(ExampleService.class, service);

        assertSame(service, registry.require(ExampleService.class));
        assertEquals("ready", registry.require(ExampleService.class).value());
        assertTrue(registry.isRegistered(ExampleService.class));
    }

    @Test
    void rejectsDuplicateRegistration() {
        ServiceRegistry registry = new ServiceRegistry();
        registry.register(ExampleService.class, new ExampleServiceImpl());

        assertThrows(
            IllegalStateException.class,
            () -> registry.register(ExampleService.class, new ExampleServiceImpl())
        );
    }

    @Test
    void distinguishesOptionalAndRequiredLookup() {
        ServiceRegistry registry = new ServiceRegistry();

        assertTrue(registry.find(ExampleService.class).isEmpty());
        assertThrows(
            IllegalStateException.class,
            () -> registry.require(ExampleService.class)
        );
    }

    @Test
    void clearRemovesRegisteredServices() {
        ServiceRegistry registry = new ServiceRegistry();
        registry.register(ExampleService.class, new ExampleServiceImpl());

        registry.clear();

        assertEquals(0, registry.size());
        assertFalse(registry.isRegistered(ExampleService.class));
    }
}
