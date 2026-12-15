package ru.nexora.api.gui;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Mutable menu definition. The platform provider creates a per-player virtual inventory when opened. */
public final class NexoraMenu {
    private final int size;
    private final String title;
    private final Map<Integer, NexoraMenuButton> buttons = new HashMap<>();

    private NexoraMenu(int size, String title) {
        if (size != 27 && size != 54) {
            throw new IllegalArgumentException("Menu size must be 27 or 54 slots");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Menu title must not be blank");
        }
        this.size = size;
        this.title = title;
    }

    public static NexoraMenu create(int size, String title) {
        return new NexoraMenu(size, title);
    }

    public NexoraMenu setButton(int slot, NexoraMenuButton button) {
        if (slot < 0 || slot >= size) {
            throw new IndexOutOfBoundsException("Menu slot out of range: " + slot);
        }
        buttons.put(slot, Objects.requireNonNull(button, "button"));
        return this;
    }

    public NexoraMenu removeButton(int slot) {
        buttons.remove(slot);
        return this;
    }

    public int size() { return size; }
    public String title() { return title; }
    public NexoraMenuButton getButton(int slot) { return buttons.get(slot); }
    public Map<Integer, NexoraMenuButton> buttons() {
        return Collections.unmodifiableMap(buttons);
    }
}
