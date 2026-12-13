package ru.nexora.worldgen;

import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.blockentity.BlockEntityChest;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.item.Item;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;

import java.util.Random;

/**
 * Fills only chests placed at deterministic NEXORA structure loot positions.
 * Loot is generated on first opening, when the chest block entity is available.
 */
public final class StructureLootListener implements Listener {
    public StructureLootListener() {}

    @EventHandler
    public void onChestOpen(PlayerInteractEvent event) {
        if (event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        if (event.getBlock() == null || event.getBlock().getId() != 54) return;
        Level level = event.getPlayer().getLevel();
        int x = event.getBlock().getFloorX();
        int y = event.getBlock().getFloorY();
        int z = event.getBlock().getFloorZ();
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        int localX = x & 15;
        int localZ = z & 15;
        int type = structureType(level.getSeed(), chunkX, chunkZ);
        if (type == 0) return;

        int structureY = structureY(level.getSeed(), chunkX, chunkZ);
        if (y != structureY + 1 || !isLootPosition(type, localX, localZ)) return;

        BlockEntity blockEntity = level.getBlockEntity(new Vector3(x, y, z));
        if (!(blockEntity instanceof BlockEntityChest chest)) return;
        if (chest.hasName()) return;

        chest.setName(type == 1 ? "§6Тайник подземной деревни"
                : type == 2 ? "§dРеликварий древнего святилища" : "§6Шахтный запас");
        Random random = new Random(level.getSeed() ^ ((long) x * 341873128712L)
                ^ ((long) y * 132897987541L) ^ ((long) z * 42317861L));
        fillLoot(chest, type, random);
        chest.setDirty();
        event.getPlayer().sendTip("§6Найден тайник NEXORA!");
    }

    private static boolean isLootPosition(int type, int x, int z) {
        if (type == 1) {
            // Four cottage caches and four market-stall supply chests.
            return (x == 2 || x == 10) && (z == 2 || z == 10)
                    || (x == 12 && (z == 3 || z == 11))
                    || (x == 7 && (z == 3 || z == 11))
                    || ((x == 3 || x == 11) && z == 7);
        }
        if (type == 2) {
            return (x == 5 || x == 10) && z == 8;
        }
        return (x == 7 && z == 9) || (x == 4 && (z == 6 || z == 9))
                || ((x == 6 || x == 10) && (z == 6 || z == 9));
    }

    private static int structureType(long seed, int chunkX, int chunkZ) {
        long hash = hash(chunkX, 0, chunkZ, seed ^ 0x6A09E667F3BCC909L);
        int roll = (int) ((hash & Long.MAX_VALUE) % 240L);
        return roll == 0 ? 1 : (roll <= 2 ? 2 : (roll <= 7 ? 3 : 0));
    }

    private static int structureY(long seed, int chunkX, int chunkZ) {
        long hash = hash(chunkX, 0, chunkZ, seed ^ 0x6A09E667F3BCC909L);
        return 22 + (int) ((hash >>> 9) & 15L);
    }

    private static long hash(int x, int y, int z, long salt) {
        long h = salt + x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL
                + z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static void fillLoot(BlockEntityChest chest, int type, Random random) {
        int rolls = type == 2 ? 7 + random.nextInt(3) : type == 3 ? 5 + random.nextInt(3) : 4 + random.nextInt(3);
        for (int i = 0; i < rolls; i++) {
            int roll = random.nextInt(100);
            if (type == 1) {
                if (roll < 25) add(chest, 265, 1 + random.nextInt(4));
                else if (roll < 43) add(chest, 263, 3 + random.nextInt(6));
                else if (roll < 58) add(chest, 297, 2 + random.nextInt(4));
                else if (roll < 72) add(chest, 266, 1 + random.nextInt(3));
                else if (roll < 84) add(chest, 388, 1 + random.nextInt(2));
                else if (roll < 94) add(chest, 322, 1);
                else add(chest, 257, 1);
            } else if (type == 3) {
                if (roll < 24) add(chest, 265, 2 + random.nextInt(6));
                else if (roll < 42) add(chest, 266, 1 + random.nextInt(4));
                else if (roll < 58) add(chest, 331, 4 + random.nextInt(9));
                else if (roll < 72) add(chest,  coalOrRedstone(), 3 + random.nextInt(6));
                else if (roll < 84) add(chest, 257, 1);
                else if (roll < 94) add(chest, 264, 1 + random.nextInt(2));
                else add(chest, 329, 1);
            } else {
                if (roll < 18) add(chest, 264, 1 + random.nextInt(3));
                else if (roll < 34) add(chest, 388, 2 + random.nextInt(3));
                else if (roll < 48) add(chest, 266, 3 + random.nextInt(6));
                else if (roll < 61) add(chest, 322, 1);
                else if (roll < 73) add(chest, 368, 1 + random.nextInt(3));
                else if (roll < 84) add(chest, 403, 1);
                else if (roll < 93) add(chest, 276, 1);
                else add(chest, 57, 1);
            }
        }
        // Every shrine cache gets a guaranteed premium reward.
        if (type == 2) add(chest, random.nextBoolean() ? 264 : 322, 1);
    }

    private static int coalOrRedstone() {
        return 263;
    }

    private static void add(BlockEntityChest chest, int itemId, int count) {
        chest.getInventory().addItem(Item.get(itemId, 0, count));
    }
}
