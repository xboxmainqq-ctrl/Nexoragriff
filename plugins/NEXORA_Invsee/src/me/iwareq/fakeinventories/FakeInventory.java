package me.iwareq.fakeinventories;

import cn.nukkit.Player;
import cn.nukkit.inventory.BaseInventory;
import cn.nukkit.inventory.InventoryType;
import me.iwareq.fakeinventories.util.ItemHandler;

/**
 * Compile-time API signature for FakeInventories.
 * This stub is excluded from the final JAR; runtime uses the real dependency.
 */
public class FakeInventory extends BaseInventory {
    private final String title;
    @SuppressWarnings("unused")
    private ItemHandler defaultItemHandler;

    public FakeInventory(InventoryType type, String title) {
        super(null, type);
        this.title = title == null ? type.getDefaultTitle() : title;
    }

    public void setDefaultItemHandler(ItemHandler handler) {
        this.defaultItemHandler = handler;
    }

    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public void onOpen(Player player) {
        // Compile-only stub. The runtime FakeInventories plugin provides the real implementation.
    }

    @Override
    public void onClose(Player player) {
        // Compile-only stub. The runtime FakeInventories plugin provides the real implementation.
    }
}
