package ru.nexora.api.gui;

import ru.nexora.api.platform.NexoraItem;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** A display item and optional action inside a virtual NEXORA menu. */
public final class NexoraMenuButton {
    private final NexoraItem item;
    private final String name;
    private final List<String> lore;
    private final Consumer<NexoraMenuClick> clickHandler;

    private NexoraMenuButton(Builder builder) {
        this.item = Objects.requireNonNull(builder.item, "item");
        this.name = builder.name;
        this.lore = List.copyOf(builder.lore);
        this.clickHandler = builder.clickHandler;
    }

    public static Builder builder(NexoraItem item) {
        return new Builder(item);
    }

    public NexoraItem item() { return item; }
    public String name() { return name; }
    public List<String> lore() { return lore; }

    public void handleClick(NexoraMenuClick event) {
        if (clickHandler != null) {
            clickHandler.accept(event);
        }
    }

    public static final class Builder {
        private final NexoraItem item;
        private String name;
        private List<String> lore = List.of();
        private Consumer<NexoraMenuClick> clickHandler;

        private Builder(NexoraItem item) {
            this.item = Objects.requireNonNull(item, "item");
            if (item.isEmpty()) {
                throw new IllegalArgumentException("Menu button item must not be empty");
            }
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder lore(String... lines) {
            this.lore = lines == null ? List.of() : List.of(lines.clone());
            return this;
        }

        public Builder onClick(Consumer<NexoraMenuClick> handler) {
            this.clickHandler = handler;
            return this;
        }

        public NexoraMenuButton build() {
            return new NexoraMenuButton(this);
        }
    }
}
