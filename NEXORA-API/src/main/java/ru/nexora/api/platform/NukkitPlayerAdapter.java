package ru.nexora.api.platform;

import cn.nukkit.Player;

import java.util.UUID;

/**
 * Internal adapter. Nukkit types stay behind the NEXORA platform boundary.
 */
final class NukkitPlayerAdapter implements NexoraPlayer {
    private final Player handle;

    NukkitPlayerAdapter(Player handle) {
        this.handle = handle;
    }

    Player getHandle() {
        return handle;
    }

    @Override
    public UUID getUniqueId() {
        return handle.getUniqueId();
    }

    @Override
    public String getName() {
        return handle.getName();
    }

    @Override
    public boolean isOnline() {
        return handle.isOnline();
    }

    @Override
    public boolean hasPermission(String permission) {
        return handle.hasPermission(permission);
    }

    @Override
    public void sendMessage(String message) {
        handle.sendMessage(message);
    }

    @Override
    public NexoraInventory getInventory() {
        return new NukkitInventoryAdapter(handle.getInventory());
    }
}
