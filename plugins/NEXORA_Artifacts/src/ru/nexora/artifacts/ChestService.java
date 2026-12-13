package ru.nexora.artifacts;

import cn.nukkit.Player;
import cn.nukkit.block.BlockID;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.inventory.InventoryClickEvent;
import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.event.player.PlayerDropItemEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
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
import cn.nukkit.network.protocol.UpdateBlockPacket;
import cn.nukkit.network.protocol.types.NetworkInventoryAction;
import cn.nukkit.plugin.PluginBase;

import java.io.IOException;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Chest windows of 54 slots for a plugin. Bedrock has no server-side chest windows, so for each player the
 * service shows two fake chests next to each other (that is what makes the window 54 slots big), opens the
 * window on them and puts the real blocks back when the window is closed. What is drawn inside the window
 * is up to the Renderer of the plugin; the clicks, the closing and the safety rules live here.
 */
final class ChestService implements Listener {
    /** Draws the page the window shows now into the (already emptied) window. */
    interface Renderer {
        void draw(Player player, ChestWindow window);
    }

    /** What the server remembers about the window of one player. */
    static final class Session {
        /** Position of the first (lead) fake chest; the second one is at x + 1. */
        int x;
        int y;
        int z;
        Level level;
        /** True while the two fake chests are shown to the client. */
        boolean placed;
        /** The window the player has open now, or null. */
        ChestWindow current;
        /** Grows with every open/close; a delayed task runs only if the value did not change. */
        int token;
        /** How many windows were opened; the fake chests move up and down a little between openings. */
        int opens;
        /** Spots used lately (see choosePosition). */
        final java.util.ArrayDeque<Long> recent = new java.util.ArrayDeque<>();
        /** When the current window was opened (ms); a close packet right after that belongs to the chat, not to the window. */
        long openedAt;
        long lastClick;
        /**
         * Window ids the server has just closed itself (window id -> time until which the client's
         * confirmation is expected). The client answers a server-initiated close with a close packet of its
         * own; the window is already gone by then and Nukkit-MOT would answer it with a "response" close the
         * client never asked for (a PacketViolationWarning in the console).
         */
        final Map<Integer, Long> serverClosed = new HashMap<>();
    }

    private final PluginBase plugin;
    private final String title;
    private final int openDelay;
    private final boolean swapHalves;
    private final boolean debug;
    private final Renderer renderer;
    private final Map<UUID, Session> sessions = new HashMap<>();

    ChestService(PluginBase plugin, String title, int openDelayTicks, boolean swapHalves, boolean debug, Renderer renderer) {
        this.plugin = plugin;
        this.title = title;
        this.openDelay = Math.max(1, openDelayTicks);
        this.swapHalves = swapHalves;
        this.debug = debug;
        this.renderer = renderer;
    }

    void register() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    String title() {
        return title;
    }

    boolean swapHalves() {
        return swapHalves;
    }

    Session session(Player player) {
        return sessions.get(player.getUniqueId());
    }

    /** The window the player has open now, or null. */
    ChestWindow window(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? null : session.current;
    }

    /** Whether the window belongs to this service. */
    boolean owns(ChestWindow window) {
        return window.owner == this;
    }

    // ------------------------------------------------------------------ opening and closing

