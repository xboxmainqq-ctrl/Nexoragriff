package ru.nexora.api.module;

import ru.nexora.api.NexoraAPI;

import java.util.Set;

/**
 * A self-contained feature module managed by NEXORA.
 */
public interface NexoraModule {
    String id();

    default Set<String> dependencies() {
        return Set.of();
    }

    void onEnable(NexoraAPI api) throws Exception;

    default void onDisable() throws Exception {
    }
}
