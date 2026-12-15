package ru.nexora.api.module;

/**
 * Lifecycle contract for optional NEXORA API modules.
 */
public interface NEXORAModule {

    String getName();

    default void onEnable() throws Exception {
    }

    default void onDisable() throws Exception {
    }
}
