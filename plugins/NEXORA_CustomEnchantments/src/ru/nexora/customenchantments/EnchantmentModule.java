package ru.nexora.customenchantments;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.item.Item;
import cn.nukkit.nbt.tag.CompoundTag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

final class EnchantmentModule implements Listener {
    private static final String[] IDS = {"power", "vampirism", "execution", "flame", "sharpness", "protection"};
    private final NEXORACustomEnchantments plugin;

    EnchantmentModule(NEXORACustomEnchantments plugin) { this.plugin = plugin; }

    String prefix() { return color(plugin.getConfig().getString("settings.prefix", "&bNEXORA &8» &r")); }
    private String lorePrefix() { return color(plugin.getConfig().getString("settings.lore-prefix", "&8[&bNEXORA&8] ")); }
    private static String color(String text) { return text == null ? "" : text.replace('&', '§'); }

    void sendList(CommandSender sender) {
        sender.sendMessage(prefix() + "§l§bРАСШИРЕННЫЕ ЗАЧАРОВАНИЯ");
        sender.sendMessage("§cСила §8(power) §7— дополнительный урон");
        sender.sendMessage("§dВампиризм §8(vampirism) §7— восстанавливает здоровье");
        sender.sendMessage("§6Казнь §8(execution) §7— шанс нанести усиленный удар");
        sender.sendMessage("§eОгненный клинок §8(flame) §7— шанс поджечь цель");
        sender.sendMessage("§bОстрота §8(sharpness) §7— дополнительный урон выше V");
        sender.sendMessage("§bЗащита §8(protection) §7— дополнительное снижение урона на броне выше IV");
        sender.sendMessage("§7Максимальный уровень задаётся в config.yml (по умолчанию 255).");
        sender.sendMessage("§7Выдать на предмет в руке: §f/ce enchant <id> <уровень>");
    }

    void apply(Player player, String rawId, int requestedLevel) {
        String id = normalize(rawId);
        if (id == null || !plugin.getConfig().getBoolean("enchantments." + id + ".enabled", true)) {
            player.sendMessage(prefix() + "§cНеизвестное или отключённое зачарование.");
            return;
        }
        int max = Math.max(1, Math.min(255, plugin.getConfig().getInt("settings.max-level", 255)));
        int level = Math.max(1, Math.min(max, requestedLevel));
        Item item = player.getInventory().getItemInHand();
        if (item == null || item.getId() == 0) {
            player.sendMessage(prefix() + "§cВозьми предмет в руку.");
            return;
        }
        Map<String, Integer> enchants = read(item);
        enchants.put(id, level);
        write(item, enchants);
        player.getInventory().setItemInHand(item);
        player.sendMessage(prefix() + "§aЗачарование " + displayName(id) + " §aуровня §f" + level + " §aдобавлено.");
    }

