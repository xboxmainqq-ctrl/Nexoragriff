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
import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginManager;
import ru.nexora.api.event.NEXORAEventBus;
import ru.nexora.api.item.NexoraItemRegistry;
import ru.nexora.api.platform.NexoraItem;
import ru.nexora.api.platform.NexoraLocation;

/** Translates selected native Nukkit events into immutable NEXORA event DTOs. */
public final class NukkitEventBridge implements Listener {
    private static final String CUSTOM_ID_TAG = "nexora:item_id";

    private final NEXORAEventBus eventBus;
    private final NexoraItemRegistry itemRegistry;

    public NukkitEventBridge(Plugin plugin, NEXORAEventBus eventBus,
                             NexoraItemRegistry itemRegistry) {
        if (plugin == null || eventBus == null || itemRegistry == null) {
            throw new IllegalArgumentException("Plugin, eventBus and itemRegistry must not be null");
        }
        this.eventBus = eventBus;
        this.itemRegistry = itemRegistry;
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
        NexoraLocation target = block == null ? null : location(block);

        if (block != null) {
            eventBus.post(new NexoraPlayerInteractEvent(
                    player.getUniqueId(), player.getName(), target,
                    event.getAction().name()
            ));
        }

        // Custom item use is triggered by right-click in air or on a block.
        String action = event.getAction().name();
        if (!action.startsWith("RIGHT_CLICK")) return;

        Item item = event.getItem();
        if (item == null || item.isNull()) return;
        CompoundTag tag = item.getNamedTag();
        if (tag == null) return;

        String customId = tag.getString(CUSTOM_ID_TAG);
        if (customId == null || customId.isBlank()
                || itemRegistry.find(customId).isEmpty()) return;

        NexoraItem descriptor = new NexoraItem(
                item.getId(), item.getDamage(), item.getCount(), customId,
                item.hasCustomName() ? item.getCustomName() : null,
                java.util.List.of()
        );
        eventBus.post(new NexoraCustomItemUseEvent(
                player.getUniqueId(), player.getName(), customId,
                descriptor, action, target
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
