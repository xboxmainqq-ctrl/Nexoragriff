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
 * 2) on start the "items" rewards (format of NEXORA_Cases 1.4+: type: artifact) of plugins/NEXORA_Cases/config.yml are rewritten to the Artifacts items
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
            "      - {name: \"§b§lТалисман Ястреба\", weight: 20, type: artifact, id: tal_hawk, amount: 1, icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§3§lТалисман Водолаза\", weight: 18, type: artifact, id: tal_aqua, amount: 1, icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§6§lТалисман Шахтёра\", weight: 18, type: artifact, id: tal_miner, amount: 1, icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§e§lТалисман Сытости\", weight: 16, type: artifact, id: tal_satiety, amount: 1, icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§9§lТалисман Эгиды\", weight: 12, type: artifact, id: tal_aegis, amount: 1, icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§c§lТалисман Воителя\", weight: 10, type: artifact, id: tal_warlord, amount: 1, icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§b§lСфера Вихря\", weight: 14, type: artifact, id: sph_gale, amount: 1, icon: \"minecraft:feather\"}\n",
            "      - {name: \"§6§lСфера Магмы\", weight: 12, type: artifact, id: sph_magma, amount: 1, icon: \"minecraft:magma_cream\"}\n",
            "      - {name: \"§f§lЛунная сфера\", weight: 10, type: artifact, id: sph_lunar, amount: 1, icon: \"minecraft:clock\"}\n",
            "      - {name: \"§5§lСфера Тени\", weight: 8, type: artifact, id: sph_shadow, amount: 1, icon: \"minecraft:echo_shard\"}\n",
            "      - {name: \"§c§lСфера Вампира\", weight: 6, type: artifact, id: sph_vampire, amount: 1, icon: \"minecraft:fermented_spider_eye\"}\n",
            "      - {name: \"§6§lСфера Титана\", weight: 5, type: artifact, id: sph_titan, amount: 1, icon: \"minecraft:heart_of_the_sea\"}\n",
            "      - {name: \"§c§lЗелье Ярости\", weight: 14, type: artifact, id: pot_rage, amount: 3, icon: \"minecraft:potion\"}\n",
            "      - {name: \"§b§lЗелье Стремительности\", weight: 14, type: artifact, id: pot_swift, amount: 3, icon: \"minecraft:potion\"}\n",
            "      - {name: \"§7§lЗелье Каменной кожи\", weight: 12, type: artifact, id: pot_stone, amount: 3, icon: \"minecraft:potion\"}\n",
            "      - {name: \"§d§lЭликсир Жизни\", weight: 10, type: artifact, id: pot_heal, amount: 3, icon: \"minecraft:potion\"}\n",
            "      - {name: \"§9§lЗелье Глубины\", weight: 8, type: artifact, id: pot_dive, amount: 3, icon: \"minecraft:potion\"}\n",
            "      - {name: \"§6§lОгненная душа\", weight: 8, type: artifact, id: pot_fire, amount: 3, icon: \"minecraft:potion\"}\n",
            "      - {name: \"§6§lКлинок Рассвета\", weight: 6, type: artifact, id: esw_dawn, amount: 1, icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§d§lКлинок Нова\", weight: 5, type: artifact, id: esw_nova, amount: 1, icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§b§lЛедяной Клык\", weight: 6, type: artifact, id: esw_frost, amount: 1, icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§e§lГромовой Раскол\", weight: 4, type: artifact, id: esw_storm, amount: 1, icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§5§lКлинок Бездны\", weight: 2, type: artifact, id: esw_abyss, amount: 1, icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§l§8Призрачный шлем\", weight: 2, type: artifact, id: arm_eshadow_helmet, amount: 1, icon: \"minecraft:netherite_helmet\"}\n",
            "      - {name: \"§l§8Призрачный нагрудник\", weight: 2, type: artifact, id: arm_eshadow_chest, amount: 1, icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§l§8Призрачные поножи\", weight: 2, type: artifact, id: arm_eshadow_legs, amount: 1, icon: \"minecraft:netherite_leggings\"}\n",
            "      - {name: \"§l§8Призрачные ботинки\", weight: 2, type: artifact, id: arm_eshadow_boots, amount: 1, icon: \"minecraft:netherite_boots\"}\n",
            "      - {name: \"§l§bТитановый шлем\", weight: 2, type: artifact, id: arm_etitan_helmet, amount: 1, icon: \"minecraft:netherite_helmet\"}\n",
            "      - {name: \"§l§bТитановый нагрудник\", weight: 2, type: artifact, id: arm_etitan_chest, amount: 1, icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§l§bТитановые поножи\", weight: 2, type: artifact, id: arm_etitan_legs, amount: 1, icon: \"minecraft:netherite_leggings\"}\n",
            "      - {name: \"§l§bТитановые ботинки\", weight: 2, type: artifact, id: arm_etitan_boots, amount: 1, icon: \"minecraft:netherite_boots\"}\n",
            "      - {name: \"§l§5Чешуйчатый шлем\", weight: 2, type: artifact, id: arm_edragon_helmet, amount: 1, icon: \"minecraft:netherite_helmet\"}\n",
            "      - {name: \"§l§5Чешуйчатый нагрудник\", weight: 2, type: artifact, id: arm_edragon_chest, amount: 1, icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§l§5Чешуйчатые поножи\", weight: 2, type: artifact, id: arm_edragon_legs, amount: 1, icon: \"minecraft:netherite_leggings\"}\n",
            "      - {name: \"§l§5Чешуйчатые ботинки\", weight: 2, type: artifact, id: arm_edragon_boots, amount: 1, icon: \"minecraft:netherite_boots\"}\n"
    });

    /** the same rewards for NEXORA_Cases before 1.4 (no "artifact" reward type: plain console commands) */
    private static final String ITEMS_BLOCK_COMMANDS = String.join("", new String[]{
            "      - {name: \"§b§lТалисман Ястреба\", weight: 20, type: command, commands: [\"dshop give %player% tal_hawk\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§3§lТалисман Водолаза\", weight: 18, type: command, commands: [\"dshop give %player% tal_aqua\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§6§lТалисман Шахтёра\", weight: 18, type: command, commands: [\"dshop give %player% tal_miner\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§e§lТалисман Сытости\", weight: 16, type: command, commands: [\"dshop give %player% tal_satiety\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§9§lТалисман Эгиды\", weight: 12, type: command, commands: [\"dshop give %player% tal_aegis\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§c§lТалисман Воителя\", weight: 10, type: command, commands: [\"dshop give %player% tal_warlord\"], icon: \"minecraft:totem_of_undying\"}\n",
            "      - {name: \"§b§lСфера Вихря\", weight: 14, type: command, commands: [\"dshop give %player% sph_gale\"], icon: \"minecraft:feather\"}\n",
            "      - {name: \"§6§lСфера Магмы\", weight: 12, type: command, commands: [\"dshop give %player% sph_magma\"], icon: \"minecraft:magma_cream\"}\n",
            "      - {name: \"§f§lЛунная сфера\", weight: 10, type: command, commands: [\"dshop give %player% sph_lunar\"], icon: \"minecraft:clock\"}\n",
            "      - {name: \"§5§lСфера Тени\", weight: 8, type: command, commands: [\"dshop give %player% sph_shadow\"], icon: \"minecraft:echo_shard\"}\n",
            "      - {name: \"§c§lСфера Вампира\", weight: 6, type: command, commands: [\"dshop give %player% sph_vampire\"], icon: \"minecraft:fermented_spider_eye\"}\n",
            "      - {name: \"§6§lСфера Титана\", weight: 5, type: command, commands: [\"dshop give %player% sph_titan\"], icon: \"minecraft:heart_of_the_sea\"}\n",
            "      - {name: \"§c§lЗелье Ярости ×3\", weight: 14, type: command, commands: [\"dshop give %player% pot_rage 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§b§lЗелье Стремительности ×3\", weight: 14, type: command, commands: [\"dshop give %player% pot_swift 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§7§lЗелье Каменной кожи ×3\", weight: 12, type: command, commands: [\"dshop give %player% pot_stone 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§d§lЭликсир Жизни ×3\", weight: 10, type: command, commands: [\"dshop give %player% pot_heal 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§9§lЗелье Глубины ×3\", weight: 8, type: command, commands: [\"dshop give %player% pot_dive 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§6§lОгненная душа ×3\", weight: 8, type: command, commands: [\"dshop give %player% pot_fire 3\"], icon: \"minecraft:potion\"}\n",
            "      - {name: \"§6§lКлинок Рассвета\", weight: 6, type: command, commands: [\"dshop give %player% esw_dawn\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§d§lКлинок Нова\", weight: 5, type: command, commands: [\"dshop give %player% esw_nova\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§b§lЛедяной Клык\", weight: 6, type: command, commands: [\"dshop give %player% esw_frost\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§e§lГромовой Раскол\", weight: 4, type: command, commands: [\"dshop give %player% esw_storm\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§5§lКлинок Бездны\", weight: 2, type: command, commands: [\"dshop give %player% esw_abyss\"], icon: \"minecraft:netherite_sword\"}\n",
            "      - {name: \"§8§lПризрачная броня (комплект)\", weight: 6, type: command, commands: [\"dshop give %player% eshadow\"], icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§b§lТитановая броня (комплект)\", weight: 4, type: command, commands: [\"dshop give %player% etitan\"], icon: \"minecraft:netherite_chestplate\"}\n",
            "      - {name: \"§5§lЧешуйчатая броня (комплект)\", weight: 3, type: command, commands: [\"dshop give %player% edragon\"], icon: \"minecraft:netherite_chestplate\"}\n"
    });

    /** the id the plugin knows for an id from an old case config (or the same id) */
    static String map(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        if (key.equals("reaper")) return "reaper_scythe";
        return OLD.getOrDefault(key, key);
    }

    /** potions of the old case were announced as x3 */
    static boolean oldPotion(String id) {
        return id.toLowerCase(Locale.ROOT).startsWith("p_");
    }

    /** Rewrites the item rewards in the Cases config once. Returns true when the file was changed. */
    static boolean patchConfig(File pluginsDir, String casesVersion) {
        try {
            File file = new File(new File(pluginsDir, "NEXORA_Cases"), "config.yml");
            if (!file.isFile()) {
                return false;
            }
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            // needs a rewrite: the old commands "donshop give", old ids, plain (not enchanted) swords/armor, old icons
            boolean old = text.contains("donshop give %player%") || text.contains("id: swd_") || text.contains("id: arm_dragon")
                    || text.contains("id: arm_frost") || text.contains("id: arm_shadow") || text.contains("id: arm_royal")
                    || text.contains("id: arm_netherite") || text.contains("nexora:tal_") || text.contains("nexora:pot_")
                    || text.contains("nexora:t_") || text.contains("nexora:o_") || text.contains("nexora:p_")
                    || text.contains("minecraft:phantom_membrane") || text.contains("give %player% swd_");
            for (String id : OLD.keySet()) {
                // Older case configs can store the legacy id directly as an artifact reward
                // (type: artifact, id: t_deep), not only inside a console command. Detect both
                // plain and namespaced YAML values so the migration below actually runs.
                java.util.regex.Pattern legacyId = java.util.regex.Pattern.compile(
                        "(?m)^\\s*id:\\s*['\\\"]?(?:nexora:)?" + java.util.regex.Pattern.quote(id)
                                + "['\\\"]?\\s*(?:#.*)?$");
                if (text.contains("give %player% " + id + "\"") || legacyId.matcher(text).find()) {
                    old = true;
                    break;
                }
            }
            // keep Cases from re-adding its built-in (old) potions / key rewards
            boolean flags = !text.matches("(?s).*items-potions:\\s*true.*") || !text.matches("(?s).*items-key:\\s*true.*");
            if (!old && !flags) {
                return false;
            }
            if (!old) {
                Files.copy(file.toPath(), new File(file.getParentFile(), "config-before-artifacts.yml").toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
                Files.writeString(file.toPath(), withFlags(text), StandardCharsets.UTF_8);
                return true;
            }
            String head = "\n  items:\n    rewards:\n";
            int start = text.indexOf(head);
            int end = -1;
            if (start >= 0) {
                // the item rewards end where the next case (2 spaces) or the next top-level key begins
                java.util.regex.Matcher next = java.util.regex.Pattern.compile("\\n(  [a-z_]+:|[a-z_-]+:)")
                        .matcher(text);
                if (next.find(start + head.length())) {
                    end = next.start();
                }
            }
            if (start < 0 || end < 0) {
                return false;
            }
            Files.copy(file.toPath(), new File(file.getParentFile(), "config-before-artifacts.yml").toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
            boolean commands = casesVersion != null && (casesVersion.startsWith("1.0") || casesVersion.startsWith("1.1")
                    || casesVersion.startsWith("1.2") || casesVersion.startsWith("1.3"));
            String patched = text.substring(0, start) + head + (commands ? ITEMS_BLOCK_COMMANDS : ITEMS_BLOCK)
                    + text.substring(end);
            patched = withFlags(patched);
            // NEXORA_Cases swaps the item rewards for its built-in (old) list when this number is below 2
            if (patched.matches("(?s).*(^|\\n)artifacts-catalog-version:.*")) {
                patched = patched.replaceFirst("(?m)^artifacts-catalog-version:.*$", "artifacts-catalog-version: 3");
            } else {
                patched = "artifacts-catalog-version: 3\n" + patched;
            }
            Files.writeString(file.toPath(), patched, StandardCharsets.UTF_8);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** migrations.items-key / items-potions = true */
    private static String withFlags(String text) {
        text = text.replaceAll("(?m)^\\s*items-potions:.*\\n", "").replaceAll("(?m)^\\s*items-key:.*\\n", "");
        if (text.matches("(?s).*(^|\\n)migrations:.*")) {
            return text.replaceFirst("(?m)^migrations:[ \\t]*\\n?", "migrations:\n  items-key: true\n  items-potions: true\n");
        }
        return (text.endsWith("\n") ? text : text + "\n") + "migrations:\n  items-key: true\n  items-potions: true\n";
    }

    private CasesBridge() {
    }
}
