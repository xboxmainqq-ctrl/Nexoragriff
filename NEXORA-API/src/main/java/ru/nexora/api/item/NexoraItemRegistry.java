package ru.nexora.api.item;

import java.util.Collection;
import java.util.Optional;

/** Registry contract shared by all NEXORA feature plugins. */
public interface NexoraItemRegistry {
    /** Registers an item. Returns false if its namespaced ID is already in use. */
    boolean register(NexoraItemDefinition definition);

    /** Removes a definition by its namespaced ID. */
    boolean unregister(String id);

    Optional<NexoraItemDefinition> find(String id);

    Collection<NexoraItemDefinition> all();

    /** Creates a logical stack for a registered item. */
    NexoraCustomItemStack createStack(String id, int amount);
}
