package ru.nexora.api.module;

import org.junit.jupiter.api.Test;
import ru.nexora.api.NexoraAPI;
import ru.nexora.api.ServiceRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class ModuleManagerTest {
    private NexoraAPI api() {
        return new NexoraAPI(new ServiceRegistry());
    }

    @Test
    void enablesDependenciesBeforeDependentsAndDisablesInReverse() {
        List<String> calls = new ArrayList<>();
        ModuleManager manager = new ModuleManager();

        manager.register(new TestModule("gameplay", Set.of("foundation"), calls));
        manager.register(new TestModule("foundation", Set.of(), calls));

        manager.enableAll(api());
        assertEquals(List.of("enable:foundation", "enable:gameplay"), calls);
        assertEquals(List.of("foundation", "gameplay"), manager.enabledModuleIds());

        manager.disableAll();
        assertEquals(
            List.of("enable:foundation", "enable:gameplay", "disable:gameplay", "disable:foundation"),
            calls
        );
    }

    @Test
    void rejectsMissingDependencyBeforeEnablingAnything() {
        List<String> calls = new ArrayList<>();
        ModuleManager manager = new ModuleManager();
        manager.register(new TestModule("gameplay", Set.of("missing"), calls));

        assertThrows(IllegalStateException.class, () -> manager.enableAll(api()));
        assertTrue(calls.isEmpty());
    }

    @Test
    void rollsBackPreviouslyEnabledModulesWhenOneFails() {
        List<String> calls = new ArrayList<>();
        ModuleManager manager = new ModuleManager();
        manager.register(new TestModule("foundation", Set.of(), calls));
        manager.register(new TestModule("broken", Set.of("foundation"), calls, true));

        assertThrows(ModuleManager.ModuleLoadException.class, () -> manager.enableAll(api()));
        assertEquals(
            List.of("enable:foundation", "enable:broken", "disable:foundation"),
            calls
        );
        assertTrue(manager.enabledModuleIds().isEmpty());
    }

    private static final class TestModule implements NexoraModule {
        private final String id;
        private final Set<String> dependencies;
        private final List<String> calls;
        private final boolean failOnEnable;

        private TestModule(String id, Set<String> dependencies, List<String> calls) {
            this(id, dependencies, calls, false);
        }

        private TestModule(
            String id,
            Set<String> dependencies,
            List<String> calls,
            boolean failOnEnable
        ) {
            this.id = id;
            this.dependencies = dependencies;
            this.calls = calls;
            this.failOnEnable = failOnEnable;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public Set<String> dependencies() {
            return dependencies;
        }

        @Override
        public void onEnable(NexoraAPI api) {
            calls.add("enable:" + id);
            if (failOnEnable) {
                throw new IllegalStateException("test failure");
            }
        }

        @Override
        public void onDisable() {
            calls.add("disable:" + id);
        }
    }
}
