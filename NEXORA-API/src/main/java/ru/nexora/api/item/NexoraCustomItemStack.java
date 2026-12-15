package ru.nexora.api.item;

import java.util.Objects;
import ru.nexora.api.platform.NexoraItem;

/** Immutable logical stack of a registered NEXORA item. */
public record NexoraCustomItemStack(NexoraItemDefinition definition, int amount) {
    public NexoraCustomItemStack {
        Objects.requireNonNull(definition, "definition");
        if (amount < 1 || amount > definition.maxStackSize()) {
            throw new IllegalArgumentException(
                    "Amount must be between 1 and " + definition.maxStackSize());
        }
    }

    /** Returns the vanilla base stack used by the current platform adapter. */
    public NexoraItem asBaseItem() {
        return new NexoraItem(
                definition.baseItem().id(),
                definition.baseItem().data(),
                amount
        );
    }

    public String id() {
        return definition.id();
    }
}
