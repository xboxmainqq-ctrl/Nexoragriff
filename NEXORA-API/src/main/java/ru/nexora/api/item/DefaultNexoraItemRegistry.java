package ru.nexora.api.item;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Thread-safe in-memory registry used by the NEXORA API bootstrap. */
public final class DefaultNexoraItemRegistry implements NexoraItemRegistry {
    private final ConcurrentMap<String, NexoraItemDefinition> definitions =
            new ConcurrentHashMap<>();

    @Override
    public boolean register(NexoraItemDefinition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("definition cannot be null");
        }
        return definitions.putIfAbsent(definition.id(), definition) == null;
    }

    @Override
    public boolean unregister(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return definitions.remove(id) != null;
    }

    @Override
    public Optional<NexoraItemDefinition> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitions.get(id));
    }

    @Override
    public Collection<NexoraItemDefinition> all() {
        return List.copyOf(definitions.values());
    }

    @Override
    public NexoraCustomItemStack createStack(String id, int amount) {
        NexoraItemDefinition definition = find(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown NEXORA item: " + id));
        return new NexoraCustomItemStack(definition, amount);
    }

    public void clear() {
        definitions.clear();
    }
}
