package ru.nexora.menus;

import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;

/** Builds the items of the menus. Every menu item carries a marker so it can never leave the menu. */
final class Items {
    static final String MARK = "nexora_menu";

    private Items() {
    }

    /** An item by its Bedrock name, with the old numeric id as a fallback. */
    static Item stack(String name, int legacyId, int legacyMeta) {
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
        return Item.get(legacyId, legacyMeta, 1);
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

    /** Adds the marker and keeps every other tag (for example the enchantments). */
    static Item mark(Item item) {
        CompoundTag tag = item.hasCompoundTag() ? item.getNamedTag() : new CompoundTag();
        tag.putByte(MARK, 1);
        item.setNamedTag(tag);
        return item;
    }

    /** Gives an item the enchantment glint without a visible enchantment name (an unknown enchantment id). */
    static Item glint(Item item) {
        Item copy = item.clone();
        CompoundTag tag = copy.hasCompoundTag() ? copy.getNamedTag() : new CompoundTag();
        cn.nukkit.nbt.tag.ListTag<CompoundTag> ench = new cn.nukkit.nbt.tag.ListTag<>("ench");
        ench.add(new CompoundTag().putShort("id", 255).putShort("lvl", 1));
        tag.putList(ench);
        copy.setNamedTag(tag);
        return copy;
    }

    static boolean isMarked(Item item) {
        return item != null && item.hasCompoundTag() && item.getNamedTag().contains(MARK);
    }

    // ---- icons ----

    static Item frame() {
        return stack("minecraft:gray_stained_glass_pane", 160, 7);
    }

    static Item star() {
        return stack("minecraft:nether_star", 399, 0);
    }

    static Item chest() {
        return stack("minecraft:chest", 54, 0);
    }

    static Item emerald() {
        return stack("minecraft:emerald", 388, 0);
    }

    static Item gold() {
        return stack("minecraft:gold_ingot", 266, 0);
    }

    static Item bed() {
        return stack("minecraft:red_bed", 355, 0);
    }

    static Item pearl() {
        return stack("minecraft:ender_pearl", 368, 0);
    }

    static Item compass() {
        return stack("minecraft:compass", 345, 0);
    }

    static Item banner() {
        return stack("minecraft:white_banner", 446, 0);
    }

    static Item head() {
        return stack("minecraft:player_head", 397, 3);
    }

    static Item arrow() {
        return stack("minecraft:arrow", 262, 0);
    }

    static Item barrier() {
        return stack("minecraft:barrier", 416, 0);
    }

    static Item paper() {
        return stack("minecraft:paper", 339, 0);
    }

    static Item nameTag() {
        return stack("minecraft:name_tag", 421, 0);
    }

    static Item redstone() {
        return stack("minecraft:redstone", 331, 0);
    }
}
