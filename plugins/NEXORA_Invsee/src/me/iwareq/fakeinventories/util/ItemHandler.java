package me.iwareq.fakeinventories.util;

import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.item.Item;

/**
 * Compile-time API signature for the required FakeInventories plugin.
 * This stub is excluded from the final JAR; the real class is supplied by the
 * hard dependency declared in plugin.yml.
 */
@FunctionalInterface
public interface ItemHandler {
    void handle(Item item, InventoryTransactionEvent event);
}
