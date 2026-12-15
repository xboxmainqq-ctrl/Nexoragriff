package ru.nexora.api.platform;

/** Read-only, platform-neutral block snapshot. */
public record NexoraBlock(int id, int data, String name) {
    public NexoraBlock {
        if (id < 0) throw new IllegalArgumentException("Block id cannot be negative");
        if (data < 0) throw new IllegalArgumentException("Block data cannot be negative");
        name = name == null ? "unknown" : name;
    }
}
