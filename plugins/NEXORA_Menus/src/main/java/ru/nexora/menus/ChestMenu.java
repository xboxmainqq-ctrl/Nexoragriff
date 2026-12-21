package ru.nexora.menus;

import cn.nukkit.Player;
import cn.nukkit.inventory.BaseInventory;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.item.Item;
import cn.nukkit.network.protocol.ContainerOpenPacket;

/**
 * One window of the menu: a double chest with 54 slots (6 rows of 9). Every slot holds a Button.
 * Slots are written with "logical" numbers, row by row from the top left; if the client shows the
 * two halves of the chest the other way round, "swap-halves" in config.yml turns them over.
 */
final class ChestMenu extends BaseInventory {
    static final int SIZE = 54;

    private final NexoraMenus plugin;
    private final String menuTitle;
    private final Button[] buttons = new Button[SIZE];

    ChestMenu(NexoraMenus plugin, String title) {
        super(null, InventoryType.DOUBLE_CHEST);
        this.plugin = plugin;
        this.menuTitle = title;
    }

    @Override
    public String getTitle() {
        return menuTitle;
    }

    /** Slot as the client numbers it. */
    private int physical(int logical) {
        return plugin.swapHalves() ? (logical + 27) % SIZE : logical;
    }

    /** Puts an item into a slot; click is null for decoration. */
    void set(int logicalSlot, Item item, Click click) {
        if (logicalSlot < 0 || logicalSlot >= SIZE) {
            return;
        }
        int slot = physical(logicalSlot);
        buttons[slot] = new Button(item, click);
        setItem(slot, item);
    }

    /** The button in a slot as the client numbers it, or null. */
    Button buttonAt(int slot) {
        return slot >= 0 && slot < SIZE ? buttons[slot] : null;
    }

    boolean isEmptySlot(int logicalSlot) {
        return buttons[physical(logicalSlot)] == null;
    }

    /** Gray glass around the window (the first and last row, the first and last column). */
    void frame() {
        for (int slot = 0; slot < SIZE; slot++) {
            if (slot < 9 || slot >= 45 || slot % 9 == 0 || slot % 9 == 8) {
                set(slot, Items.make(Items.frame(), "§8 "), null);
            }
        }
    }

    @Override
    public void onOpen(Player player) {
        super.onOpen(player);
        Session session = plugin.session(player);
        if (session == null) {
            return;
        }
        ContainerOpenPacket open = new ContainerOpenPacket();
        open.windowId = player.getWindowId(this);
        open.type = getType().getNetworkType();
        open.x = session.x;
        open.y = session.y;
        open.z = session.z;
        player.dataPacket(open);
        sendContents(player);
    }

    @Override
    public void onClose(Player player) {
        // Player.removeWindow() sends the server-initiated close packet itself.
        // If the client closed the container, its close packet has already arrived.
        // Do not send a second ContainerClosePacket from this callback.
        super.onClose(player);
        plugin.onMenuClosed(player, this);
    }
}
