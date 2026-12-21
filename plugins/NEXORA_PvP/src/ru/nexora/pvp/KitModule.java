package ru.nexora.pvp;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Privilege-aware PvP kits with persistent per-player cooldowns. */
final class KitModule implements Listener {
    private static final String[] KIT_ORDER = {
        "start", "daily", "vip", "premium", "creative", "king",
        "phoenix", "griefer", "magister", "creator"
    };

    private final NEXORAPvP plugin;
    private final Config claims;

    KitModule(NEXORAPvP plugin) {
        this.plugin = plugin;
        this.claims = new Config(new File(plugin.getDataFolder(), "kit-claims.yml"), Config.YAML);
        migrateRankKitIds();
        migrateKitDefaults();
        migrateEnchantLevels();
        migrateLegacyClaims();
    }

    /** Rename legacy donor kit IDs in the active config and cooldown store. */
    private void migrateRankKitIds() {
        String[][] aliases = {
            {"nova", "vip"}, {"pulse", "premium"}, {"vortex", "creative"}, {"eclipse", "king"},
            {"astral", "phoenix"}, {"phantom", "griefer"}, {"sovereign", "magister"}, {"infinity", "creator"}
        };
        boolean configChanged = false;
        for (String[] alias : aliases) {
            String oldPath = "kits." + alias[0];
            String newPath = "kits." + alias[1];
            if (plugin.getConfig().exists(oldPath)) {
                if (!plugin.getConfig().exists(newPath)) plugin.getConfig().set(newPath, plugin.getConfig().get(oldPath));
                plugin.getConfig().remove(oldPath);
                configChanged = true;
            }
        }
        boolean claimsChanged = false;
        ConfigSection players = claims.getSection("players");
        if (players != null) {
            for (String uuid : players.getKeys(false)) {
                for (String[] alias : aliases) {
                    String oldPath = "players." + uuid + "." + alias[0];
                    String newPath = "players." + uuid + "." + alias[1];
                    String value = claims.getString(oldPath, "");
                    if (!value.isBlank()) {
                        if (!claims.exists(newPath)) claims.set(newPath, value);
                        claims.remove(oldPath);
                        claimsChanged = true;
                    }
                }
            }
        }
        if (configChanged) plugin.saveConfig();
        if (claimsChanged) claims.save();
        if (configChanged || claimsChanged) {
            plugin.getLogger().info("Старые ID PvP-китов перенесены на новые названия привилегий.");
        }
    }

    private String legacyKitId(String currentId) {
        return switch (currentId) {
            case "vip" -> "nova";
            case "premium" -> "pulse";
            case "creative" -> "vortex";
            case "king" -> "eclipse";
            case "phoenix" -> "astral";
            case "griefer" -> "phantom";
            case "magister" -> "sovereign";
            case "creator" -> "infinity";
            default -> currentId;
        };
    }

    /**
     * Copy old Survival kit cooldowns into the PvP store. The legacy file remains untouched.
     */
    private void migrateLegacyClaims() {
        Plugin survival = plugin.getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null) return;
        File legacyFile = new File(survival.getDataFolder(), "kits.yml");
        if (!legacyFile.isFile()) return;

