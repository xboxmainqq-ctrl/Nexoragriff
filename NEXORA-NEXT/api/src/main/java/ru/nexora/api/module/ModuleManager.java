package ru.nexora.api.module;

import ru.nexora.api.NexoraAPI;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic module lifecycle manager with dependency validation.
 * A failed enable rolls back already-enabled modules in reverse order.
 */
public final class ModuleManager {
    private final Map<String, NexoraModule> registered = new LinkedHashMap<>();
    private final List<NexoraModule> enabled = new ArrayList<>();
    private boolean started;

    public void register(NexoraModule module) {
        Objects.requireNonNull(module, "module");
        if (started) {
            throw new IllegalStateException("Cannot register modules after startup");
        }

        String id = normalizeId(module.id());
        if (registered.putIfAbsent(id, module) != null) {
            throw new IllegalStateException("Duplicate module id: " + id);
        }
    }

    public void enableAll(NexoraAPI api) {
        Objects.requireNonNull(api, "api");
        if (started) {
            throw new IllegalStateException("Modules have already been started");
        }

        List<NexoraModule> order = resolveOrder();
        try {
            for (NexoraModule module : order) {
                module.onEnable(api);
                enabled.add(module);
            }
            started = true;
        } catch (Exception failure) {
            disableEnabledModules(failure);
            throw new ModuleLoadException(
                "Failed to enable NEXORA module; previously enabled modules were rolled back",
                failure
            );
        }
    }

    public void disableAll() {
        RuntimeException failure = disableEnabledModules(null);
        started = false;
        if (failure != null) {
            throw failure;
        }
    }

    public List<String> enabledModuleIds() {
        return enabled.stream().map(NexoraModule::id).toList();
    }

    private List<NexoraModule> resolveOrder() {
        List<NexoraModule> order = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();

        for (String id : registered.keySet()) {
            visit(id, visited, visiting, order);
        }
        return order;
    }

    private void visit(
        String id,
        Set<String> visited,
        Set<String> visiting,
        List<NexoraModule> order
    ) {
        if (visited.contains(id)) {
            return;
        }
        if (!visiting.add(id)) {
            throw new IllegalStateException("Module dependency cycle detected at: " + id);
        }

        NexoraModule module = registered.get(id);
        if (module == null) {
            throw new IllegalStateException("Missing required module: " + id);
        }

        for (String dependency : module.dependencies()) {
            String normalized = normalizeId(dependency);
            if (!registered.containsKey(normalized)) {
                throw new IllegalStateException(
                    "Module " + id + " requires missing module " + normalized
                );
            }
            visit(normalized, visited, visiting, order);
        }

        visiting.remove(id);
        visited.add(id);
        order.add(module);
    }

    private RuntimeException disableEnabledModules(Throwable originalFailure) {
        RuntimeException aggregate = null;
        for (int i = enabled.size() - 1; i >= 0; i--) {
            try {
                enabled.get(i).onDisable();
            } catch (Exception disableFailure) {
                if (originalFailure != null) {
                    originalFailure.addSuppressed(disableFailure);
                } else if (aggregate == null) {
                    aggregate = new RuntimeException("One or more modules failed to disable");
                    aggregate.addSuppressed(disableFailure);
                } else {
                    aggregate.addSuppressed(disableFailure);
                }
            }
        }
        enabled.clear();
        return aggregate;
    }

    private static String normalizeId(String id) {
        Objects.requireNonNull(id, "module id");
        String normalized = id.trim().toLowerCase();
        if (!normalized.matches("[a-z0-9][a-z0-9._-]{0,63}")) {
            throw new IllegalArgumentException("Invalid module id: " + id);
        }
        return normalized;
    }

    public static final class ModuleLoadException extends RuntimeException {
        public ModuleLoadException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
