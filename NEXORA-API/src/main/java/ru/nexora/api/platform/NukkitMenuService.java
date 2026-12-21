package ru.nexora.api.platform;

import cn.nukkit.Player;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.HandlerList;
import cn.nukkit.event.inventory.InventoryCloseEvent;
import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.inventory.ContainerInventory;
import cn.nukkit.inventory.FakeBlockMenu;
import cn.nukkit.inventory.Inventory;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.level.Sound;
import cn.nukkit.inventory.transaction.action.InventoryAction;
import cn.nukkit.inventory.transaction.action.SlotChangeAction;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import ru.nexora.api.gui.NexoraMenu;
import ru.nexora.api.gui.NexoraMenuButton;
import ru.nexora.api.gui.NexoraMenuClick;
import ru.nexora.api.gui.NexoraMenuService;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nukkit-MOT provider for platform-neutral virtual chest menus.
 * Menu inventories are per-player and are never backed by a world block.
 */
public final class NukkitMenuService implements NexoraMenuService, Listener {
    private final Plugin plugin;
    private final Map<UUID, OpenMenu> openMenus = new ConcurrentHashMap<>();

    public NukkitMenuService(Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin must not be null");
        }
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public boolean open(NexoraPlayer nexoraPlayer, NexoraMenu menu) {
        if (!(nexoraPlayer instanceof NukkitPlayerAdapter adapter) || menu == null) {
            return false;
        }

        Player player = adapter.getHandle();
        if (!player.isOnline()) {
            return false;
        }

        close(nexoraPlayer);

        VirtualChestInventory inventory = new VirtualChestInventory(player, menu);
        render(menu, inventory, false);

        int windowId = player.addWindow(inventory);
        if (windowId == -1) {
            return false;
        }

        openMenus.put(player.getUniqueId(), new OpenMenu(menu, inventory));
        return true;
    }

    @Override
    public boolean close(NexoraPlayer nexoraPlayer) {
        if (!(nexoraPlayer instanceof NukkitPlayerAdapter adapter)) {
            return false;
        }

        Player player = adapter.getHandle();
        OpenMenu state = openMenus.remove(player.getUniqueId());
        if (state == null) {
            return false;
        }

        if (player.getWindowId(state.inventory) != -1) {
            player.removeWindow(state.inventory);
        }
        return true;
    }

    @Override
    public boolean refresh(NexoraPlayer nexoraPlayer) {
        if (!(nexoraPlayer instanceof NukkitPlayerAdapter adapter)) {
            return false;
        }
        OpenMenu state = openMenus.get(adapter.getHandle().getUniqueId());
        if (state == null) {
            return false;
        }
        render(state.menu, state.inventory, true);
        return true;
    }

    private void render(NexoraMenu menu, Inventory inventory, boolean send) {
        inventory.clearAll();
        for (Map.Entry<Integer, NexoraMenuButton> entry : menu.buttons().entrySet()) {
            NexoraMenuButton button = entry.getValue();
            var descriptor = button.item();
            Item item = Item.get(descriptor.id(), descriptor.data(), descriptor.amount());
            if (button.name() != null) {
                item.setCustomName(button.name());
            }
            if (!button.lore().isEmpty()) {
                item.setLore(button.lore().toArray(String[]::new));
            }
            inventory.setItem(entry.getKey(), item, send);
        }
    }

    @Override
    public Optional<NexoraMenu> getOpenMenu(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        OpenMenu state = openMenus.get(playerId);
        return state == null ? Optional.empty() : Optional.of(state.menu);
    }

    @EventHandler
    public void onInventoryTransaction(InventoryTransactionEvent event) {
        var transaction = event.getTransaction();
        Player player = transaction.getSource();
        if (player == null) {
            return;
        }

        OpenMenu state = openMenus.get(player.getUniqueId());
        if (state == null || !transaction.getInventories().contains(state.inventory)) {
            return;
        }

        // A menu is display-only: cancel the whole transaction so items cannot be
        // moved, shift-clicked, dropped or taken from its virtual container.
        event.setCancelled();

        for (InventoryAction action : transaction.getActionList()) {
            if (action instanceof SlotChangeAction slotAction
                    && slotAction.getInventory() == state.inventory) {
                NexoraMenuButton button = state.menu.getButton(slotAction.getSlot());
                if (button != null) {
                    try {
                        if (player.getLevel() != null) {
                            player.getLevel().addSound(player, Sound.RANDOM_CLICK);
                        }
                        button.handleClick(new NexoraMenuClick(
                                new NukkitPlayerAdapter(player),
                                state.menu,
                                slotAction.getSlot(),
                                button,
                                this
                        ));
                    } catch (RuntimeException exception) {
                        plugin.getLogger().error("NEXORA menu button callback failed", exception);
                    }
                }
                break;
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        OpenMenu state = openMenus.get(event.getPlayer().getUniqueId());
        if (state != null && state.inventory == event.getInventory()) {
            openMenus.remove(event.getPlayer().getUniqueId(), state);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        openMenus.remove(event.getPlayer().getUniqueId());
    }

    public void shutdown() {
        for (Player player : plugin.getServer().getOnlinePlayers().values()) {
            OpenMenu state = openMenus.get(player.getUniqueId());
            if (state != null && player.getWindowId(state.inventory) != -1) {
                player.removeWindow(state.inventory);
            }
        }
        openMenus.clear();
        HandlerList.unregisterAll(this);
    }

    private record OpenMenu(NexoraMenu menu, VirtualChestInventory inventory) {
    }

    private static final class VirtualChestInventory extends ContainerInventory {
        private VirtualChestInventory(Player owner, NexoraMenu menu) {
            super(null,
                    menu.size() == 27 ? InventoryType.CHEST : InventoryType.DOUBLE_CHEST,
                    Map.of(),
                    menu.size(),
                    menu.title());
            this.holder = new FakeBlockMenu(this, owner);
        }
    }
}
