package ru.nexora.seller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The price list: departments with items and a price for one piece. No Nukkit classes here, so the
 * rules (key parsing, "exact meta beats any meta", price caps) are checked by a plain Java test.
 *
 * An item is written as "id" (any meta) or "id:meta" (that variant only); the exact record wins.
 */
final class PriceBook {
    /** One sellable item. meta is -1 when the record covers every meta of the id. */
    static final class Entry {
        final String key;
        final int id;
        final int meta;
        final String name;
        final int price;
        final Category category;

        Entry(String key, int id, int meta, String name, int price, Category category) {
            this.key = key;
            this.id = id;
            this.meta = meta;
            this.name = name;
            this.price = price;
            this.category = category;
        }
    }

    /** A department of the shop window. */
    static final class Category {
        final String id;
        final String title;
        final String description;
        final String icon;
        final List<Entry> entries = new ArrayList<>();

        Category(String id, String title, String description, String icon) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.icon = icon;
        }
    }

    private final List<Category> categories;
    private final Map<Long, Entry> exact = new HashMap<>();
    private final Map<Integer, Entry> any = new HashMap<>();

    private PriceBook(List<Category> categories) {
        this.categories = categories;
        for (Category category : categories) {
            for (Entry entry : category.entries) {
                if (entry.meta < 0) {
                    any.put(entry.id, entry);
                } else {
                    exact.put(pack(entry.id, entry.meta), entry);
                }
            }
        }
    }

    List<Category> categories() {
        return categories;
    }

    /** The record for an item, or null when the shop does not buy it. */
    Entry find(int id, int meta) {
        Entry entry = exact.get(pack(id, meta));
        return entry != null ? entry : any.get(id);
    }

    int size() {
        return exact.size() + any.size();
    }

    private static long pack(int id, int meta) {
        return ((long) id << 32) | (meta & 0xFFFFFFFFL);
    }

    /** A parsed key: id and meta (-1 for any). Returns null for an invalid key. */
    static int[] parseKey(String key) {
        if (key == null) {
            return null;
        }
        String[] parts = key.trim().split(":");
        try {
            if (parts.length == 1) {
                return new int[]{Integer.parseInt(parts[0]), -1};
            }
            if (parts.length == 2) {
                int meta = Integer.parseInt(parts[1]);
                return meta < 0 ? null : new int[]{Integer.parseInt(parts[0]), meta};
            }
        } catch (NumberFormatException ignored) {
            // invalid key, handled below
        }
        return null;
    }

    static Builder builder() {
        return new Builder();
    }

    /** Collects departments and items; add() returns a warning text for a bad record, or null. */
    static final class Builder {
        private final Map<String, Category> categories = new LinkedHashMap<>();
        private final Map<String, String> seen = new HashMap<>();

        Builder category(String id, String title, String description, String icon) {
            categories.put(id, new Category(id, title, description, icon));
            return this;
        }

        String add(String categoryId, String key, String name, int price) {
            Category category = categories.get(categoryId);
            if (category == null) {
                return "нет отдела " + categoryId;
            }
            int[] parsed = parseKey(key);
            if (parsed == null) {
                return "неверный ключ \"" + key + "\" в отделе " + categoryId;
            }
            if (price <= 0) {
                return "цена \"" + key + "\" должна быть больше нуля";
            }
            String normalized = parsed[1] < 0 ? String.valueOf(parsed[0]) : parsed[0] + ":" + parsed[1];
            String earlier = seen.putIfAbsent(normalized, categoryId);
            if (earlier != null) {
                return "предмет \"" + key + "\" уже есть в отделе " + earlier;
            }
            category.entries.add(new Entry(normalized, parsed[0], parsed[1], name, price, category));
            return null;
        }

        PriceBook build() {
            return new PriceBook(new ArrayList<>(categories.values()));
        }
    }
}
