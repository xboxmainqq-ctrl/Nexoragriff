package ru.nexora.api.platform;

import cn.nukkit.block.Block;
import cn.nukkit.level.Level;

/** Nukkit-MOT world adapter; Nukkit classes do not leak through the public API. */
final class NukkitWorldAdapter implements NexoraWorld {
    private final Level level;

    NukkitWorldAdapter(Level level) {
        this.level = level;
    }

    @Override public String getName() { return level.getName(); }
    @Override public String getFolderName() { return level.getFolderName(); }
    @Override public int getMinHeight() { return level.getMinBlockY(); }
    @Override public int getMaxHeight() { return level.getMaxBlockY(); }

    @Override
    public NexoraBlock getBlockAt(int x, int y, int z) {
        if (y < getMinHeight() || y > getMaxHeight()) {
            throw new IllegalArgumentException("Y coordinate is outside world height");
        }
        Block block = level.getBlock(x, y, z);
        return new NexoraBlock(block.getId(), block.getDamage(), block.getName());
    }

    @Override
    public boolean setBlockAt(int x, int y, int z, int blockId, int data) {
        if (y < getMinHeight() || y > getMaxHeight()) return false;
        if (blockId < 0 || data < 0) return false;
        Block block = Block.get(blockId, data);
        return level.setBlock(x, y, z, block, false, true);
    }
}
