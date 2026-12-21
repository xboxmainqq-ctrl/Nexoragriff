package ru.nexora.api.platform;

import java.util.UUID;

/**
 * Platform-neutral view of a connected player.
 * Feature plugins should depend on this interface instead of Nukkit Player.
 */
public interface NexoraPlayer {
    UUID getUniqueId();
    String getName();
    boolean isOnline();
    boolean hasPermission(String permission);
    void sendMessage(String message);
    NexoraInventory getInventory();
}
