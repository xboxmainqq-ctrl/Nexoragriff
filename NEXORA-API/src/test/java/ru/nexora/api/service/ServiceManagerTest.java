package ru.nexora.api.service;

import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ServiceManagerTest {

    private interface GreetingService {
        String greeting();
    }

    private record GreetingServiceImpl(String greeting) implements GreetingService {
    }

    @Test
    void scopedRegistrationCanBeClosedAndIsIdempotent() {
        ServiceManager manager = new ServiceManager();
        GreetingServiceImpl implementation = new GreetingServiceImpl("hello");

        Optional<ServiceRegistration<GreetingService>> registration =
                manager.registerScoped(GreetingService.class, implementation);

        assertTrue(registration.isPresent());
        assertSame(implementation, manager.require(GreetingService.class));

        registration.orElseThrow().close();
        registration.orElseThrow().close();

        assertTrue(registration.orElseThrow().isClosed());
        assertTrue(manager.get(GreetingService.class).isEmpty());
    }

    @Test
    void duplicateScopedRegistrationDoesNotReplaceExistingProvider() {
        ServiceManager manager = new ServiceManager();
        GreetingServiceImpl first = new GreetingServiceImpl("first");
        GreetingServiceImpl second = new GreetingServiceImpl("second");

        ServiceRegistration<GreetingService> owner =
                manager.registerScoped(GreetingService.class, first).orElseThrow();

        assertTrue(manager.registerScoped(GreetingService.class, second).isEmpty());
        assertSame(first, manager.require(GreetingService.class));

        owner.close();
    }

    @Test
    void oldRegistrationCannotRemoveReplacement() {
        ServiceManager manager = new ServiceManager();
        GreetingServiceImpl first = new GreetingServiceImpl("first");
        GreetingServiceImpl replacement = new GreetingServiceImpl("replacement");

        ServiceRegistration<GreetingService> owner =
                manager.registerScoped(GreetingService.class, first).orElseThrow();

        assertSame(first, manager.replace(GreetingService.class, replacement));
        owner.close();

        assertSame(replacement, manager.require(GreetingService.class));
    }

    @Test
    void registeredTypesAreImmutableSnapshots() {
        ServiceManager manager = new ServiceManager();
        manager.register(GreetingService.class, new GreetingServiceImpl("hello"));

        Collection<Class<?>> snapshot = manager.getRegisteredTypes();
        assertTrue(snapshot.contains(GreetingService.class));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.clear());

        manager.unregister(GreetingService.class);
        assertTrue(snapshot.contains(GreetingService.class));
        assertTrue(manager.getRegisteredTypes().isEmpty());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void registerRaw(ServiceManager manager, Class type, Object implementation) {
        manager.register(type, implementation);
    }

    @Test
    void registrationRejectsNullAndWrongImplementationTypes() {
        ServiceManager manager = new ServiceManager();

        assertThrows(IllegalArgumentException.class,
                () -> manager.register(null, new GreetingServiceImpl("hello")));
        assertThrows(IllegalArgumentException.class,
                () -> manager.register(GreetingService.class, null));
        assertThrows(IllegalArgumentException.class,
                () -> registerRaw(manager, GreetingService.class, new Object()));
    }
}
