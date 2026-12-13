package ru.nexora.artifacts;

import cn.nukkit.item.Item;
import cn.nukkit.plugin.PluginBase;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Skins: another look for the shop items. A skin is a theme (Glacier, Inferno, ...) that exists for swords, spheres,
 * talismans and potions. A skinned item is a custom item "nexora:sk_&lt;theme&gt;_&lt;type&gt;" that carries the same
 * "nxid" tag as the plain one, so every effect keeps working. Armor has no skins.
 * The custom items are generated into SkinItems by resource-packs/build/make_artifact_skins.py.
 */
final class Skins {
    /** NBT tag with the skin id on a skinned item. */
    static final String TAG = "nxskin";
    static final String PACK_FILE = "NEXORA_Artifact_Skins.mcpack";

    /** One theme. Keep the ids in step with THEMES in make_artifact_skins.py. */
    record Skin(String id, String name, String color, String rarity, int price) {
        String title() {
            return color + "§l" + name;
        }
    }

    private static final List<Skin> LIST = List.of(
            new Skin("glacier", "Ледник", "§b", "§9Редкий", 700),
            new Skin("inferno", "Инферно", "§6", "§9Редкий", 900),
            new Skin("toxin", "Токсин", "§a", "§5Эпический", 1200),
            new Skin("void", "Бездна", "§5", "§5Эпический", 1800),
            new Skin("solar", "Солнечное золото", "§e", "§6Легендарный", 2500));

    private static final Set<String> REGISTERED = new HashSet<>();

    private Skins() {
    }

    static List<Skin> all() {
        return LIST;
    }

    static Skin get(String id) {
        if (id == null) {
            return null;
        }
        for (Skin skin : LIST) {
            if (skin.id().equalsIgnoreCase(id)) {
                return skin;
            }
        }
        return null;
    }

    /** the item types that can wear a skin */
    static boolean supports(Catalog.Kind kind) {
        return suffix(kind) != null;
    }

    private static String suffix(Catalog.Kind kind) {
        switch (kind) {
            case SWORD:
                return "sword";
            case SPHERE:
                return "orb";
            case TALISMAN:
                return "totem";
            case POTION:
                return "potion";
            default:
                return null;
        }
    }

    /** Registers the custom items. Must run before players join, so the plugin calls it from onLoad. */
    static void register(PluginBase plugin) {
        int total = SkinItems.CLASSES.size();
        for (int i = 0; i < total; i++) {
            try {
                var result = Item.registerCustomItem(SkinItems.CLASSES.get(i));
                if (result.ok()) {
                    REGISTERED.add(SkinItems.IDS.get(i));
                } else {
                    plugin.getLogger().warning("Скин-предмет " + SkinItems.IDS.get(i) + " не зарегистрирован: " + result);
                }
            } catch (Throwable error) {
                plugin.getLogger().warning("Скин-предмет " + SkinItems.IDS.get(i) + " не зарегистрирован: " + error);
            }
        }
        plugin.getLogger().info("Предметов-скинов: " + REGISTERED.size() + " из " + total);
    }

    /** true when at least the items of one skin exist; without them the shop hides the skins section */
    static boolean available() {
        return !REGISTERED.isEmpty();
    }

    static boolean has(Skin skin, Catalog.Kind kind) {
        String suffix = suffix(kind);
        return suffix != null && REGISTERED.contains("sk_" + skin.id() + "_" + suffix);
    }

    /** A fresh skinned item (no name, no lore, no tags yet), or null when it is not registered. */
    static Item create(Skin skin, Catalog.Kind kind) {
        if (!has(skin, kind)) {
            return null;
        }
        try {
            Item item = Item.fromString("nexora:sk_" + skin.id() + "_" + suffix(kind));
            return item == null || item.isNull() ? null : item.clone();
        } catch (Throwable error) {
            return null;
        }
    }

    /** Copies the bundled resource pack into the server's resource_packs folder when it is missing or different. */
    static void installPack(PluginBase plugin) {
        try (InputStream in = plugin.getResource(PACK_FILE)) {
            if (in == null) {
                return;
            }
            File folder = new File(plugin.getServer().getDataPath(), "resource_packs");
            if (!folder.isDirectory() && !folder.mkdirs()) {
                return;
            }
            byte[] bundled = in.readAllBytes();
            File target = new File(folder, PACK_FILE);
            if (target.isFile() && target.length() == bundled.length
                    && Arrays.equals(Files.readAllBytes(target.toPath()), bundled)) {
                return;
            }
            Files.copy(new ByteArrayInputStream(bundled), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            plugin.getLogger().warning("Ресурспак " + PACK_FILE + " скопирован в resource_packs. "
                    + "ПЕРЕЗАПУСТИ сервер, чтобы клиенты получили текстуры скинов.");
        } catch (Exception error) {
            plugin.getLogger().warning("Не удалось положить ресурспак скинов в resource_packs: " + error);
        }
    }
}
