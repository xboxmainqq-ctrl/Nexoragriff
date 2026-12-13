package ru.nexora.arena;

/** Числовые идентификаторы блоков (классические, как в остальных плагинах NEXORA). */
final class B {
    private B() {}

    static final int AIR = 0, STONE = 1, GRASS = 2, DIRT = 3, COBBLE = 4, PLANKS = 5, SAPLING = 6,
            WATER = 9, SAND = 12, GRAVEL = 13, LOG = 17, LEAVES = 18, GLASS = 20,
            WOOL = 35, DANDELION = 37, POPPY = 38, TORCH = 50, OAK_STAIRS = 53, CHEST = 54,
            CRAFTING = 58, WHEAT = 59, FARMLAND = 60, FURNACE = 61, LADDER = 65, COBBLE_STAIRS = 67,
            WOOD_PLATE = 72, STONE_SLAB_DOUBLE = 43, STONE_SLAB = 44, BRICK = 45, BOOKSHELF = 47,
            MOSSY = 48, FENCE = 85, GLOWSTONE = 89, STONE_BRICK = 98, IRON_BARS = 101,
            BRICK_STAIRS = 108, STONE_BRICK_STAIRS = 109, SANDSTONE_STAIRS = 128,
            FENCE_GATE = 107, CAULDRON = 118, WOOD_SLAB_DOUBLE = 157, WOOD_SLAB = 158,
            SPRUCE_STAIRS = 134, BIRCH_STAIRS = 135, COBBLE_WALL = 139, ANVIL = 145,
            QUARTZ = 155, QUARTZ_STAIRS = 156, TERRACOTTA = 159, ACACIA_STAIRS = 163,
            DARK_OAK_STAIRS = 164, LOG2 = 162,  HAY = 170, CARPET = 171, SEA_LANTERN = 169,
            GRASS_PATH = 198, TALL_GRASS = 31, SANDSTONE = 24, NETHERRACK = 87;

    // Цвета шерсти / глины (meta)
    static final int WHITE = 0, ORANGE = 1, YELLOW = 4, LIME = 5, GRAY = 7, LGRAY = 8,
            BLUE = 11, BROWN = 12, GREEN = 13, RED = 14, BLACK = 15;

    // Породы дерева (meta досок, брёвен, ограды, плит)
    static final int OAK = 0, SPRUCE = 1, BIRCH = 2, JUNGLE = 3, ACACIA = 4, DARK_OAK = 5;
}
