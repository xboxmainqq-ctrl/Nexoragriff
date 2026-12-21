package ru.nexora.artifacts;

import cn.nukkit.Player;
import cn.nukkit.inventory.ContainerInventory;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.item.Item;
import cn.nukkit.network.protocol.ContainerOpenPacket;

import java.util.Arrays;

/**
 * A chest window of 54 slots (a double chest, 6 rows of 9). It stays open while the page inside it changes:
 * the owner redraws the pages, nothing is closed and opened again on the way. Slots are written with
 * "logical" numbers, row by row from the top left; if the client shows the two halves of the chest the other
 * way round, the service option swap-halves turns them over.
 */
final class ChestWindow extends ContainerInventory {
    static final int SIZE = 54;

    /** What happens when a player clicks a button of the window. */
    @FunctionalInterface
    interface Click {
        void run(Player player);
    }

    /** An item of the window and its action; the action is null for decoration and information. */
    record Button(Item item, Click click) {
    }

    final ChestService owner;
    private final Button[] buttons = new Button[SIZE];
    /** Whatever the owner of the window wants to remember about the page that is shown. */
    Object state;

    ChestWindow(ChestService owner, Object state) {
        super(null, InventoryType.DOUBLE_CHEST);
        this.owner = owner;
        this.state = state;
    }

    @Override
    public String getTitle() {
        return owner.title();
    }

    private int physical(int logical) {
        return owner.swapHalves() ? (logical + 27) % SIZE : logical;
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
                set(slot, ChestIcons.make(ChestIcons.frame(), "§8 "), null);
            }
        }
    }

    @Override
    public void onOpen(Player player) {
        // ContainerInventory.onOpen() would announce the window at x=y=z=0; the client needs the position
        // of the fake chests, so the open packet is built here (the viewer bookkeeping is the same).
        viewers.add(player);
        ChestService.Session session = owner.session(player);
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
        owner.draw(player, this);
    }

    @Override
    public void onClose(Player player) {
        // ContainerInventory.onClose() sends the ContainerClosePacket the client expects: marked "server
        // initiated" when the plugin closes the window, and as the answer when the client closed it.
        super.onClose(player);
        owner.onWindowClosed(player, this);
    }
}
