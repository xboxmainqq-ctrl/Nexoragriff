package ru.nexora.cosmetics;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerChatEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.level.ParticleEffect;
import cn.nukkit.math.Vector3;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import ru.nexora.cosmetics.aura.RarityAuras;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class NEXORACosmetics extends PluginBase implements Listener {
    private static final String[] AURA_NAMES = {
        "Обычная", "Необычная", "Редкая", "Эпическая", "Легендарная",
        "Мифическая", "Древняя", "Божественная", "Запретная", "Абсолютная"
    };
    private static final String[] AURA_COLORS = {
        "§7", "§a", "§b", "§5", "§6", "§d", "§3", "§e", "§c", "§d"
    };
    private static final String[] COLOR_NAMES = {
        "Белый", "Серый", "Красный", "Зелёный", "Голубой",
        "Синий", "Фиолетовый", "Золотой", "Розовый"
    };
    private static final String[] COLOR_CODES = {
        "§f", "§7", "§c", "§a", "§b", "§9", "§5", "§6", "§d"
    };
    private Config data;
    private int auraTicks;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        data = new Config(new File(getDataFolder(), "players.yml"), Config.YAML);
        disableLegacyPlayerAura();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, this::tickAuras,
            Math.max(5, Math.min(20, getConfig().getInt("aura.interval-ticks", 5))));
        getLogger().info("NEXORA Cosmetics 1.0.0 loaded.");
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        migrateLegacySettings(player);
        if (!getConfig().getBoolean("join.enabled", true)) return;
        String rank = donorRank(player.getUniqueId());
        String message = getConfig().getString("join.messages." + rank, "");
        if (message == null || message.isBlank()) {
            message = getConfig().getString("join.messages.default", "§8[§a+§8] §f%player% §7зашёл на сервер NEXORA!");
        }
        if (message != null && !message.isBlank()) {
            event.setJoinMessage(message
                .replace("%player%", player.getName())
                .replace("%prefix%", getDonatePrefix(player.getUniqueId())));
        }
    }

    private void migrateLegacySettings(Player player) {
        String base = path(player);
        if (data.exists(base + ".aura.enabled") || data.exists(base + ".aura.tier")) return;
        UUID uuid = player.getUniqueId();
        Plugin beasts = getServer().getPluginManager().getPlugin("NEXORA_Beasts");
        if (beasts != null) {
            File oldFile = new File(beasts.getDataFolder(), "players.yml");
            if (oldFile.isFile()) {
                Config old = new Config(oldFile, Config.YAML);
                String oldBase = "players." + uuid + ".aura";
                if (old.exists(oldBase + ".tier") || old.exists(oldBase + ".enabled")) {
                    data.set(base + ".aura.tier", old.getInt(oldBase + ".tier", 0));
                    data.set(base + ".aura.enabled", old.getBoolean(oldBase + ".enabled", true));
                    data.set(base + ".aura.style", old.getString(oldBase + ".style", "classic"));
                    data.save();
                    player.sendMessage("§aТвои старые настройки ауры перенесены в NEXORA Cosmetics.");
                    return;
                }
            }
        }
        Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate != null) {
            File oldFile = new File(donate.getDataFolder(), "ranks.yml");
            if (oldFile.isFile()) {
                Config old = new Config(oldFile, Config.YAML);
                if (old.exists("settings.aura." + uuid)) {
                    data.set(base + ".aura.enabled", old.getBoolean("settings.aura." + uuid, true));
                    data.save();
                    player.sendMessage("§aСтарая настройка донат-ауры перенесена.");
                }
            }
        }
    }

    private void disableLegacyPlayerAura() {
        Plugin beasts = getServer().getPluginManager().getPlugin("NEXORA_Beasts");
        if (beasts == null || !beasts.isEnabled()) return;
        try {
            beasts.getConfig().set("player-aura", false);
            beasts.saveConfig();
            getLogger().info("Старая аура владельца отключена; ауры существ NEXORA_Beasts сохранены.");
        } catch (RuntimeException error) {
            getLogger().warning("Не удалось автоматически отключить старую ауру BEASTS: " + error.getMessage());
        }
    }

    /** Public integration API for NEXORA_Cases and other trusted server plugins. */
    public boolean grantAuraTier(UUID uuid, int tier) {
        if (uuid == null || tier < 0 || tier > 9 || data == null) return false;
        String base = "players." + uuid + ".aura";
        int current = data.getInt(base + ".tier", 0);
        int unlocked = data.getInt(base + ".unlocked-tier", 0);
        data.set(base + ".unlocked-tier", Math.max(unlocked, tier));
        data.set(base + ".tier", Math.max(current, tier));
        data.set(base + ".enabled", true);
        data.save();
        return true;
    }

    @Override
    public void onDisable() {
        if (data != null) data.save();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда доступна только игроку.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("cosmetics")) {
            openMainMenu(player);
            return true;
        }
        if (command.getName().equalsIgnoreCase("aura")) {
            if (args.length == 0) {
                openAuraMenu(player);
                return true;
            }
            String choice = args[0].toLowerCase(Locale.ROOT);
            if (choice.equals("on") || choice.equals("вкл") || choice.equals("включить")) {
                setAuraEnabled(player, true);
            } else if (choice.equals("off") || choice.equals("выкл") || choice.equals("выключить")) {
                setAuraEnabled(player, false);
            } else if (choice.equals("toggle") || choice.equals("переключить")) {
                setAuraEnabled(player, !isAuraEnabled(player.getUniqueId()));
            } else {
                player.sendMessage("§eИспользуй: /aura, /aura on или /aura off");
            }
            return true;
        }
        return false;
    }

    private String path(Player player) {
        return "players." + player.getUniqueId();
    }

    private boolean isAuraEnabled(UUID uuid) {
        return data.getBoolean("players." + uuid + ".aura.enabled", false);
    }

    private void setAuraEnabled(Player player, boolean enabled) {
        data.set(path(player) + ".aura.enabled", enabled);
        data.save();
        player.sendMessage(enabled ? "§aАура включена." : "§7Аура отключена.");
    }

    private int maxAuraTier(Player player) {
        if (player.isOp() || !staffRank(player.getUniqueId()).isEmpty()) return 9;
        String rank = donorRank(player.getUniqueId());
        int rankTier = rank.isEmpty() ? 0 : Math.max(1, Math.min(9, getConfig().getInt("aura.ranks." + rank, 1)));
        int unlockedTier = data.getInt(path(player) + ".aura.unlocked-tier", 0);
        return Math.max(rankTier, Math.max(0, Math.min(9, unlockedTier)));
    }

    private String donorRank(UUID uuid) {
        Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate == null || !donate.isEnabled()) return "";
        try {
            Object value = donate.getClass().getMethod("getRankId", UUID.class).invoke(donate, uuid);
            return value instanceof String ? ((String) value).toLowerCase(Locale.ROOT) : "";
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
    }

    private String staffRank(UUID uuid) {
        Plugin staff = getServer().getPluginManager().getPlugin("NEXORA_AdminRanks");
        if (staff == null || !staff.isEnabled()) return "";
        try {
            Object value = staff.getClass().getMethod("getAdminRankId", UUID.class).invoke(staff, uuid);
            return value instanceof String ? ((String) value).toLowerCase(Locale.ROOT) : "";
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
    }

    private void tickAuras() {
        if (!getConfig().getBoolean("aura.enabled", true)) return;
        double phase = ++auraTicks * 0.22;
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (!isAuraEnabled(player.getUniqueId())) continue;
            if (getConfig().getBoolean("aura.hide-while-sneaking", false) && player.isSneaking()) continue;
            int tier = Math.max(0, Math.min(maxAuraTier(player),
                data.getInt(path(player) + ".aura.tier", 0)));
            String style = data.getString(path(player) + ".aura.style", "classic");
            if (!("sigils".equalsIgnoreCase(style) && RarityAuras.sendCustom(player.getLevel(), player.x, player.y, player.z, tier))) {
                RarityAuras.render(player.getLevel(), player.x, player.y, player.z, tier, phase);
            }
        }
    }

    private void openMainMenu(Player player) {
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §fКОСМЕТИКА",
            "§7Настрой внешний вид персонажа. Настройки сохраняются по UUID.");
        form.addButton(new ElementButton("§l§dАУРЫ\n§7Эффекты вокруг персонажа"));
        form.addButton(new ElementButton("§l§bНИКНЕЙМ\n§7Цвет имени в чате"));
        form.addButton(new ElementButton("§l§aЦВЕТ ЧАТА\n§7Цвет твоих сообщений"));
        form.addButton(new ElementButton("§l§6ЦВЕТ ПРЕФИКСА\n§7Цвет привилегии"));
        form.addButton(new ElementButton("§l§eСТИЛЬ ПРЕФИКСА\n§7Вид отображения ранга"));
        form.addButton(new ElementButton("§cЗакрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            switch (form.getResponse().getClickedButtonId()) {
                case 0 -> openAuraMenu(player);
                case 1 -> openColorMenu(player, "nickname-color", "ЦВЕТ НИКА");
                case 2 -> openColorMenu(player, "chat-color", "ЦВЕТ ЧАТА");
                case 3 -> openColorMenu(player, "prefix-color", "ЦВЕТ ПРЕФИКСА");
                case 4 -> openPrefixStyleMenu(player);
                default -> { }
            }
        }));
        player.showFormWindow((FormWindow) form);
    }

    private void openAuraMenu(Player player) {
        int unlocked = maxAuraTier(player);
        int selected = data.getInt(path(player) + ".aura.tier", 0);
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §fАУРЫ",
            "§7Выбери эффект. Доступно: §f" + (unlocked + 1) + "§7/10\n" +
            "§7Сейчас: " + AURA_COLORS[Math.max(0, Math.min(9, selected))] +
            AURA_NAMES[Math.max(0, Math.min(9, selected))] +
            (isAuraEnabled(player.getUniqueId()) ? " §a(включена)" : " §c(выключена)"));
        for (int i = 0; i < AURA_NAMES.length; i++) {
            String state = i <= unlocked ? "§aДоступна" : "§cНужна привилегия";
            form.addButton(new ElementButton(AURA_COLORS[i] + AURA_NAMES[i] + "\n§7" + state));
        }
        String currentStyle = data.getString(path(player) + ".aura.style", "classic");
        form.addButton(new ElementButton(isAuraEnabled(player.getUniqueId()) ? "§cОтключить ауру" : "§aВключить ауру"));
        form.addButton(new ElementButton("§bСтиль эффекта: " + ("sigils".equalsIgnoreCase(currentStyle) ? "Сигилы" : "Классический")));
        form.addButton(new ElementButton("§7Назад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < AURA_NAMES.length) {
                if (choice > maxAuraTier(player)) {
                    player.sendMessage("§cЭта аура закрыта. Нужна более высокая привилегия.");
                    openAuraMenu(player);
                    return;
                }
                data.set(path(player) + ".aura.tier", choice);
                data.set(path(player) + ".aura.enabled", true);
                data.save();
                player.sendMessage(AURA_COLORS[choice] + "Выбрана аура: " + AURA_NAMES[choice]);
                openAuraMenu(player);
            } else if (choice == AURA_NAMES.length) {
                setAuraEnabled(player, !isAuraEnabled(player.getUniqueId()));
                openAuraMenu(player);
            } else if (choice == AURA_NAMES.length + 1) {
                openAuraStyleMenu(player);
            } else {
                openMainMenu(player);
            }
        }));
        player.showFormWindow((FormWindow) form);
    }

    private void openAuraStyleMenu(Player player) {
        String[] names = {"Классический эффект", "Сигилы (клиентский пак)"};
        String[] styles = {"classic", "sigils"};
        String current = data.getString(path(player) + ".aura.style", "classic");
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §fСТИЛЬ АУРЫ",
            "§7Выбери способ отображения.\n§7Сигилы требуют клиентский ресурс-пак с эффектами nexora:aura_*.\n§7Если сервер не сможет отправить сигилы, будет использован классический эффект.");
        for (int i = 0; i < names.length; i++) {
            boolean selected = styles[i].equalsIgnoreCase(current);
            String color = i == 0 ? "§a" : "§d";
            form.addButton(new ElementButton(color + names[i] + (selected ? " §f(выбрано)" : "")));
        }
        form.addButton(new ElementButton("§7Назад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < styles.length) {
                data.set(path(player) + ".aura.style", styles[choice]);
                data.save();
                player.sendMessage("§aСтиль ауры сохранён: " + names[choice] + ".");
            }
            openAuraMenu(player);
        }));
        player.showFormWindow((FormWindow) form);
    }

    private void openPrefixStyleMenu(Player player) {
        String[] names = {"Обычный", "Без скобок", "Жирный", "Скрыть префикс"};
        String[] styles = {"normal", "plain", "bold", "hidden"};
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §fСТИЛЬ ПРЕФИКСА",
            "§7Выбери отображение.\n§fПример: §6[INFINITY] §fИгрок: §7Привет!");
        for (String name : names) form.addButton(new ElementButton("§e" + name));
        form.addButton(new ElementButton("§7Назад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < styles.length) {
                data.set(path(player) + ".prefix-style", styles[choice]);
                data.save();
                refreshSurvivalDisplay(player);
                player.sendMessage("§aСтиль префикса сохранён.");
            }
            openMainMenu(player);
        }));
        player.showFormWindow((FormWindow) form);
    }

    private void openColorMenu(Player player, String key, String title) {
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §f" + title,
            "§7Выбери цвет.\n§fПример: " + data.getString(path(player) + "." + key, "§f") + player.getName() + "§7: " + data.getString(path(player) + ".chat-color", "§f") + "Привет!");
        for (int i = 0; i < COLOR_NAMES.length; i++) {
            form.addButton(new ElementButton(COLOR_CODES[i] + COLOR_NAMES[i]));
        }
        form.addButton(new ElementButton("§7Сбросить"));
        form.addButton(new ElementButton("§7Назад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < COLOR_CODES.length) {
                data.set(path(player) + "." + key, COLOR_CODES[choice]);
                data.save();
                refreshSurvivalDisplay(player);
                player.sendMessage("§aЦвет сохранён.");
                openMainMenu(player);
            } else if (choice == COLOR_CODES.length) {
                data.remove(path(player) + "." + key);
                data.save();
                refreshSurvivalDisplay(player);
                player.sendMessage("§aЦвет сброшен.");
                openMainMenu(player);
            } else {
                openMainMenu(player);
            }
        }));
        player.showFormWindow((FormWindow) form);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!getConfig().getBoolean("kill.enabled", true)) return;
        if (!(event.getEntity().getLastDamageCause() instanceof EntityDamageByEntityEvent damage)) return;
        if (!(damage.getDamager() instanceof Player killer)) return;
        String rank = donorRank(killer.getUniqueId());
        if (rank.isEmpty()) return;
        String particleName = getConfig().getString("kill.ranks." + rank, "");
        if (particleName == null || particleName.isBlank()) return;
        try {
            ParticleEffect effect = ParticleEffect.valueOf(particleName.trim().toUpperCase(Locale.ROOT));
            Player victim = event.getEntity();
            victim.getLevel().addParticleEffect(
                new Vector3(victim.getX(), victim.getY() + 1.0, victim.getZ()), effect
            );
        } catch (IllegalArgumentException ignored) {
            getLogger().warning("Неизвестный эффект убийства для ранга " + rank + ": " + particleName);
        }
    }

    /** Shared formatter used by NEXORA_Survival's custom chat pipeline. */
    public String formatChat(Player player, String clanTag, String message) {
        UUID uuid = player.getUniqueId();
        String prefix = formattedPrefix(player);
        String rank = staffRank(uuid);
        if (rank.isEmpty()) rank = donorRank(uuid);
        String rankDefault = getConfig().getString("chat.rank-colors." + rank, "§f");
        String nickColor = data.getString(path(player) + ".nickname-color", rankDefault);
        String chatColor = data.getString(path(player) + ".chat-color", "§f");
        String clan = clanTag == null || clanTag.isBlank() ? "" : " " + clanTag;
        String clanPart = clan.isEmpty() ? "" : clan + " ";
        return (prefix.isEmpty() ? "" : prefix + " ") + clanPart + nickColor + player.getName()
            + "§7: " + chatColor + message;
    }

    /** Shared display-name formatter used for the nametag above the player. */
    public String formatDisplayName(Player player, String clanTag) {
        String prefix = formattedPrefix(player);
        String rank = staffRank(player.getUniqueId());
        if (rank.isEmpty()) rank = donorRank(player.getUniqueId());
        String nickColor = data.getString(path(player) + ".nickname-color",
            getConfig().getString("chat.rank-colors." + rank, "§f"));
        String clan = clanTag == null || clanTag.isBlank() ? "" : " " + clanTag;
        String clanPart = clan.isEmpty() ? "" : clan + " ";
        return (prefix.isEmpty() ? "§8[§7Игрок§8]" : "§8[" + prefix + "§8]")
            + clanPart + nickColor + player.getName();
    }

    private String formattedPrefix(Player player) {
        UUID uuid = player.getUniqueId();
        String staff = staffRank(uuid);
        String prefix = staff.isEmpty() ? getDonatePrefix(uuid) : staffLabel(staff);
        String prefixStyle = data.getString(path(player) + ".prefix-style", "normal");
        if ("hidden".equalsIgnoreCase(prefixStyle)) prefix = "";
        else if ("plain".equalsIgnoreCase(prefixStyle)) prefix = prefix.replace("[", "").replace("]", "");
        else if ("bold".equalsIgnoreCase(prefixStyle) && !prefix.isEmpty()) prefix = "§l" + prefix + "§r";
        String rank = staff.isEmpty() ? donorRank(uuid) : staff;
        String defaultPrefixColor = getConfig().getString("chat.rank-colors." + rank, "");
        String prefixColor = data.getString(path(player) + ".prefix-color", defaultPrefixColor);
        if (!prefixColor.isEmpty() && !prefix.isEmpty()) {
            prefix = prefixColor + prefix.replaceAll("(?i)§[0-9a-fk-or]", "");
        }
        String custom = customPrefix(uuid);
        if (!custom.isEmpty()) return custom + (prefix.isEmpty() ? "" : " " + prefix);
        return prefix;
    }

    private String customPrefix(UUID uuid) {
        Plugin custom = getServer().getPluginManager().getPlugin("NEXORA_Prefix");
        if (custom == null || !custom.isEnabled()) return "";
        try {
            Object value = custom.getClass().getMethod("getPrefix", UUID.class).invoke(custom, uuid);
            return value instanceof String ? (String) value : "";
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
    }

    private String staffLabel(String rank) {
        return switch (rank) {
            case "helper" -> "ХЕЛПЕР";
            case "junior_moder" -> "МЛАДШИЙ МОДЕРАТОР";
            case "moder" -> "МОДЕРАТОР";
            case "senior_moder" -> "СТАРШИЙ МОДЕРАТОР";
            case "admin" -> "АДМИНИСТРАТОР";
            case "staff" -> "ГЛАВНЫЙ АДМИНИСТРАТОР";
            default -> "";
        };
    }

    private void refreshSurvivalDisplay(Player player) {
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null || !survival.isEnabled()) return;
        try {
            survival.getClass().getMethod("refreshRankDisplay", Player.class).invoke(survival, player);
        } catch (ReflectiveOperationException | RuntimeException ignored) { }
    }

    @EventHandler
    public void onPlayerChat(PlayerChatEvent event) {
        Player player = event.getPlayer();
        event.setFormat(formatChat(player, "", "%2$s"));
    }

    private String getDonatePrefix(UUID uuid) {
        Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate != null && donate.isEnabled()) {
            try {
                Object value = donate.getClass().getMethod("getPrefix", UUID.class).invoke(donate, uuid);
                if (value instanceof String prefix && !prefix.isEmpty()) return prefix;
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        Plugin staff = getServer().getPluginManager().getPlugin("NEXORA_AdminRanks");
        if (staff != null && staff.isEnabled()) {
            try {
                Object value = staff.getClass().getMethod("getPrefix", UUID.class).invoke(staff, uuid);
                return value instanceof String ? (String) value : "";
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        return "";
    }
}