        Config legacy = new Config(legacyFile, Config.YAML);
        ConfigSection players = legacy.getSection("players");
        if (players == null) return;
        boolean changed = false;
        for (String rawUuid : players.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(rawUuid);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            for (String id : KIT_ORDER) {
                if (!plugin.getConfig().exists("kits." + id + ".items")) continue;
                long lastClaim = legacy.getLong("players." + rawUuid + "." + legacyKitId(id), 0L);
                if (lastClaim <= 0L) continue;
                String path = claimPath(uuid, id);
                if (!claims.exists(path)) {
                    long cooldown = Math.max(0, plugin.getConfig().getInt("kits." + id + ".cooldown-seconds", 86400));
                    claims.set(path, Long.toString(lastClaim + cooldown * 1000L));
                    changed = true;
                }
                if (id.equals("start") && !claims.getBoolean("players." + rawUuid + ".start-auto-granted", false)) {
                    claims.set("players." + rawUuid + ".start-auto-granted", true);
                    changed = true;
                }
            }
        }
        if (changed) {
            claims.save();
            plugin.getLogger().info("Старые кулдауны китов перенесены из NEXORA_Survival в NEXORA_PvP.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String marker = "players." + player.getUniqueId() + ".start-auto-granted";
        if (claims.getBoolean(marker, false) || !plugin.getConfig().exists("kits.start.items")) return;
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
            if (!player.isOnline() || claims.getBoolean(marker, false)) return;
            if (claims.exists(claimPath(player.getUniqueId(), "start"))) {
                claims.set(marker, true);
                claims.save();
                return;
            }
            claim(player, "start");
            claims.set(marker, true);
            claims.save();
        }, 20);
    }

    private static final String[] RANK_KITS = {"vip", "premium", "creative", "king", "phoenix", "griefer", "magister", "creator"};

    private static boolean isArmor(int id) {
        return (id >= 298 && id <= 317) || (id >= 748 && id <= 751);
    }

    private static boolean isSword(int id) {
        return id == 267 || id == 268 || id == 272 || id == 276 || id == 283 || id == 743;
    }

    /**
     * Schema 3: the armor of a rank kit gets Protection and the sword Sharpness equal to the number of the rank
     * (VIP 1 ... Creator 8). Only these two enchantments are changed, everything else stays as configured.
     */
    private void migrateEnchantLevels() {
        if (this.plugin.getConfig().getInt("kits.schema-version", 0) >= 3) return;
        for (int rank = 0; rank < RANK_KITS.length; rank++) {
            String path = "kits." + RANK_KITS[rank] + ".items";
            List<String> upgraded = new ArrayList<>();
            for (String entry : this.plugin.getConfig().getStringList(path)) {
                upgraded.add(withRankEnchant(entry, rank + 1));
            }
            if (!upgraded.isEmpty()) this.plugin.getConfig().set(path, upgraded);
        }
        this.plugin.getConfig().set("kits.schema-version", 3);
        this.plugin.saveConfig();
        this.plugin.getLogger().info("PvP-киты: защита брони и острота меча теперь растут с рангом (1..8).");
    }

    private String withRankEnchant(String entry, int level) {
        try {
            String[] parts = entry.split(":", 4);
            int id = Integer.parseInt(parts[0].trim());
            int enchant = isArmor(id) ? 0 : isSword(id) ? 9 : -1;
            if (enchant < 0 || parts.length < 3) return entry;
            java.util.Map<Integer, Integer> map = new java.util.LinkedHashMap<>();
            if (parts.length > 3 && !parts[3].isBlank()) {
                for (String part : parts[3].split(",")) {
                    String[] pair = part.trim().split("=", 2);
                    if (pair.length == 2) map.put(Integer.parseInt(pair[0].trim()), Integer.parseInt(pair[1].trim()));
                }
            }
            map.put(enchant, level);
            StringBuilder text = new StringBuilder(parts[0] + ":" + parts[1] + ":" + parts[2] + ":");
            boolean first = true;
            for (java.util.Map.Entry<Integer, Integer> each : map.entrySet()) {
                if (!first) text.append(',');
                text.append(each.getKey()).append('=').append(each.getValue());
                first = false;
            }
            return text.toString();
        } catch (RuntimeException error) {
            return entry;
        }
    }

    /**
     * Existing servers keep their old config.yml when the plugin is updated.
     * Upgrade the kit contents once so old installations receive the new gear too.
     */
    private void migrateKitDefaults() {
        if (this.plugin.getConfig().getInt("kits.schema-version", 0) >= 2) return;
        String[][] defaults = {
            {"start", "268:0:1;270:0:1;271:0:1;269:0:1;298:0:1;299:0:1;300:0:1;301:0:1;17:0:64;4:0:64;4:0:64;297:0:16"},
            {"daily", "272:0:1;274:0:1;275:0:1;273:0:1;17:0:64;4:0:64;4:0:64;364:0:24;320:0:16;262:0:32"},
            {"vip", "267:0:1:9=1;257:0:1:15=1,17=1;258:0:1:15=1,17=1;256:0:1:15=1;306:0:1:0=1;307:0:1:0=1;308:0:1:0=1;309:0:1:0=1;17:0:64;4:0:64;4:0:64;364:0:24;322:0:2"},
            {"premium", "267:0:1:9=2;261:0:1:19=1;257:0:1:15=2,17=1;258:0:1:15=2,17=1;256:0:1:15=2;306:0:1:0=1,17=1;307:0:1:0=1,17=1;308:0:1:0=1,17=1;309:0:1:0=1,17=1;17:0:64;4:0:64;4:0:64;364:0:32;322:0:3"},
            {"creative", "276:0:1:9=2,17=2;261:0:1:19=2;278:0:1:15=2,17=2,18=1;279:0:1:15=2,17=2;277:0:1:15=2;310:0:1:0=2,17=1;307:0:1:0=1,17=1;308:0:1:0=1,17=1;309:0:1:0=1,17=1;17:0:64;4:0:64;4:0:64;364:0:40;322:0:4"},
            {"king", "276:0:1:9=3,17=2;261:0:1:19=2,20=1;278:0:1:15=3,17=2,18=1;279:0:1:15=3,17=2;277:0:1:15=2,17=1;310:0:1:0=2,17=2;311:0:1:0=2,17=2;308:0:1:0=2,17=1;309:0:1:0=2,17=1;17:0:64;4:0:64;4:0:64;364:0:48;322:0:5"},
            {"phoenix", "276:0:1:9=4,17=2;261:0:1:19=3,20=1;278:0:1:15=3,17=3,18=2;279:0:1:15=3,17=3;277:0:1:15=3,17=2;310:0:1:0=3,17=2;311:0:1:0=3,17=2;308:0:1:0=2,17=2;309:0:1:0=2,17=2;17:0:64;4:0:64;4:0:64;364:0:56;322:0:6;450:0:1"},
            {"griefer", "276:0:1:9=5,17=3;261:0:1:19=3,20=2,21=1;278:0:1:15=4,17=3,18=2;279:0:1:15=4,17=3;277:0:1:15=3,17=3;310:0:1:0=3,17=3;311:0:1:0=3,17=3;312:0:1:0=3,17=2;309:0:1:0=3,17=2;17:0:64;4:0:64;4:0:64;364:0:64;322:0:8;450:0:2"},
            {"magister", "276:0:1:9=5,12=1,17=3;261:0:1:19=4,20=2,21=1;278:0:1:15=5,17=3,18=3;279:0:1:15=4,17=3,18=1;277:0:1:15=4,17=3;310:0:1:0=4,17=3;311:0:1:0=4,17=3;312:0:1:0=4,17=3;313:0:1:0=4,17=3;17:0:64;4:0:64;4:0:64;364:0:64;322:0:12;450:0:3"},
            {"creator", "276:0:1:9=5,12=2,13=2,17=3;261:0:1:19=5,20=2,21=1,17=3;278:0:1:15=5,17=3,18=3;279:0:1:15=5,17=3,18=2;277:0:1:15=5,17=3;310:0:1:0=4,17=3;311:0:1:0=4,17=3;312:0:1:0=4,17=3;313:0:1:0=4,17=3;17:0:64;4:0:64;4:0:64;364:0:64;322:0:16;450:0:5"}
        };
        for (String[] kit : defaults) {
            List<String> items = new ArrayList<>();
            for (String entry : kit[1].split(";")) items.add(entry);
            this.plugin.getConfig().set("kits." + kit[0] + ".items", items);
            this.plugin.getConfig().set("kits." + kit[0] + ".cooldown-seconds", 86400);
        }
        this.plugin.getConfig().set("kits.schema-version", 2);
        this.plugin.saveConfig();
        this.plugin.getLogger().info("Содержимое PvP-китов обновлено до схемы 2.");
    }

    boolean handleCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cЭта команда доступна только игроку.");
            return true;
        }
        if (args.length == 0) {
            openMenu(player);
            return true;
        }
        String id = args[0].toLowerCase(Locale.ROOT);
        if (id.equals("list") || id.equals("список")) {
            openMenu(player);
            return true;
        }
        claim(player, id);
        return true;
    }

    private void openMenu(Player player) {
        List<String> available = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (String id : KIT_ORDER) {
            if (!hasAccess(player, id)) continue;
            available.add(id);
            String name = this.plugin.getConfig().getString("kits." + id + ".name", id.toUpperCase(Locale.ROOT));
            long remaining = player.isOp() ? 0L : remaining(player.getUniqueId(), id);
            labels.add(name + (remaining > 0L ? "\n§7Повторно через " + formatTime(remaining) : "\n§aДоступен к получению"));
        }
        if (available.isEmpty()) {
            player.sendMessage(NEXORAPvP.PREFIX + "§cНет доступных китов. Проверь привилегию.");
            return;
        }
        FormWindowSimple form = new FormWindowSimple("§l§d⚔ PvP-КИТЫ", "§7Выбери боевой набор. §8Киты имеют перезарядку.");
        for (String label : labels) form.addButton(new ElementButton(label));
        form.addButton(new ElementButton("§cЗакрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int selected = form.getResponse().getClickedButtonId();
            if (selected >= 0 && selected < available.size()) claim(player, available.get(selected));
        }));
        player.showFormWindow((FormWindow) form);
    }

    boolean claim(Player player, String id) {
        if (!this.plugin.getConfig().exists("kits." + id + ".items")) {
            player.sendMessage(NEXORAPvP.PREFIX + "§cТакого кита нет. Используй §f/kit§c.");
            return false;
        }
        if (!hasAccess(player, id)) {
            player.sendMessage(NEXORAPvP.PREFIX + "§cЭтот кит доступен только владельцам соответствующей привилегии.");
            return false;
        }
        long remaining = player.isOp() ? 0L : remaining(player.getUniqueId(), id);
        if (remaining > 0L) {
            player.sendMessage(NEXORAPvP.PREFIX + "§cКит ещё перезаряжается: §f" + formatTime(remaining));
            return false;
        }

        List<String> entries = this.plugin.getConfig().getStringList("kits." + id + ".items");
        if (entries.isEmpty()) {
            player.sendMessage(NEXORAPvP.PREFIX + "§cВ этом наборе пока нет предметов.");
            return false;
        }
        List<Item> rewards = new ArrayList<>();
        for (String entry : entries) {
            try {
                String[] parts = entry.split(":", 4);
                int itemId = Integer.parseInt(parts[0]);
                int meta = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
                int count = parts.length > 2 ? Integer.parseInt(parts[2]) : 1;
                if (itemId <= 0 || count <= 0) throw new IllegalArgumentException("invalid item");
                Item item = Item.get(itemId, meta, count);
                if (parts.length > 3 && !parts[3].isBlank()) {
                    applyEnchantments(item, parts[3]);
                }
                rewards.add(item);
            } catch (ReflectiveOperationException | RuntimeException error) {
                this.plugin.getLogger().warning("Пропущен неверный предмет/эффект в kits." + id + ".items: " + entry + " (" + error.getMessage() + ")");
            }
        }
        if (rewards.isEmpty()) {
            player.sendMessage(NEXORAPvP.PREFIX + "§cНабор настроен неверно. Сообщи администрации.");
            return false;
        }

        for (Item item : rewards) {
            Item[] leftovers = player.getInventory().addItem(item);
            for (Item leftover : leftovers) {
                if (leftover != null && !leftover.isNull()) {
                    player.getLevel().dropItem(player, leftover, null, true, 40);
                }
            }
        }

        int cooldown = Math.max(0, this.plugin.getConfig().getInt("kits." + id + ".cooldown-seconds", 86400));
        if (cooldown > 0 && !player.isOp()) {
            String path = claimPath(player.getUniqueId(), id);
            this.claims.set(path, Long.toString(System.currentTimeMillis() + cooldown * 1000L));
            this.claims.save();
        }
        String name = this.plugin.getConfig().getString("kits." + id + ".name", id.toUpperCase(Locale.ROOT));
        player.sendMessage(NEXORAPvP.PREFIX + "§aТы получил набор " + name + "§a!");
        return true;
    }

    /** Gives a case-awarded kit without rank checks or the normal kit cooldown. */
    boolean giveFromCase(Player player, String id) {
        if (player == null || !plugin.getConfig().exists("kits." + id + ".items")) return false;
        List<Item> rewards = new ArrayList<>();
        for (String entry : plugin.getConfig().getStringList("kits." + id + ".items")) {
            try {
                String[] parts = entry.split(":", 4);
                int itemId = Integer.parseInt(parts[0]);
                int meta = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
                int count = parts.length > 2 ? Integer.parseInt(parts[2]) : 1;
                if (itemId <= 0 || count <= 0) continue;
                Item item = Item.get(itemId, meta, count);
                if (parts.length > 3 && !parts[3].isBlank()) applyEnchantments(item, parts[3]);
                rewards.add(item);
            } catch (ReflectiveOperationException | RuntimeException error) {
                plugin.getLogger().warning("Пропущен неверный предмет в кейсовом ките " + id + ": " + entry);
            }
        }
        if (rewards.isEmpty()) return false;
        for (Item item : rewards) {
            for (Item leftover : player.getInventory().addItem(item)) {
                if (leftover != null && !leftover.isNull()) player.getLevel().dropItem(player, leftover, null, true, 40);
            }
        }
        String name = plugin.getConfig().getString("kits." + id + ".name", id.toUpperCase(Locale.ROOT));
        player.sendMessage(NEXORAPvP.PREFIX + "§aТы получил набор из кейса " + name + "§a!");
        return true;
    }

    /**
     * Config format: itemId:meta:amount:enchantmentId=level,enchantmentId=level.
     * Reflection keeps compatibility with the Nukkit-MOT enchantment API variants.
     */
    private void applyEnchantments(Item item, String specification) throws ReflectiveOperationException {
        Class<?> enchantmentClass = Class.forName("cn.nukkit.item.enchantment.Enchantment");
        Method factory = null;
        for (String name : new String[]{"getEnchantment", "get"}) {
            try {
                factory = enchantmentClass.getMethod(name, int.class);
                if ((factory.getModifiers() & java.lang.reflect.Modifier.STATIC) != 0) break;
                factory = null;
            } catch (NoSuchMethodException ignored) {
                factory = null;
            }
        }
        if (factory == null) throw new NoSuchMethodException("Enchantment factory");
        List<Object> enchantments = new ArrayList<>();
        for (String part : specification.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length != 2) throw new IllegalArgumentException("bad enchantment: " + part);
            int enchantmentId = Integer.parseInt(pair[0]);
            int level = Integer.parseInt(pair[1]);
            Object enchantment = factory.invoke(null, enchantmentId);
            if (enchantment == null || level < 1) throw new IllegalArgumentException("bad enchantment level");
            Method setLevel;
            try {
                setLevel = enchantmentClass.getMethod("setLevel", int.class, boolean.class);
                setLevel.invoke(enchantment, level, false);
            } catch (NoSuchMethodException ignored) {
                setLevel = enchantmentClass.getMethod("setLevel", int.class);
                setLevel.invoke(enchantment, level);
            }
            if (level > 0) {
                try {
                    java.lang.reflect.Field field = enchantmentClass.getDeclaredField("level");
                    field.setAccessible(true);
                    field.setInt(enchantment, level);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // keep the level the server allowed
                }
            }
            enchantments.add(enchantment);
        }
        Object array = java.lang.reflect.Array.newInstance(enchantmentClass, enchantments.size());
        for (int i = 0; i < enchantments.size(); i++) {
            java.lang.reflect.Array.set(array, i, enchantments.get(i));
        }
        Method add = item.getClass().getMethod("addEnchantment", array.getClass());
        add.invoke(item, array);
    }

    private boolean hasAccess(Player player, String kit) {
        if (kit.equals("start") || kit.equals("daily") || player.isOp()) return true;
        Plugin donate = this.plugin.getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate == null || !donate.isEnabled()) return false;
        try {
            Method method = donate.getClass().getMethod("hasKit", UUID.class, String.class);
            return Boolean.TRUE.equals(method.invoke(donate, player.getUniqueId(), kit));
        } catch (ReflectiveOperationException | RuntimeException error) {
            this.plugin.getLogger().warning("Не удалось проверить доступ к киту " + kit + ": " + error.getMessage());
            return false;
        }
    }

    private long remaining(UUID playerId, String kit) {
        long until;
        try {
            until = Long.parseLong(this.claims.getString(claimPath(playerId, kit), "0"));
        } catch (NumberFormatException ignored) {
            until = 0L;
        }
        return Math.max(0L, until - System.currentTimeMillis());
    }

    /** Rows consumed by NEXORA_Menus: id, name, state, status, hours, perks, contents and icon. */
    List<Map<String, Object>> menuRows(Player player) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String id : KIT_ORDER) {
            String path = "kits." + id;
            if (!plugin.getConfig().exists(path + ".items")) continue;

            int state;
            String status;
            if (!hasAccess(player, id)) {
                state = 3;
                status = "§8Нужна привилегия";
            } else {
                long left = player.isOp() ? 0L : remaining(player.getUniqueId(), id);
                state = left > 0L ? 1 : 0;
                status = left > 0L ? "§eЧерез " + formatTime(left) : "§aМожно забрать";
            }

            Map<String, Object> row = new HashMap<>();
            row.put("id", id);
            row.put("name", plugin.getConfig().getString(path + ".name", id.toUpperCase(Locale.ROOT)));
            row.put("state", state);
            row.put("status", status);
            row.put("hours", Math.max(0, plugin.getConfig().getInt(path + ".cooldown-seconds", 86400)) / 3600);
            row.put("perks", new ArrayList<String>());

            List<String> contents = new ArrayList<>();
            Item icon = null;
            for (String raw : plugin.getConfig().getStringList(path + ".items")) {
                Item item = parseMenuItem(raw);
                if (item == null) continue;
                if (icon == null) icon = item.clone();
                contents.add("§8• §f" + item.getCount() + "× " + item.getName());
            }
            row.put("contents", contents);
            row.put("icon", icon);
            rows.add(row);
        }
        rows.sort(Comparator.comparingInt(row -> (Integer) row.get("state")));
        return rows;
    }

    /** Real kit items with enchantments for the menu preview. */
    List<Item> menuItems(String id) {
        List<Item> items = new ArrayList<>();
        if (!plugin.getConfig().exists("kits." + id + ".items")) return items;
        for (String raw : plugin.getConfig().getStringList("kits." + id + ".items")) {
            Item item = parseMenuItem(raw);
            if (item != null) items.add(item);
        }
        return items;
    }

    private Item parseMenuItem(String raw) {
        try {
            String[] parts = raw.split(":", 4);
            int itemId = Integer.parseInt(parts[0].trim());
            int meta = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 0;
            int amount = parts.length > 2 ? Integer.parseInt(parts[2].trim()) : 1;
            if (itemId <= 0 || amount <= 0) return null;
            Item item = Item.get(itemId, meta, amount);
            if (item == null || item.isNull()) return null;
            if (parts.length > 3 && !parts[3].isBlank()) applyEnchantments(item, parts[3]);
            return item;
        } catch (ReflectiveOperationException | RuntimeException error) {
            return null;
        }
    }

    private String claimPath(UUID playerId, String kit) {
        return "players." + playerId + "." + kit;
    }

    private String formatTime(long millis) {
        long seconds = (millis + 999L) / 1000L;
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long rest = seconds % 60L;
        if (hours > 0L) return hours + "ч " + minutes + "м";
        if (minutes > 0L) return minutes + "м " + rest + "с";
        return rest + "с";
    }

    void close() {
        this.claims.save();
    }
}
