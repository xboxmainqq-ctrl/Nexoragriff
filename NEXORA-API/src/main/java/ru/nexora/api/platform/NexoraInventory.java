package ru.nexora.api.platform;

/** Platform-neutral inventory operations. Slot indices are zero-based. */
public interface NexoraInventory {
    int getSize();
    NexoraItem getItem(int slot);
    boolean setItem(int slot, NexoraItem item);
    void clear();
}
