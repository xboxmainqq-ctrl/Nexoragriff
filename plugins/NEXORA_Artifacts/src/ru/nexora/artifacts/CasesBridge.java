package ru.nexora.artifacts;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;

/**
 * Makes the case of donate items (plugin NEXORA_Cases) hand out NEXORA_Artifacts items:
 * 1) old ids that the case used to give (t_deep, o_abyss, s_frost, a_shadow, p_cheetah ...) are mapped to
 *    the matching items of this plugin, so "dshop give %player% t_deep" works;
 * 2) on start the "items" rewards of plugins/NEXORA_Cases/config.yml are rewritten to the Artifacts items
 *    (the old file is kept as config-before-artifacts.yml). It is done once, only when old ids are found.
 */
final class CasesBridge {
    private static final Map<String, String> OLD = Map.ofEntries(
            Map.entry("t_deep", "tal_aqua"), Map.entry("t_wind", "tal_hawk"), Map.entry("t_phoenix", "tal_aegis"),
            Map.entry("t_titan", "tal_warlord"), Map.entry("t_immortal", "tal_satiety"),
            Map.entry("o_abyss", "sph_shadow"), Map.entry("o_life", "sph_lunar"), Map.entry("o_storm", "sph_gale"),
            Map.entry("o_fury", "sph_vampire"),
            Map.entry("s_frost", "esw_frost"), Map.entry("s_dawn", "esw_dawn"), Map.entry("s_storm", "esw_storm"),
            Map.entry("s_abyss", "esw_abyss"),
            Map.entry("a_shadow", "eshadow"), Map.entry("a_titan", "etitan"), Map.entry("a_dragon", "edragon"),
            Map.entry("p_cheetah", "pot_swift"), Map.entry("p_miner", "pot_stone"), Map.entry("p_berserk", "pot_rage"),
            Map.entry("p_ghost", "pot_dive"), Map.entry("p_dragon", "pot_fire"), Map.entry("p_phoenix", "pot_heal"));

    private static final String ITEMS_BLOCK = String.join("", new String[]{
            "      # artifacts-block-v2\n",
            "  items:\n",
            "    rewards:\n",
            "      - {name: \"§b§lСфера Вихря\", weight: 22, type: command, commands: [\"dshop give %player% sph_gale\"], icon: \"minecraft:feather\"}\n",
            "      - {name: \"§6§lСфера Магмы\", weight: 20, type: command, commands: [\"dshop give %player% sph_magma\"], icon: \"minecraft:magma_cream\"}\n",
            "      - {name: \"§f§lЛунная сфера\", weight: 18, type: command, commands: [\"dshop give %player% sph_lunar\"], icon: \"minecraft:clock\"}\n",
            "      - {name: \"§5§lСфера Тени\", weight: 14, type: command, commands: [\"dshop give %player% sph_shadow\"], icon: \"minecraft:echo_shard\"}\n",
            "      - {name: \"§c§lСфера Вампира\", weight: 10, type: command, commands: [\"dshop give %player% sph_vampire\"], icon: \"minecraft:fermented_spider_eye\"}\n",
            "      - {name: \"§6§lСфера Титана\", weight: 8, type: command, commands: [\"dshop give %player% sph_titan\"], icon: \"minecraft:heart_of_the_sea\"}\n",
            "      - {name: \"§b§lТалисман Ястреба\", weight: 24, type: command, commands: [\"dshop give %player% tal_hawk\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§3§lТалисман Водолаза\", weight: 26, type: command, commands: [\"dshop give %player% tal_aqua\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§6§lТалисман Шахтёра\", weight: 20, type: command, commands: [\"dshop give %player% tal_miner\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§e§lТалисман Сытости\", weight: 22, type: command, commands: [\"dshop give %player% tal_satiety\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§9§lТалисман Эгиды\", weight: 12, type: command, commands: [\"dshop give %player% tal_aegis\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§c§lТалисман Воителя\", weight: 10, type: command, commands: [\"dshop give %player% tal_warlord\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§c§lЗелье Ярости ×3\", weight: 16, type: command, commands: [\"dshop give %player% pot_rage 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§b§lЗелье Стремительности ×3\", weight: 16, type: command, commands: [\"dshop give %player% pot_swift 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§7§lЗелье Каменной кожи ×3\", weight: 14, type: command, commands: [\"dshop give %player% pot_stone 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§d§lЭликсир Жизни ×3\", weight: 12, type: command, commands: [\"dshop give %player% pot_heal 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§9§lЗелье Глубины ×3\", weight: 16, type: command, commands: [\"dshop give %player% pot_dive 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§6§lОгненная душа ×3\", weight: 14, type: command, commands: [\"dshop give %player% pot_fire 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§6§lКлинок Рассвета\", weight: 9, type: command, commands: [\"dshop give %player% esw_dawn\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§d§lКлинок Нова\", weight: 7, type: command, commands: [\"dshop give %player% esw_nova\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§b§lЛедяной Клык\", weight: 8, type: command, commands: [\"dshop give %player% esw_frost\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§e§lГромовой Раскол\", weight: 6, type: command, commands: [\"dshop give %player% esw_storm\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§5§lКлинок Бездны\", weight: 4, type: command, commands: [\"dshop give %player% esw_abyss\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§8§lПризрачная броня (комплект)\", weight: 5, type: command, commands: [\"dshop give %player% eshadow\"], icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§b§lТитановая броня (комплект)\", weight: 3, type: command, commands: [\"dshop give %player% etitan\"], icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§5§lЧешуйчатая броня (комплект)\", weight: 2, type: command, commands: [\"dshop give %player% edragon\"], icon: \"minecraft:netherite_chestplate\"}\n"
    });

    /** the id the plugin knows for an id from an old case config (or the same id) */
    static String map(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        return OLD.getOrDefault(key, key);
    }

    /** potions of the old case were announced as x3 */
    static boolean oldPotion(String id) {
        return id.toLowerCase(Locale.ROOT).startsWith("p_");
    }

    /** Rewrites the item rewards in the Cases config once. Returns true when the file was changed. */
    static boolean patchConfig(File pluginsDir) {
        try {
            File file = new File(new File(pluginsDir, "NEXORA_Cases"), "config.yml");
            if (!file.isFile()) {
                return false;
            }
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            // old ids, or the command "donshop ..." (NEXORA_Cases refuses it without a plugin named NEXORA_DonShop;
            // the alias "dshop" does the same job and is not refused)
            boolean old = text.contains("donshop give %player%") && !text.contains("artifacts-block-v2");
            for (String id : OLD.keySet()) {
                if (text.contains("give %player% " + id + "\"")) {
                    old = true;
                    break;
                }
            }
            if (!old) {
                return false;
            }
            String head = "\n  items:\n    rewards:\n";
            int start = text.indexOf(head);
            int end = text.indexOf("\nmigrations:", Math.max(0, start));
            if (start < 0 || end < 0) {
                return false;
            }
            Files.copy(file.toPath(), new File(file.getParentFile(), "config-before-artifacts.yml").toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(file.toPath(), text.substring(0, start) + head + ITEMS_BLOCK + text.substring(end),
                    StandardCharsets.UTF_8);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private CasesBridge() {
    }
}