    void remove(Player player, String rawId) {
        Item item = player.getInventory().getItemInHand();
        if (item == null || item.getId() == 0) {
            player.sendMessage(prefix() + "§cВозьми предмет в руку.");
            return;
        }
        Map<String, Integer> enchants = read(item);
        if (rawId.equalsIgnoreCase("all") || rawId.equalsIgnoreCase("все")) enchants.clear();
        else {
            String id = normalize(rawId);
            if (id == null || enchants.remove(id) == null) {
                player.sendMessage(prefix() + "§cНа предмете нет такого зачарования.");
                return;
            }
        }
        write(item, enchants);
        player.getInventory().setItemInHand(item);
        player.sendMessage(prefix() + "§aЗачарования обновлены.");
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        // Custom Protection is stored on each armor piece. Vanilla Protection IV remains
        // intact; only levels above IV are applied here to avoid double-counting.
        if (event.getEntity() instanceof Player victim) {
            int extraProtection = 0;
            for (Item armorPiece : victim.getInventory().getArmorContents()) {
                if (armorPiece == null || armorPiece.isNull() || !armorPiece.hasCompoundTag()) continue;
                int level = armorPiece.getNamedTag().getInt("nexora_ce_protection");
                extraProtection += Math.max(0, level - 4);
            }
            if (extraProtection > 0) {
                double reduction = Math.min(0.80, extraProtection * 0.04);
                event.setDamage((float) (event.getDamage() * (1.0 - reduction)));
            }
        }
        if (!(event.getDamager() instanceof Player attacker)) return;
        Item weapon = attacker.getInventory().getItemInHand();
        Map<String, Integer> enchants = read(weapon);
        if (enchants.isEmpty()) return;

        int power = enchants.getOrDefault("power", 0);
        int execution = enchants.getOrDefault("execution", 0);
        int vampirism = enchants.getOrDefault("vampirism", 0);
        int flame = enchants.getOrDefault("flame", 0);
        int sharpness = enchants.getOrDefault("sharpness", 0);

        double damage = event.getDamage();
        // Vanilla Nukkit-MOT limits the normal enchantment level. NEXORA stores
        // the requested level in its own NBT and applies the excess as real damage.
        if (sharpness > 5) {
            double extraPerLevel = plugin.getConfig().getDouble("enchantments.sharpness.extra-damage-per-level", 1.25);
            damage += (sharpness - 5) * Math.max(0.0, extraPerLevel);
        }
        if (power > 0) damage += plugin.getConfig().getDouble("enchantments.power.damage-per-level", 1.0) * power;
        if (execution > 0) {
            double chance = plugin.getConfig().getDouble("enchantments.execution.chance-per-level", 0.04) * execution;
            if (ThreadLocalRandom.current().nextDouble() < Math.min(0.75, chance)) {
                damage += plugin.getConfig().getDouble("enchantments.execution.bonus-damage-per-level", 2.0) * execution;
                attacker.sendTip("§6✦ КАЗНЬ!");
            }
        }
        event.setDamage((float) damage);

        if (vampirism > 0) {
            float heal = (float) Math.min(
                plugin.getConfig().getDouble("enchantments.vampirism.max-heal", 4.0),
                plugin.getConfig().getDouble("enchantments.vampirism.heal-per-level", 0.5) * vampirism
            );
            attacker.setHealth(Math.min(attacker.getMaxHealth(), attacker.getHealth() + heal));
        }
        if (flame > 0) {
            double chance = plugin.getConfig().getDouble("enchantments.flame.chance-per-level", 0.12) * flame;
            if (ThreadLocalRandom.current().nextDouble() < Math.min(0.9, chance)) {
                event.getEntity().setOnFire(Math.max(1, plugin.getConfig().getInt("enchantments.flame.fire-seconds", 2)));
            }
        }
    }

    /** Reads NBT first, so shop items keep their levels even if vanilla enchantments are capped. */
    private Map<String, Integer> read(Item item) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (item == null || item.isNull()) return result;
        if (item.hasCompoundTag()) {
            CompoundTag tag = item.getNamedTag();
            for (String id : IDS) {
                int level = tag.getInt("nexora_ce_" + id);
                if (level > 0) result.put(id, level);
            }
        }
        // Compatibility with items enchanted by the first release.
        String marker = lorePrefix();
        for (String line : item.getLore()) {
            if (!line.startsWith(marker)) continue;
            String value = line.substring(marker.length());
            int split = value.lastIndexOf(':');
            if (split <= 0) continue;
            String id = normalize(value.substring(0, split));
            try {
                int level = Integer.parseInt(value.substring(split + 1).trim());
                if (id != null && level > 0) result.putIfAbsent(id, level);
            } catch (NumberFormatException ignored) { }
        }
        return result;
    }

    private void write(Item item, Map<String, Integer> enchants) {
        CompoundTag tag = item.hasCompoundTag() ? item.getNamedTag() : new CompoundTag();
        for (String id : IDS) tag.putInt("nexora_ce_" + id, Math.max(0, enchants.getOrDefault(id, 0)));
        item.setNamedTag(tag);

        List<String> lore = new ArrayList<>();
        String marker = lorePrefix();
        for (String line : item.getLore()) if (!line.startsWith(marker)) lore.add(line);
        for (String id : IDS) {
            int level = enchants.getOrDefault(id, 0);
            if (level > 0) lore.add(marker + displayName(id) + " §7" + level);
        }
        item.setLore(lore.toArray(new String[0]));
    }

    private String displayName(String id) {
        return color(plugin.getConfig().getString("enchantments." + id + ".name", id));
    }

    private String normalize(String value) {
        if (value == null) return null;
        String id = value.toLowerCase(Locale.ROOT);
        return switch (id) {
            case "power", "сила" -> "power";
            case "vampirism", "вампиризм" -> "vampirism";
            case "execution", "казнь" -> "execution";
            case "flame", "огонь", "огненный_клинок" -> "flame";
            case "sharpness", "острота", "урон" -> "sharpness";
            case "protection", "защита" -> "protection";
            default -> null;
        };
    }
}
