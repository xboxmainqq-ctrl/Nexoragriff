package ru.nexora.api.platform;

/** Immutable portable item stack descriptor. */
public record NexoraItem(int id, int data, int amount) {
    public NexoraItem {
        if (id < 0) throw new IllegalArgumentException("Item id cannot be negative");
        if (data < 0) throw new IllegalArgumentException("Item data cannot be negative");
        if (amount < 0) throw new IllegalArgumentException("Item amount cannot be negative");
    }

    public boolean isEmpty() {
        return id == 0 || amount == 0;
    }
}
