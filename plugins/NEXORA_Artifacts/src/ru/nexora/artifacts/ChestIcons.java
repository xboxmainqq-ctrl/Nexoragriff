package ru.nexora.artifacts;

import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;

/** Builds the items of a chest window. Every window item carries a marker so it can never leave the window. */
final class ChestIcons {
    static final String MARK = "nexora_chest";

    private ChestIcons() {
    }

    /** An item by its Bedrock name, with the numeric id as a fallback. */
    static Item named(String name, int legacyId, int legacyMeta) {
        try {
            Item item = Item.fromString(name);
            if (item != null && !item.isNull()) {
                item = item.clone();
                item.setCount(1);
                return item;
            }
        } catch (RuntimeException ignored) {
            // falls back to the numeric id below
        }
        return numeric(legacyId, legacyMeta);
    }

    /** An item by the numeric id and meta; air when the id is unknown. */
    static Item numeric(int id, int meta) {
        try {
            return Item.get(id, Math.max(0, meta), 1);
        } catch (RuntimeException error) {
            return Item.get(0, 0, 0);
        }
    }

    static boolean valid(Item item) {
        return item != null && item.getId() != 0 && !item.isNull();
    }

    /** Renamed copy of an icon with a lore; the name starts with a reset code so it is not italic. */
    static Item make(Item icon, String name, String... lore) {
        Item item = icon.clone();
        item.setCount(1);
        item.setCustomName("§r" + name);
        if (lore.length > 0) {
            item.setLore(lore);
        }
        return mark(item);
    }

    static Item mark(Item item) {
        CompoundTag tag = item.hasCompoundTag() ? item.getNamedTag() : new CompoundTag();
        tag.putByte(MARK, 1);
        item.setNamedTag(tag);
        return item;
    }

    static boolean isMarked(Item item) {
        return item != null && item.hasCompoundTag() && item.getNamedTag().contains(MARK);
    }

    static Item frame() {
        return named("minecraft:gray_stained_glass_pane", 160, 7);
    }

    static Item emeraldBlock() {
        return named("minecraft:emerald_block", 133, 0);
    }

    static Item gold() {
        return named("minecraft:gold_ingot", 266, 0);
    }

    static Item arrow() {
        return named("minecraft:arrow", 262, 0);
    }

    static Item barrier() {
        return named("minecraft:barrier", 416, 0);
    }

    static Item paper() {
        return named("minecraft:paper", 339, 0);
    }

    static Item greenPane() {
        return named("minecraft:lime_stained_glass_pane", 160, 5);
    }

    static Item redPane() {
        return named("minecraft:red_stained_glass_pane", 160, 14);
    }
}