    /** Opens the window; state is what the renderer finds in ChestWindow.state to know which page to draw. */
    void open(Player player, Object state) {
        if (!player.isOnline()) {
            return;
        }
        Session session = sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
        // A window of ours may still be open on the server although the client has closed it (Nukkit-MOT keeps
        // a window when the client closes it with id -1): close whatever is left before a fresh one opens.
        ChestWindow stale = session.current;
        session.current = null;
        if (stale == null) {
            stale = player.getTopWindow().filter(w -> w instanceof ChestWindow).map(w -> (ChestWindow) w).orElse(null);
        }
        if (stale != null) {
            if (debug) {
                plugin.getLogger().info("[debug] у " + player.getName() + " осталось старое окно, закрываю его");
            }
            closeServerWindow(player, stale);
        }
        clearInventoryFlag(player);
        if (session.placed) {
            // fake chests of the previous window: put the real blocks back, the new window picks a fresh spot
            session.placed = false;
            restore(player, session, session.x);
            restore(player, session, session.x + 1);
        }
        int token = ++session.token; // after the close above, which bumps the token itself
        try {
            showChests(player, session);
        } catch (IOException | RuntimeException error) {
            restoreLater(player, session);
            plugin.getLogger().error("Не удалось показать сундук для " + player.getName(), error);
            player.sendMessage("§6✦ NEXORA §8» §cНе удалось открыть окно. Подробности в консоли.");
            return;
        }
        ChestWindow window = new ChestWindow(this, state);
        // The chat window is still open on the client for a moment after a command, and a chest cannot open
        // on top of it, so the window waits a little.
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
            if (!player.isOnline() || session.token != token) {
                return;
            }
            session.current = window;
            session.openedAt = System.currentTimeMillis();
            int id = player.addWindow(window);
            if (id == -1 && clearInventoryFlag(player)) {
                session.current = window;
                id = player.addWindow(window);
            }
            if (id != -1) {
                // the client may not be ready for the contents right after the open packet (it happens on the
                // second opening), so the page is sent again a moment later
                for (int later : new int[]{10, 30}) {
                    plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
                        if (player.isOnline() && session.current == window && session.token == token) {
                            draw(player, window);
                        }
                    }, later);
                }
            }
            if (debug) {
                plugin.getLogger().info("[debug] окно для " + player.getName() + ": id=" + id + " сундуки " + session.x + " " + session.y + " " + session.z);
            }
            if (id == -1) {
                session.current = null;
                restoreLater(player, session);
                plugin.getLogger().warning("Окно для " + player.getName() + " не открылось (addWindow вернул -1, "
                        + "возможно другой плагин отменил InventoryOpenEvent)");
                player.sendMessage("§6✦ NEXORA §8» §cНе удалось открыть окно. Попробуй ещё раз.");
            }
        }, openDelay);
    }

    /**
     * Player.inventoryOpen (the player's own inventory is on screen) makes addWindow() refuse every other window.
     * If a close packet got lost the flag stays set for good, so it is cleared here. True when it was set.
     */
    private boolean clearInventoryFlag(Player player) {
        try {
            java.lang.reflect.Field field = Player.class.getDeclaredField("inventoryOpen");
            field.setAccessible(true);
            if (field.getBoolean(player)) {
                field.setBoolean(player, false);
                plugin.getLogger().warning("У " + player.getName() + " застрял флаг открытого инвентаря, он сброшен");
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // the field is not there in this build: nothing to clear
        }
        return false;
    }

    /** Draws the page the window is on and sends it to the client. */
    void draw(Player player, ChestWindow window) {
        window.reset();
        try {
            renderer.draw(player, window);
        } catch (RuntimeException error) {
            plugin.getLogger().error("Ошибка при рисовании окна для " + player.getName(), error);
        }
        window.fillFrame();
        window.sendContents(player);
    }

    void redraw(Player player) {
        ChestWindow window = window(player);
        if (window != null && player.isOnline()) {
            draw(player, window);
        }
    }

    void close(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current == null) {
            return;
        }
        ChestWindow window = session.current;
        session.current = null;
        closeServerWindow(player, window);
    }

    /** Closes every window and puts the real blocks back (the plugin is being disabled). */
    void shutdown() {
        for (Player player : plugin.getServer().getOnlinePlayers().values()) {
            Session session = sessions.get(player.getUniqueId());
            if (session == null) {
                continue;
            }
            session.token++; // invalidates delayed tasks
            if (session.current != null) {
                ChestWindow window = session.current;
                session.current = null;
                closeServerWindow(player, window);
            }
            if (session.placed) {
                session.placed = false;
                restore(player, session, session.x);
                restore(player, session, session.x + 1);
            }
            removeWindowItems(player);
        }
        sessions.clear();
    }

    /**
     * Closes the window from the server side. ChestWindow (a ContainerInventory) sends the close packet itself,
     * marked as server initiated; here the window id is remembered, because the client answers with a close
     * packet of its own (see swallowCloseConfirmation).
     */
    private void closeServerWindow(Player player, ChestWindow window) {
        int windowId = player.getWindowId(window);
        if (windowId >= 0) {
            Session session = sessions.get(player.getUniqueId());
            if (session != null) {
                long now = System.currentTimeMillis();
                session.serverClosed.values().removeIf(until -> until < now);
                session.serverClosed.put(windowId, now + 10_000L);
            }
        }
        player.removeWindow(window);
    }

    /** Called by the window itself when it was closed, by the player or by the server. */
    void onWindowClosed(Player player, ChestWindow window) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (session.current == window) {
            session.current = null;
        }
        session.token++; // cancels a window that was about to open
        if (debug) {
            plugin.getLogger().info("[debug] окно закрыто у " + player.getName() + " (id " + player.getWindowId(window) + ")");
        }
        restoreLater(player, session);
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> removeWindowItems(player), 2);
    }

    // ------------------------------------------------------------------ fake chests

    private void showChests(Player player, Session session) throws IOException {
        if (!session.placed) {
            choosePosition(player, session);
        }
        player.dataPacket(chestBlock(player, session.x, session.y, session.z));
        player.dataPacket(chestBlock(player, session.x + 1, session.y, session.z));
        player.dataPacket(chestData(session.x, session.y, session.z, session.x + 1, true));
        player.dataPacket(chestData(session.x + 1, session.y, session.z, session.x, false));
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
    private BlockEntityDataPacket chestData(int x, int y, int z, int pairX, boolean lead) throws IOException {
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
        // The client seems to refuse to open a window on a spot it used a moment ago, so every window gets a
        // spot of its own near the player (2 to 4 blocks up, up to 2 blocks aside) that was not used lately.
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        int bestX = px;
        int bestY = Math.max(min, Math.min(max - 1, py + 2));
        int bestZ = pz;
        boolean found = false;
        for (int attempt = 0; attempt < 40 && !found; attempt++) {
            int x = px + random.nextInt(-2, 3);
            int y = py + random.nextInt(2, 5);
            int z = pz + random.nextInt(-2, 3);
            if (y < min || y >= max || session.recent.contains(spotKey(x, y, z))) {
                continue;
            }
            if (isAir(level, x, y, z) && isAir(level, x + 1, y, z)) {
                bestX = x;
                bestY = y;
                bestZ = z;
                found = true;
            } else if (attempt >= 30) {
                bestX = x;
                bestY = y;
                bestZ = z;
                found = true;
            }
        }
        session.recent.addLast(spotKey(bestX, bestY, bestZ));
        while (session.recent.size() > 12) {
            session.recent.removeFirst();
        }
        session.level = level;
        session.x = bestX;
        session.y = bestY;
        session.z = bestZ;
    }

    private static long spotKey(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | ((long) y & 0xFFFL);
    }

    private boolean isAir(Level level, int x, int y, int z) {
        return level.getBlock(new Vector3(x, y, z)).getId() == 0;
    }

    /** Puts the real blocks back shortly after the window was closed, unless a new window opens meanwhile. */
    private void restoreLater(Player player, Session session) {
        int token = session.token;
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
            if (session.token != token || session.current != null || !session.placed) {
                return;
            }
            session.placed = false;
            if (!player.isOnline()) {
                return;
            }
            restore(player, session, session.x);
            restore(player, session, session.x + 1);
        }, 12);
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
     * A click on a slot of the window arrives as an inventory transaction whose raw action carries the exact
     * window id and slot. Close packets of the client are looked at here too (swallowCloseConfirmation).
     */
    @EventHandler
    public void onPacketReceive(DataPacketReceiveEvent event) {
        if (event.getPacket() instanceof ContainerClosePacket closed) {
            swallowCloseConfirmation(event, closed);
            if (!event.isCancelled()) {
                closeGhost(event.getPlayer(), closed);
            }
            return;
        }
        if (!(event.getPacket() instanceof InventoryTransactionPacket packet)
                || (packet.transactionType != InventoryTransactionPacket.TYPE_NORMAL
                && packet.transactionType != InventoryTransactionPacket.TYPE_MISMATCH)) {
            return;
        }
        Player player = event.getPlayer();
        ChestWindow window = window(player);
        if (window == null) {
            return;
        }
        int windowId = player.getWindowId(window);
        if (windowId < 0) {
            return;
        }
        for (NetworkInventoryAction action : packet.actions) {
            if (action == null
                    || action.sourceType != NetworkInventoryAction.SOURCE_CONTAINER
                    || action.windowId != windowId
                    || action.inventorySlot < 0
                    || action.inventorySlot >= ChestWindow.SIZE) {
                continue;
            }
            // Never let a window item move into the player's inventory: the slot action is consumed
            // and the button runs.
            event.setCancelled();
            click(player, window, action.inventorySlot);
            return;
        }
    }

    /**
     * After the server closed the window the client sends a ContainerClosePacket for that window id (some
     * 1.21+ clients send -1). The window is gone by then, so Nukkit-MOT would reply with a close packet marked
     * "response" that the client never asked for. The confirmation needs no reply, so it is dropped here.
     */
    private void swallowCloseConfirmation(DataPacketReceiveEvent event, ContainerClosePacket packet) {
        Session session = sessions.get(event.getPlayer().getUniqueId());
        if (debug) {
            plugin.getLogger().info("[debug] ContainerClose от " + event.getPlayer().getName() + ": window=" + packet.windowId
                    + " serverInitiated=" + packet.wasServerInitiated + " type=" + packet.type
                    + " ждём подтверждения=" + (session == null ? "[]" : session.serverClosed.keySet()));
        }
        if (session == null || session.serverClosed.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        session.serverClosed.values().removeIf(until -> until < now);
        // An exact window id is the confirmation of our close. The id -1 is taken for one only in the first
        // second and a half, so that a later close of a real window is never eaten by mistake.
        Integer key = null;
        if (session.serverClosed.containsKey(packet.windowId)) {
            key = packet.windowId;
        } else if (packet.windowId == -1) {
            for (Map.Entry<Integer, Long> entry : session.serverClosed.entrySet()) {
                if (entry.getValue() - now > 8_500L) {
                    key = entry.getKey();
                    break;
                }
            }
        }
        if (key != null) {
            session.serverClosed.remove(key);
            event.setCancelled();
        }
    }

    /**
     * The client closes a container with window id -1 now and then; Nukkit-MOT answers that but keeps the window
     * open on the server, so the next /command would find a "ghost" window. The ghost is closed here.
     */
    private void closeGhost(Player player, ContainerClosePacket packet) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current == null || packet.windowId != -1
                || System.currentTimeMillis() - session.openedAt < 1500L) {
            return;
        }
        ChestWindow window = session.current;
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
            if (session.current == window && player.isOnline()) {
                if (debug) {
                    plugin.getLogger().info("[debug] клиент закрыл окно " + player.getName() + " с id -1, закрываю на сервере");
                }
                session.current = null;
                closeServerWindow(player, window);
            }
        }, 2);
    }

    @EventHandler
    public void onTransaction(InventoryTransactionEvent event) {
        for (InventoryAction action : event.getTransaction().getActionList()) {
            if (!(action instanceof SlotChangeAction slotAction)
                    || !(slotAction.getInventory() instanceof ChestWindow window)
                    || window.owner != this) {
                continue;
            }
            event.setCancelled();
            Player player = event.getTransaction().getSource();
            if (player != null) {
                click(player, window, slotAction.getSlot());
            }
            return;
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof ChestWindow window) || window.owner != this) {
            return;
        }
        event.setCancelled();
        Player player = event.getPlayer();
        if (player != null) {
            click(player, window, event.getSlot());
        }
    }

    private void click(Player player, ChestWindow window, int slot) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current != window) {
            return;
        }
        ChestWindow.Button button = window.buttonAt(slot);
        if (button == null || button.click() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - session.lastClick < 250L) {
            return; // one physical click can reach several handlers; a double click must not act twice
        }
        session.lastClick = now;
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
            if (player.isOnline() && session.current == window) {
                button.click().run(player);
            }
        }, 1);
    }

    /** Window items are decoration: they cannot be thrown out of the window either. */
    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (ChestIcons.isMarked(event.getItem())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    /** Last line of defence: anything with the window marker is removed from the player's inventory. */
    private void removeWindowItems(Player player) {
        if (!player.isOnline()) {
            return;
        }
        for (Map.Entry<Integer, Item> entry : player.getInventory().getContents().entrySet()) {
            if (ChestIcons.isMarked(entry.getValue())) {
                player.getInventory().clear(entry.getKey());
            }
        }
        if (ChestIcons.isMarked(player.getCursorInventory().getItem(0))) {
            player.getCursorInventory().clear(0);
        }
    }
}
