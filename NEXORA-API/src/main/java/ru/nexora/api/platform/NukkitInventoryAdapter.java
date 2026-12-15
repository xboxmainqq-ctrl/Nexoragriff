package ru.nexora.api.platform;

import cn.nukkit.inventory.Inventory;
import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;

/** Internal adapter for a Nukkit inventory. */
final class NukkitInventoryAdapter implements NexoraInventory {
    private static final String CUSTOM_ID_TAG = "nexora:item_id";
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

        CompoundTag tag = item.getNamedTag();
        String customId = tag == null ? null : tag.getString(CUSTOM_ID_TAG);
        if (customId != null && customId.isBlank()) customId = null;

        String customName = item.hasCustomName() ? item.getCustomName() : null;
        return new NexoraItem(
                item.getId(), item.getDamage(), item.getCount(),
                customId, customName, java.util.List.of()
        );
    }

    @Override
    public boolean setItem(int slot, NexoraItem descriptor) {
        checkSlot(slot);
        if (descriptor == null) throw new IllegalArgumentException("item cannot be null");
        if (descriptor.isEmpty()) return inventory.setItem(slot, Item.get(0, 0, 0));

        Item item = Item.get(descriptor.id(), descriptor.data(), descriptor.amount());
        if (descriptor.customName() != null) item.setCustomName(descriptor.customName());
        if (!descriptor.lore().isEmpty()) item.setLore(descriptor.lore().toArray(String[]::new));

        if (descriptor.customId() != null) {
            CompoundTag tag = item.getNamedTag();
            if (tag == null) tag = new CompoundTag();
            tag.putString(CUSTOM_ID_TAG, descriptor.customId());
            item.setNamedTag(tag);
        }
        return inventory.setItem(slot, item);
    }

    @Override public void clear() { inventory.clearAll(); }

    private void checkSlot(int slot) {
        if (slot < 0 || slot >= inventory.getSize()) {
            throw new IndexOutOfBoundsException(
                    "Inventory slot " + slot + " outside 0.." + (inventory.getSize() - 1));
        }
    }
}
