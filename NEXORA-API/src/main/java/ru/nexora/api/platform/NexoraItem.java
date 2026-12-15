package ru.nexora.api.platform;

import java.util.List;

/** Immutable portable item stack descriptor, including optional NEXORA identity metadata. */
public record NexoraItem(
        int id,
        int data,
        int amount,
        String customId,
        String customName,
        List<String> lore
) {
    public NexoraItem(int id, int data, int amount) {
        this(id, data, amount, null, null, List.of());
    }

    public NexoraItem {
        if (id < 0) throw new IllegalArgumentException("Item id cannot be negative");
        if (data < 0) throw new IllegalArgumentException("Item data cannot be negative");
        if (amount < 0) throw new IllegalArgumentException("Item amount cannot be negative");
        if (customId != null && !customId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("Custom item id must use namespace:path format");
        }
        lore = lore == null ? List.of() : List.copyOf(lore);
    }

    public boolean isEmpty() {
        return id == 0 || amount == 0;
    }

    public boolean isCustom() {
        return customId != null;
    }
}
