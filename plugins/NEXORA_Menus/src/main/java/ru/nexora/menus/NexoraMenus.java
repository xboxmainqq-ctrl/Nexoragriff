package ru.nexora.menus;

import cn.nukkit.Player;
import cn.nukkit.block.BlockID;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.event.inventory.InventoryClickEvent;
import cn.nukkit.event.player.PlayerDropItemEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.event.player.PlayerTransferItemEvent;
import cn.nukkit.event.server.DataPacketReceiveEvent;
import cn.nukkit.inventory.transaction.action.InventoryAction;
import cn.nukkit.inventory.transaction.action.SlotChangeAction;
import cn.nukkit.item.Item;
import cn.nukkit.level.GlobalBlockPalette;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.network.protocol.BlockEntityDataPacket;
import cn.nukkit.network.protocol.ContainerClosePacket;
import cn.nukkit.network.protocol.InventoryTransactionPacket;
import cn.nukkit.network.protocol.types.NetworkInventoryAction;
import cn.nukkit.network.protocol.types.inventory.ContainerType;
import cn.nukkit.network.protocol.UpdateBlockPacket;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.io.IOException;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * NEXORA_Menus: chest-style menus (double chest, 54 slots) with sections. /menu opens the main window,
 * every section is a window of its own and a click on a button opens the next one.
 *
 * Bedrock has no server-side chest windows, so for each player the plugin shows two fake chests next
 * to each other (that is what makes the window 54 slots big), opens the window on them, and puts the
 * real blocks back when the player closes the menu.
 */
