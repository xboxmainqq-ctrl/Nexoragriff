package ru.nexora.seller;

import cn.nukkit.Player;
import cn.nukkit.inventory.ContainerInventory;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.item.Item;
import cn.nukkit.network.protocol.ContainerOpenPacket;

import java.util.Arrays;

/**
 * The shop window: a double chest with 54 slots (6 rows of 9). It stays open while the player moves between
 * the main page and the departments; the pages are swapped inside the window, so nothing is closed and
 * opened again on the way. Slots are written with "logical" numbers, row by row from the top left; if the
 * client shows the two halves of the chest the other way round, "menu.swap-halves" turns them over.
 */
final class SellerMenu extends ContainerInventory {
    static final int SIZE = 54;

    private final NexoraSeller plugin;
    private final String windowTitle;
    private final Button[] buttons = new Button[SIZE];
    /** The department shown now, or null for the main page. */
    PriceBook.Category category;
    boolean secretPage;
    int page;

    SellerMenu(NexoraSeller plugin, String title) {
        super(null, InventoryType.DOUBLE_CHEST);
        this.plugin = plugin;
        this.windowTitle = title;
    }

    @Override
    public String getTitle() {
        return windowTitle;
    }

    private int physical(int logical) {
        return plugin.swapHalves() ? (logical + 27) % SIZE : logical;
    }

    /** Empties the window before a page is drawn (nothing is sent yet). */
    void reset() {
        Arrays.fill(buttons, null);
        for (int slot = 0; slot < SIZE; slot++) {
            clear(slot, false);
        }
    }

    void set(int logicalSlot, Item item, Click click) {
        if (logicalSlot < 0 || logicalSlot >= SIZE) {
            return;
        }
        int slot = physical(logicalSlot);
        buttons[slot] = new Button(item, click);
        setItem(slot, item, false);
    }

    boolean isFree(int logicalSlot) {
        return buttons[physical(logicalSlot)] == null;
    }

    Button buttonAt(int slot) {
        return slot >= 0 && slot < SIZE ? buttons[slot] : null;
    }

    /** Gray glass in every slot that is still free. */
    void fillFrame() {
        for (int slot = 0; slot < SIZE; slot++) {
            if (isFree(slot)) {
                set(slot, Icons.make(Icons.frame(), "§8 "), null);
            }
        }
    }

    @Override
    public void onOpen(Player player) {
        // ContainerInventory.onOpen() would announce the window at x=y=z=0; the client needs the position
        // of the fake chests, so the open packet is built here (the viewer bookkeeping is the same).
        viewers.add(player);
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
        plugin.draw(player, this);
    }

    @Override
    public void onClose(Player player) {
        // ContainerInventory.onClose() sends the ContainerClosePacket the client expects: marked "server
        // initiated" when the plugin closes the window, and as the answer when the client closed it.
        super.onClose(player);
        plugin.onWindowClosed(player, this);
    }
}
