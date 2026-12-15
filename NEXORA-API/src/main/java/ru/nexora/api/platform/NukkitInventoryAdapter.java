package ru.nexora.api.platform;

import cn.nukkit.inventory.Inventory;
import cn.nukkit.item.Item;

/** Internal adapter for a Nukkit inventory. */
final class NukkitInventoryAdapter implements NexoraInventory {
    private final Inventory inventory;

    NukkitInventoryAdapter(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override public int getSize() { return inventory.getSize(); }

    @Override
    public NexoraItem getItem(int slot) {
        checkSlot(slot);
        Item item = inventory.getItem(slot);
        if (item == null || item.isNull()) return new NexoraItem(0, 0, 0);
        return new NexoraItem(item.getId(), item.getDamage(), item.getCount());
    }

    @Override
    public boolean setItem(int slot, NexoraItem item) {
        checkSlot(slot);
        if (item == null) throw new IllegalArgumentException("item cannot be null");
        if (item.isEmpty()) return inventory.setItem(slot, Item.get(0, 0, 0));
        return inventory.setItem(slot, Item.get(item.id(), item.data(), item.amount()));
    }

    @Override public void clear() { inventory.clearAll(); }

    private void checkSlot(int slot) {
        if (slot < 0 || slot >= inventory.getSize()) {
            throw new IndexOutOfBoundsException("Inventory slot " + slot + " outside 0.." + (inventory.getSize() - 1));
        }
    }
}