public final class NexoraMenus extends PluginBase implements Listener {
    private final Map<UUID, Session> sessions = new HashMap<>();
    private Pages pages;
    private int openDelay;
    private int pageDelay;
    private boolean swapHalves;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        openDelay = Math.max(1, getConfig().getInt("open-delay-ticks", 12));
        pageDelay = Math.max(1, getConfig().getInt("page-delay-ticks", 6));
        swapHalves = getConfig().getBoolean("swap-halves", false);
        pages = new Pages(this, new Survival(this));
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_Menus 2.0.0 включён: окна-сундуки на 54 слота, разделы: /menu");
    }

    @Override
    public void onDisable() {
        for (Player player : getServer().getOnlinePlayers().values()) {
            Session session = sessions.get(player.getUniqueId());
            if (session == null) {
                continue;
            }
            session.token++; // invalidate delayed open/restore tasks
            session.navigating = false;
            if (session.current != null) {
                ChestMenu menu = session.current;
                session.current = null;
                closeServerWindow(player, menu);
            }
            if (session.placed) {
                session.placed = false;
                restore(player, session, session.x);
                restore(player, session, session.x + 1);
            }
            removeMenuItems(player);
        }
        sessions.clear();
    }

    boolean swapHalves() {
        return swapHalves;
    }

    Session session(Player player) {
        return sessions.get(player.getUniqueId());
    }


    /** Public integration API used by NEXORA_Donate. */
    public boolean openDonateCatalog(Player player) {
        if (player == null || !player.isOnline()) return false;
        Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate == null || !donate.isEnabled()) return false;
        open(player, pages.donateCatalog(player), openDelay);
        return true;
    }

    public boolean openDonateDetails(Player player, String rankId) {
        if (player == null || !player.isOnline() || rankId == null) return false;
        Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate == null || !donate.isEnabled()) return false;
        open(player, pages.donateDetails(player, rankId), openDelay);
        return true;
    }

    /** Opens the classic chest-style shop landing page from the /shop command. */
    public boolean openShopMenu(Player player) {
        if (player == null || !player.isOnline()) return false;
        open(player, pages.byName(player, "shop").get(), openDelay);
        return true;
    }

    // ------------------------------------------------------------------ command

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("menu")) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cЭта команда доступна только игроку.");
            return true;
        }
        String section = label != null && label.equalsIgnoreCase("shop")
                ? "shop" : args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        Supplier<ChestMenu> page = pages.byName(player, section);
        if (page == null) {
            player.sendMessage("§6✦ NEXORA §8» §cТакого раздела нет. Разделы: §f" + Pages.SECTION_NAMES);
            return true;
        }
        // The chat window is still open on the client for a moment after a command, and a chest
        // cannot open on top of it, so the window waits a little.
        open(player, page.get(), openDelay);
        return true;
    }

    // ------------------------------------------------------------------ navigation

    /** Opens another window of the menu (the page is built when the click is handled, so its data is fresh). */
    void go(Player player, Supplier<ChestMenu> page) {
        open(player, page.get(), pageDelay);
    }

    /** Closes the menu and runs a command a moment later (a form needs the chest to be gone first). */
    void run(Player player, String command) {
        close(player);
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (command.equalsIgnoreCase("shop")) {
                openSurvivalShop(player);
            } else {
                getServer().dispatchCommand(player, command);
            }
        }, pageDelay);
    }

    /** Opens the Survival shop through its public menu API after the chest window has closed. */
    private void openSurvivalShop(Player player) {
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null || !survival.isEnabled()) {
            player.sendMessage("§cМагазин сейчас недоступен: NEXORA_Survival не найден.");
            return;
        }
        try {
            java.lang.reflect.Method method = survival.getClass().getMethod("menuOpenShop", Player.class);
            Object opened = method.invoke(survival, player);
            if (!Boolean.TRUE.equals(opened)) {
                player.sendMessage("§cНе удалось открыть магазин. Проверь NEXORA_Survival.");
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("Не удалось открыть магазин NEXORA_Survival: " + error);
            player.sendMessage("§cМагазин не поддерживается установленной версией NEXORA_Survival.");
        }
    }

    void close(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current == null) {
            return;
        }
        session.navigating = false;
        ChestMenu menu = session.current;
        session.current = null;
        closeServerWindow(player, menu);
    }

    /**
     * Bedrock distinguishes a server-initiated close from the client's close response.
     * Send the proper close packet before removing the old window, otherwise a delayed
     * client close response can arrive after its window id has already been removed.
     */
    private void closeServerWindow(Player player, ChestMenu menu) {
        int windowId = player.getWindowId(menu);
        if (windowId >= 0) {
            ContainerClosePacket close = new ContainerClosePacket();
            close.windowId = windowId;
            close.type = ContainerType.CONTAINER;
            close.wasServerInitiated = true;
            player.dataPacket(close);
        }
        player.removeWindow(menu);
    }

    private void open(Player player, ChestMenu menu, int delay) {
        if (!player.isOnline()) return;
        Session session = sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
        int token = ++session.token;

        // Wait until the old container is fully closed before placing the next fake chest.
        // Otherwise a delayed Bedrock close response can close the page that is opening now.
        session.navigating = true;
        if (session.current != null) {
            ChestMenu old = session.current;
            session.current = null;
            closeServerWindow(player, old);
        }

        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (!player.isOnline() || session.token != token) return;
            try {
                showChests(player, session, menu.getTitle());
            } catch (IOException | RuntimeException error) {
                session.navigating = false;
                restoreLater(player, session);
                getLogger().error("Не удалось показать сундук меню для " + player.getName(), error);
                player.sendMessage("§cНе удалось открыть меню. Подробности в консоли.");
                return;
            }

            session.navigating = false;
            session.current = menu;
            int windowId = player.addWindow(menu);
            if (windowId == -1) {
                session.current = null;
                restoreLater(player, session);
                player.sendMessage("§cНе удалось открыть меню. Попробуй ещё раз.");
            }
        }, delay);
    }

    /** Called by the window itself when it was closed, by the player or by the server. */
    void onMenuClosed(Player player, ChestMenu menu) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (session.current == menu) {
            session.current = null;
        }
        if (session.navigating) {
            return; // another window follows, the fake chests stay
        }
        session.token++; // cancels a window that was about to open
        restoreLater(player, session);
        getServer().getScheduler().scheduleDelayedTask(this, () -> removeMenuItems(player), 2);
    }

    // ------------------------------------------------------------------ fake chests

    private void showChests(Player player, Session session, String title) throws IOException {
        if (!session.placed) {
            choosePosition(player, session);
        }
        UpdateBlockPacket first = chestBlock(player, session.x, session.y, session.z);
        UpdateBlockPacket second = chestBlock(player, session.x + 1, session.y, session.z);
        player.dataPacket(first);
        player.dataPacket(second);
        player.dataPacket(chestData(session.x, session.y, session.z, session.x + 1, true, title));
        player.dataPacket(chestData(session.x + 1, session.y, session.z, session.x, false, title));
        session.placed = true;
    }

    private UpdateBlockPacket chestBlock(Player player, int x, int y, int z) {
        UpdateBlockPacket block = new UpdateBlockPacket();
        block.blockRuntimeId = GlobalBlockPalette.getOrCreateRuntimeId(player.protocol, BlockID.CHEST, 0);
        block.flags = UpdateBlockPacket.FLAG_ALL_PRIORITY;
        block.x = x;
        block.y = y;
        block.z = z;
        return block;
    }

    /**
     * Block entity of one half of the double chest. The two halves point at each other with pairx/pairz;
     * that pairing is what makes the client draw 54 slots instead of 27.
     */
    private BlockEntityDataPacket chestData(int x, int y, int z, int pairX, boolean lead, String title) throws IOException {
        BlockEntityDataPacket data = new BlockEntityDataPacket();
        data.x = x;
        data.y = y;
        data.z = z;
        data.namedTag = NBTIO.write(new CompoundTag()
                .putString("id", BlockEntity.CHEST)
                .putInt("x", x).putInt("y", y).putInt("z", z)
                .putString("CustomName", title)
                .putInt("pairx", pairX).putInt("pairz", z)
                .putBoolean("pairlead", lead),
                ByteOrder.LITTLE_ENDIAN, true);
        return data;
    }

    /** A free spot a few blocks above the player; the real blocks there are restored afterwards anyway. */
    private void choosePosition(Player player, Session session) {
        Level level = player.getLevel();
        int px = player.getPosition().getFloorX();
        int py = player.getPosition().getFloorY();
        int pz = player.getPosition().getFloorZ();
        int min = level.getDimensionData().getMinHeight();
        int max = level.getDimensionData().getMaxHeight();
        int chosen = Math.max(min, Math.min(max - 1, py + 2));
        for (int dy = 2; dy <= 4; dy++) {
            int y = py + dy;
            if (y < min || y >= max) {
                continue;
            }
            if (isAir(level, px, y, pz) && isAir(level, px + 1, y, pz)) {
                chosen = y;
                break;
            }
        }
        session.level = level;
        session.x = px;
        session.y = chosen;
        session.z = pz;
    }

    private boolean isAir(Level level, int x, int y, int z) {
        return level.getBlock(new Vector3(x, y, z)).getId() == 0;
    }

    /** Puts the real blocks back shortly after the menu was closed, unless a new window opens meanwhile. */
    private void restoreLater(Player player, Session session) {
        int token = session.token;
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (session.token != token || session.current != null || session.navigating || !session.placed) {
                return;
            }
            session.placed = false;
            if (!player.isOnline()) {
                return;
            }
            restore(player, session, session.x);
            restore(player, session, session.x + 1);
        }, 3);
    }

    private void restore(Player player, Session session, int x) {
        Level level = session.level != null ? session.level : player.getLevel();
        UpdateBlockPacket block = new UpdateBlockPacket();
        block.blockRuntimeId = GlobalBlockPalette.getOrCreateRuntimeId(player.protocol,
                level.getBlock(new Vector3(x, session.y, session.z)).getFullId());
        block.flags = UpdateBlockPacket.FLAG_ALL_PRIORITY;
        block.x = x;
        block.y = session.y;
        block.z = session.z;
        player.dataPacket(block);
    }

    // ------------------------------------------------------------------ clicks and safety

    /**
     * Handle menu clicks at the packet boundary. Some Bedrock clients send a normal
     * InventoryTransactionPacket for a fake chest but Nukkit may translate its actions
     * to a different inventory before InventoryTransactionEvent/InventoryClickEvent.
     * The raw action still carries the exact container window id and slot from the client.
     */
    @EventHandler
    public void onPacketReceive(DataPacketReceiveEvent event) {
        if (!(event.getPacket() instanceof InventoryTransactionPacket packet)
                || (packet.transactionType != InventoryTransactionPacket.TYPE_NORMAL
                && packet.transactionType != InventoryTransactionPacket.TYPE_MISMATCH)) {
            return;
        }

        Player player = event.getPlayer();
        Session session = sessions.get(player.getUniqueId());
        ChestMenu menu = session == null ? null : session.current;
        if (menu == null) {
            return;
        }

        int menuWindowId = player.getWindowId(menu);
        if (menuWindowId < 0) {
            return;
        }

        for (NetworkInventoryAction action : packet.actions) {
            if (action == null
                    || action.sourceType != NetworkInventoryAction.SOURCE_CONTAINER
                    || action.windowId != menuWindowId
                    || action.inventorySlot < 0
                    || action.inventorySlot >= ChestMenu.SIZE) {
                continue;
            }

            // Never let a menu item move into the player's inventory. The menu is
            // decorative; its slot action is consumed and the associated button runs.
            event.setCancelled();
            click(player, menu, action.inventorySlot);
            return;
        }
    }

    /**
     * Modern Bedrock clients (including 1.26.x) use ItemStackRequest for chest
     * clicks. Nukkit-MOT emits PlayerTransferItemEvent before the legacy
     * InventoryTransactionEvent for these requests. Intercept it here so fake
     * chest buttons work even when no legacy transaction event is produced.
     */
    @EventHandler
    public void onTransferItem(PlayerTransferItemEvent event) {
        ChestMenu menu = null;
        int slot = -1;
        if (event.getSourceInventory() instanceof ChestMenu sourceMenu) {
            menu = sourceMenu;
            slot = event.getSourceSlot();
        } else if (event.getDestinationInventory() instanceof ChestMenu destinationMenu) {
            menu = destinationMenu;
            slot = event.getDestinationSlot();
        }
        if (menu == null || slot < 0 || slot >= ChestMenu.SIZE) {
            return;
        }

        // The chest is a button surface, never a real item container. Cancel the
        // transfer before Nukkit mutates either inventory, then run its button.
        event.setCancelled();
        click(event.getPlayer(), menu, slot);
    }

    @EventHandler
    public void onTransaction(InventoryTransactionEvent event) {
        for (InventoryAction action : event.getTransaction().getActionList()) {
            if (!(action instanceof SlotChangeAction slotAction)
                    || !(slotAction.getInventory() instanceof ChestMenu menu)) {
                continue;
            }
            // A Bedrock chest click arrives as an inventory transaction. Nukkit-MOT
            // fires InventoryTransactionEvent before InventoryClickEvent and may
            // choose the player's inventory as the latter event's inventory. Handle
            // the menu slot here, while we still know exactly which ChestMenu was clicked.
            event.setCancelled();
            Player player = event.getTransaction().getSource();
            if (player != null) {
                click(player, menu, slotAction.getSlot());
            }
            return;
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof ChestMenu menu)) {
            return;
        }
        event.setCancelled();
        Player player = event.getPlayer();
        if (player != null) {
            click(player, menu, event.getSlot());
        }
    }

    private void click(Player player, ChestMenu menu, int slot) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current != menu) {
            return;
        }
        Button button = menu.buttonAt(slot);
        if (button == null || button.click() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - session.lastClick < 300L) {
            return; // a double click must not open two windows
        }
        session.lastClick = now;
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            // Bedrock can send its close response immediately after a button transaction.
            // That may clear session.current before this one-tick task runs. The click was
            // already validated and cancelled above, so still execute its action; navigation
            // will then open the requested page instead of leaving the player with a closed UI.
            if (player.isOnline()) {
                button.click().run(player);
            }
        }, 1);
    }

    /** Menu items are decoration: they cannot be thrown out of the window either. */
    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (Items.isMarked(event.getItem())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    /** Last line of defence: anything with the menu marker is removed from the player's inventory. */
    private void removeMenuItems(Player player) {
        if (!player.isOnline()) {
            return;
        }
        for (Map.Entry<Integer, Item> entry : player.getInventory().getContents().entrySet()) {
            if (Items.isMarked(entry.getValue())) {
                player.getInventory().clear(entry.getKey());
            }
        }
        if (Items.isMarked(player.getCursorInventory().getItem(0))) {
            player.getCursorInventory().clear(0);
        }
    }
}
