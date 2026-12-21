package ru.nexora.api.item;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import ru.nexora.api.platform.NexoraItem;

/**
 * Platform-neutral definition of a NEXORA custom item.
 *
 * The base item is the vanilla Bedrock item used as its client-side visual.
 * This definition does not allocate a new Bedrock item identifier.
 */
public record NexoraItemDefinition(
        String id,
        NexoraItem baseItem,
        String displayName,
        List<String> lore,
        int maxStackSize
) {
    private static final Pattern ID_PATTERN =
            Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public NexoraItemDefinition {
        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Item id must use namespace:path format");
        }
        Objects.requireNonNull(baseItem, "baseItem");
        if (baseItem.isEmpty()) {
            throw new IllegalArgumentException("Base item must not be empty");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Display name must not be blank");
        }
        lore = lore == null ? List.of() : List.copyOf(lore);
        if (maxStackSize < 1 || maxStackSize > 64) {
            throw new IllegalArgumentException("Max stack size must be between 1 and 64");
        }
    }
}
