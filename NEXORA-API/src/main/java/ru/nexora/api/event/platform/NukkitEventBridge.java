package ru.nexora.api.event.platform;

import cn.nukkit.block.Block;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.HandlerList;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.block.BlockPlaceEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginManager;
import ru.nexora.api.event.NEXORAEventBus;
import ru.nexora.api.platform.NexoraLocation;

/**
 * The only Nukkit event listener inside the API layer.
 * It translates native events into immutable NEXORA event DTOs.
 */
public final class NukkitEventBridge implements Listener {
    private final NEXORAEventBus eventBus;

    public NukkitEventBridge(Plugin plugin, NEXORAEventBus eventBus) {
        if (plugin == null || eventBus == null) {
            throw new IllegalArgumentException("Plugin and eventBus must not be null");
        }
        this.eventBus = eventBus;
        PluginManager manager = plugin.getServer().getPluginManager();
        manager.registerEvents(this, plugin);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();
        eventBus.post(new NexoraPlayerJoinEvent(player.getUniqueId(), player.getName()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        var player = event.getPlayer();
        eventBus.post(new NexoraPlayerQuitEvent(player.getUniqueId(), player.getName()));
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        var player = event.getPlayer();
        Block block = event.getBlock();
        eventBus.post(new NexoraBlockBreakEvent(
                player.getUniqueId(), player.getName(), location(block),
                block.getId(), block.getDamage()
        ));
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        var player = event.getPlayer();
        Block block = event.getBlock();
        eventBus.post(new NexoraBlockPlaceEvent(
                player.getUniqueId(), player.getName(), location(block),
                block.getId(), block.getDamage()
        ));
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        var player = event.getPlayer();
        Block block = event.getBlock();
        if (block == null) return;
        eventBus.post(new NexoraPlayerInteractEvent(
                player.getUniqueId(), player.getName(), location(block),
                event.getAction().name()
        ));
    }

    private NexoraLocation location(Block block) {
        return new NexoraLocation(
                block.getLevel().getName(), block.getX(), block.getY(), block.getZ()
        );
    }

    public void unregister() {
        HandlerList.unregisterAll(this);
    }
}
