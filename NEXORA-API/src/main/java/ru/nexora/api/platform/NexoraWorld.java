package ru.nexora.api.platform;

import ru.nexora.api.service.NexoraService;

/** Platform-neutral operations for a loaded world. */
public interface NexoraWorld extends NexoraService {
    String getName();
    String getFolderName();
    int getMinHeight();
    int getMaxHeight();
    NexoraBlock getBlockAt(int x, int y, int z);
    boolean setBlockAt(int x, int y, int z, int blockId, int data);
    default NexoraBlock getBlockAt(NexoraLocation location) {
        if (!getName().equalsIgnoreCase(location.worldName())) {
            throw new IllegalArgumentException("Location belongs to another world");
        }
        return getBlockAt(location.blockX(), location.blockY(), location.blockZ());
    }
}
