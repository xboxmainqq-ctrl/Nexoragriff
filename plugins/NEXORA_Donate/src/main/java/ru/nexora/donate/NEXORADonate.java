package ru.nexora.donate;

import cn.nukkit.Player;
import cn.nukkit.level.ParticleEffect;
import cn.nukkit.math.Vector3;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerChatEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.PremiumCurrencyService;
import ru.nexora.api.rank.DonorRankService;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Lightweight donation-rank catalogue for Nukkit-MOT. */
public final class NEXORADonate extends PluginBase implements Listener {
    private Config ranks;
    private NexCoinsModule nexCoins;
    private PremiumCurrencyService premiumCurrency;
    private DonorRankService donorRanks;
    private final Map<UUID, String> donorRankCache = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        NEXORAAPI api = NEXORAAPI.getInstance();
        premiumCurrency = api == null ? null : api.getServiceManager().get(PremiumCurrencyService.class).orElse(null);
        donorRanks = api == null ? null : api.getServiceManager().get(DonorRankService.class).orElse(null);
        if (premiumCurrency == null || donorRanks == null) {
            getLogger().error("NEXORA_DATA PremiumCurrencyService/DonorRankService is unavailable; disabling NEXORA_Donate.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        File configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            saveDefaultConfig();
        } else {
            Config installed = new Config(configFile, Config.YAML);
            if (installed.getInt("config-version", 0) < 2) {
                File backup = new File(getDataFolder(), "config.yml.old");
                try {
                    Files.copy(configFile.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException exception) {
                    getLogger().warning("Не удалось сохранить старый config.yml: " + exception.getMessage());
                }
                saveResource("config.yml", true);
                getLogger().info("Старая конфигурация привилегий обновлена. Резервная копия: config.yml.old");
            }
        }
        ensureRankDefaults();
        ensureCosmeticDefaults();
        ranks = new Config(new File(getDataFolder(), "ranks.yml"), Config.YAML);
        migrateLegacyDonorRanks();
        nexCoins = new NexCoinsModule(this, premiumCurrency);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(nexCoins, this);
        getLogger().info("NEXORA Donate 2.3 loaded.");
    }

    /**
     * Merge required rank entries into an already-installed config.
     * Older servers may have config-version 2 while still carrying legacy rank IDs.
     * Fill only missing keys so server owners keep their custom descriptions and prices.
     */
    private void ensureRankDefaults() {
        migrateLegacyConfigIds();
        String[] ids = {"vip", "premium", "creative", "king", "phoenix", "griefer", "magister", "creator", "guardians"};
        String[] labels = {"§aВИП", "§bПРЕМИУМ", "§dКРЕАТИВ", "§6КОРОЛЬ", "§cФЕНИКС", "§4ГРИФЕР", "§5МАГИСТР", "§eСОЗДАТЕЛЬ", "§2ХРАНИТЕЛИ"};
        int[] homes = {4, 5, 6, 7, 8, 10, 12, 16, 20};
        String[] commonCommands = {
            "balance", "pay", "baltop", "sethome", "home", "delhome", "homes", "spawn", "warp",
            "tpa", "tpaccept", "tpdeny", "kit", "clan", "cc", "shop", "msg", "reply", "ignore",
            "afk", "heal", "feed", "playtime", "seen", "rules", "ping", "near", "suicide", "report",
            "cases", "cosmetics", "beasts", "aura", "disks", "quests", "sell", "prices", "menu",
            "donate", "nexcoins", "dshop", "beastaura", "raid", "arena", "ah", "dungeon",
            "farmitems", "rg", "ce", "vrtp", "help", "list", "version", "me", "tell"
        };
        String[][] commands = {
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly", "god", "vanish", "invsee"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly", "god", "vanish", "invsee"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly", "god", "vanish", "invsee"},
            {"back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly", "god", "vanish", "invsee"}
        };
        String[] managedCommands = {
            "balance", "pay", "baltop", "eco", "sethome", "home", "delhome", "homes", "spawn",
            "setspawn", "warp", "setwarp", "delwarp", "tpa", "tpaccept", "tpdeny", "kit", "kick",
            "ban", "unban", "mute", "unmute", "report", "reports", "clan", "cc", "shop", "msg",
            "reply", "ignore", "afk", "back", "heal", "feed", "rtp", "enderchest", "trash",
            "playtime", "seen", "rules", "ping", "near", "fly", "suicide", "hat", "repair",
            "craft", "anvil", "top", "ext", "gear", "cases", "casecreate", "casekey", "cosmetics",
            "beasts", "aura", "disks", "quests", "sell", "seller", "prices", "menu", "donate",
            "nexcoins", "nexcoin", "dshop", "adminrank", "donaterank", "bloodboss", "meteor",
            "floattext", "nexora", "plugin", "prefix", "worldgen", "rg", "ce", "beastaura", "raid",
            "tp", "teleport", "tphere", "god", "vanish", "gamemode", "gm", "give", "clear", "effect", "enchant",
            "time", "weather", "difficulty", "gamerule", "setworldspawn", "setblock", "fill",
            "summon", "kill", "xp", "title", "particle", "playsound", "tellraw", "op", "deop",
            "stop", "restart", "save-all", "whitelist", "ban-ip", "pardon", "pardon-ip", "say",
            "help", "list", "version", "me", "tell", "adminpanel", "adminchat", "arena", "ah",
            "dungeon", "farmitems", "invsee", "spawnbuild", "sphere", "vrtp"
        };
        String[] defaultCommands = commonCommands;
        String[][] permissions = {
            {},
            {},
            {},
            {"nexora.survival.fly"},
            {"nexora.survival.fly"},
            {"nexora.survival.fly"},
            {"nexora.survival.fly"},
            {"nexora.survival.fly"},
            {"nexora.survival.fly"}
        };
        boolean changed = false;
        for (int i = 0; i < ids.length; i++) {
            String base = "privileges." + ids[i];
            if (ids[i].equals("guardians")) {
                if (!getConfig().exists(base + ".short")) {
                    getConfig().set(base + ".short", "§7Высший статус NEXORA");
                    changed = true;
                }
                if (!getConfig().exists(base + ".description")) {
                    getConfig().set(base + ".description", "§7Высшая привилегия для хранителей мира NEXORA.");
                    changed = true;
                }
                if (!getConfig().exists(base + ".benefits")) {
                    getConfig().set(base + ".benefits", List.of("§2• §fДо 20 точек дома", "§2• §fВсе PvP-киты предыдущих привилегий", "§2• §fПолный набор дополнительных команд"));
                    changed = true;
                }
                if (!getConfig().exists(base + ".price")) {
                    getConfig().set(base + ".price", "§eСкоро на сайте");
                    changed = true;
                }
            }
            // Rank display names are centrally managed: always apply the current approved labels.
            // This intentionally replaces old/custom rank titles while leaving IDs, permissions and prices intact.
            String currentLabel = getConfig().getString(base + ".label", "");
            if (!labels[i].equals(currentLabel)) {
                getConfig().set(base + ".label", labels[i]);
                changed = true;
            }
            if (!getConfig().exists(base + ".homes")) {
                getConfig().set(base + ".homes", homes[i]);
                changed = true;
            }
            // Rebuild each donor allow-list from the approved common commands plus that tier's perks.
            // This removes stale or overly broad entries left by older configurations.
            List<String> rankCommands = new ArrayList<>(List.of(commonCommands));
            for (String command : commands[i]) {
                if (!rankCommands.contains(command)) rankCommands.add(command);
            }
            if (!rankCommands.equals(getConfig().getStringList(base + ".commands"))) {
                getConfig().set(base + ".commands", rankCommands);
                changed = true;
            }
            // Donor ranks receive only the explicitly approved permission nodes for their tier.
            // Never retain stale administrative permissions from an older ranks.yml/config.yml.
            List<String> rankPermissions = new ArrayList<>(List.of(permissions[i]));
            if (!rankPermissions.equals(getConfig().getStringList(base + ".permissions"))) {
                getConfig().set(base + ".permissions", rankPermissions);
                changed = true;
            }
            List<List<String>> kitAccess = List.of(
                List.of("start", "daily", "vip"),
                List.of("start", "daily", "vip", "premium"),
                List.of("start", "daily", "vip", "premium", "creative"),
                List.of("start", "daily", "vip", "premium", "creative", "king"),
                List.of("start", "daily", "vip", "premium", "creative", "king", "phoenix"),
                List.of("start", "daily", "vip", "premium", "creative", "king", "phoenix", "griefer"),
                List.of("start", "daily", "vip", "premium", "creative", "king", "phoenix", "griefer", "magister"),
                List.of("start", "daily", "vip", "premium", "creative", "king", "phoenix", "griefer", "magister", "creator"),
                List.of("start", "daily", "vip", "premium", "creative", "king", "phoenix", "griefer", "magister", "creator")
            );
            List<String> currentKits = getConfig().getStringList(base + ".kits");
            if (!currentKits.equals(kitAccess.get(i))) {
                getConfig().set(base + ".kits", kitAccess.get(i));
                changed = true;
            }
        }
        List<String> managed = new ArrayList<>(getConfig().getStringList("managed-commands"));
        for (String command : managedCommands) {
            if (!managed.contains(command)) managed.add(command);
        }
        if (!managed.equals(getConfig().getStringList("managed-commands"))) {
            getConfig().set("managed-commands", managed);
            changed = true;
        }
        // Default players receive only the public command set; donor perks stay rank-gated.
        List<String> defaults = new ArrayList<>(List.of(defaultCommands));
        if (!defaults.equals(getConfig().getStringList("default-commands"))) {
            getConfig().set("default-commands", defaults);
            changed = true;
        }
        List<String> order = getConfig().getStringList("display-order");
        if (!order.equals(List.of(ids))) {
            getConfig().set("display-order", List.of(ids));
            changed = true;
        }
        // All staff inherit the guardians donor command set; extra moderation tools stay rank-specific.
        String[] staffRanks = {"junior_helper", "helper", "senior_helper", "junior_moder", "moder", "senior_moder", "admin", "staff"};
        List<String> guardianStaffCommands = List.of("balance", "pay", "baltop", "sethome", "home", "delhome", "homes", "spawn", "warp", "tpa", "tpaccept", "tpdeny", "kit", "clan", "cc", "shop", "msg", "reply", "ignore", "afk", "heal", "feed", "playtime", "seen", "rules", "ping", "near", "suicide", "report", "back", "rtp", "hat", "repair", "craft", "anvil", "top", "ext", "enderchest", "trash", "fly", "god", "v", "vanish", "adminpanel", "adminchat");
        List<List<String>> staffCommandAdditions = List.of(
            List.of("msg", "reply", "report", "reports", "seen", "playtime", "ping", "near", "rules"),
            List.of("msg", "reply", "report", "reports", "seen", "playtime", "ping", "near", "rules", "kick", "mute", "unmute"),
            List.of("msg", "reply", "report", "reports", "seen", "playtime", "ping", "near", "rules", "kick", "mute", "unmute", "tp", "tphere"),
            List.of("msg", "reply", "report", "reports", "seen", "playtime", "ping", "near", "rules", "kick", "mute", "unmute", "warn", "tp", "tphere"),
            List.of("msg", "reply", "report", "reports", "seen", "playtime", "ping", "near", "rules", "kick", "mute", "unmute", "warn", "ban", "unban", "tempban", "tp", "tphere", "invsee"),
            List.of("msg", "reply", "report", "reports", "seen", "playtime", "ping", "near", "rules", "kick", "mute", "unmute", "warn", "ban", "unban", "tempban", "ipban", "tp", "tphere", "vanish", "invsee"),
            List.of("eco", "setspawn", "setwarp", "delwarp", "kick", "ban", "unban", "mute", "unmute", "back", "gear", "casecreate", "casekey", "nexcoin", "adminrank", "donaterank", "bloodboss", "meteor", "floattext", "nexora", "plugin", "prefix", "worldgen", "rg", "ce", "beastaura", "raid", "tp", "tphere", "gamemode", "gm", "give", "clear", "effect", "enchant", "time", "weather", "difficulty", "gamerule", "setworldspawn", "setblock", "fill", "summon", "kill", "xp", "title", "particle", "playsound", "tellraw", "say", "vrtp", "spawnbuild", "sphere", "farmitems", "arena", "ah", "dungeon", "invsee"),
            List.of("*")
        );
        String[][] staffPermissions = {
            {"nexora.survival.fly", "nexora.adminpanel.access", "nexora.adminpanel.chat"},
            {"nexora.survival.fly", "nexora.adminpanel.access", "nexora.adminpanel.chat"},
            {"nexora.survival.fly", "nexora.adminpanel.access", "nexora.adminpanel.chat"},
            {"nexora.survival.fly", "nexora.adminpanel.access", "nexora.adminpanel.chat"},
            {"nexora.survival.fly", "nexora.adminpanel.access", "nexora.adminpanel.chat"},
            {"nexora.survival.fly", "nexora.adminpanel.access", "nexora.adminpanel.chat"},
            {"nexora.adminpanel.access", "nexora.adminpanel.chat", "nexora.admin", "nexora.adminranks.manage", "nexora.donate.manage", "nexora.cases.admin", "nexora.artifacts.admin", "nexora.raids.admin", "nexora.events.admin", "nexora.bloodboss.admin", "nexora.floatingtext.admin", "nexora.pluginmanager.admin", "nexora.prefix.manage", "nexora.worldgen.create", "nexora.regions.admin", "nexora.quests.admin", "nexora.beasts.admin", "nexora.survival.admin", "nexora.customenchantments.admin", "nexora.survival.fly"},
            {"*"}
        };
        for (int i = 0; i < staffRanks.length; i++) {
            String staffPath = "staff-ranks." + staffRanks[i];
            List<String> allowedCommands;
            if (i == staffRanks.length - 1) {
                allowedCommands = List.of("*");
            } else {
                // Cumulative ladder: every rank keeps all command access granted
                // to every lower staff rank, then receives its own additions.
                java.util.LinkedHashSet<String> mergedCommands = new java.util.LinkedHashSet<>(guardianStaffCommands);
                for (int tier = 0; tier <= i; tier++) {
                    mergedCommands.addAll(staffCommandAdditions.get(tier));
                }
                allowedCommands = new ArrayList<>(mergedCommands);
            }
            java.util.LinkedHashSet<String> mergedPermissions = new java.util.LinkedHashSet<>();
            for (int tier = 0; tier <= i; tier++) {
                mergedPermissions.addAll(List.of(staffPermissions[tier]));
            }
            List<String> allowedPermissions = new ArrayList<>(mergedPermissions);
            if (!allowedCommands.equals(getConfig().getStringList(staffPath + ".commands"))) {
                getConfig().set(staffPath + ".commands", allowedCommands);
                changed = true;
            }
            if (!allowedPermissions.equals(getConfig().getStringList(staffPath + ".permissions"))) {
                getConfig().set(staffPath + ".permissions", allowedPermissions);
                changed = true;
            }
        }
        if (getConfig().getInt("config-version", 0) < 21) {
            getConfig().set("config-version", 21);
            changed = true;
        }
        if (changed) {
            saveConfig();
            getLogger().info("Настройки рангов обновлены до версии 21: всем сотрудникам выданы команды уровня Хранителей; опасные команды оставлены владельцу.");
        }
    }

    /** Add new cosmetic settings to existing installations without overwriting custom values. */
    private void ensureCosmeticDefaults() {
        String[] ids = {"vip", "premium", "creative", "king", "phoenix", "griefer", "magister", "creator", "guardians"};
        String[] aura = {"HEART", "ENDROD", "SOUL", "ENCHANTING_TABLE_PARTICLE", "ELECTRIC_SPARK", "SCULK_SOUL", "TOTEM", "BLUE_FLAME", "TOTEM"};
        String[] kills = {"HEART", "ELECTRIC_SPARK", "SOUL", "ENCHANTING_TABLE_PARTICLE", "ENDROD", "SCULK_SOUL", "TOTEM", "EXPLOSION_DEATH", "TOTEM"};
        boolean changed = false;
        if (!getConfig().exists("cosmetics.aura.enabled")) {
            getConfig().set("cosmetics.aura.enabled", true);
            changed = true;
        }
        if (!getConfig().exists("cosmetics.aura.interval-ticks")) {
            getConfig().set("cosmetics.aura.interval-ticks", 10);
            changed = true;
        }
        if (!getConfig().exists("cosmetics.kill.enabled")) {
            getConfig().set("cosmetics.kill.enabled", true);
            changed = true;
        }
        for (int i = 0; i < ids.length; i++) {
            String auraPath = "cosmetics.aura.ranks." + ids[i];
            String killPath = "cosmetics.kill.ranks." + ids[i];
            if (!getConfig().exists(auraPath)) {
                getConfig().set(auraPath, aura[i]);
                changed = true;
            }
            if (!getConfig().exists(killPath)) {
                getConfig().set(killPath, kills[i]);
                changed = true;
            }
        }
        if (changed) {
            getConfig().set("config-version", 17);
            saveConfig();
            getLogger().info("Добавлены настройки донат-косметики (ауры и эффекты убийства).");
        }
    }

    @Override
    public void onDisable() {
        if (ranks != null) ranks.save();
        if (nexCoins != null) nexCoins.flush();
    }

    public boolean hasCentralPermission(UUID uuid, String permission) {
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central == null || !central.isEnabled() || uuid == null) return false;
        try {
            Object result = central.getClass().getMethod("hasPermission", UUID.class, String.class)
                    .invoke(central, uuid, permission);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("NEXORA_Permissions permission check failed: " + error.getMessage());
            return false;
        }
    }

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof Player player) return hasCentralPermission(player.getUniqueId(), permission);
        return sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String commandName = command.getName().toLowerCase(Locale.ROOT);
        if (commandName.equals("nexcoins") || commandName.equals("nexcoin")) {
            return nexCoins.handle(sender, commandName, args);
        }
        if (command.getName().equalsIgnoreCase("donate")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Команда доступна только игроку.");
                return true;
            }
            openCatalog(player);
            return true;
        }
        if (command.getName().equalsIgnoreCase("aura")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Команда доступна только игроку.");
                return true;
            }
            toggleAura(player, args);
            return true;
        }
        if (!command.getName().equalsIgnoreCase("donaterank")) return false;
        if (!hasUnifiedPermission(sender, "nexora.donate.manage")) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§e/donaterank <игрок> <ВИП|ПРЕМИУМ|КРЕАТИВ|КОРОЛЬ|ФЕНИКС|ГРИФЕР|МАГИСТР|СОЗДАТЕЛЬ|ХРАНИТЕЛИ|remove>");
            return true;
        }
        Player target = getServer().getPlayer(args[0]);
        UUID targetId = target == null ? null : target.getUniqueId();
        String targetName = target == null ? args[0] : target.getName();
        if (targetId == null) {
            String knownId = ranks.getString("known." + args[0].toLowerCase(Locale.ROOT), "");
            if (!knownId.isEmpty()) {
                try {
                    targetId = UUID.fromString(knownId);
                } catch (IllegalArgumentException ignored) {
                    targetId = null;
                }
            }
        }
        if (targetId == null) {
            sender.sendMessage("§cИгрок не найден. Он должен хотя бы один раз зайти на сервер.");
            return true;
        }
        String rankInput = args[1].toLowerCase(Locale.ROOT).replace("ё", "е").replace(".", "").replace("_", "").replace("-", "");
        String rank = switch (rankInput) {
            case "вип", "vip", "nova" -> "vip";
            case "премиум", "premium", "pulse" -> "premium";
            case "креатив", "creative", "vortex" -> "creative";
            case "король", "king", "eclipse" -> "king";
            case "феникс", "phoenix", "astral" -> "phoenix";
            case "грифер", "griefer", "phantom" -> "griefer";
            case "магистр", "magister", "sovereign" -> "magister";
            case "создатель", "creator", "infinity" -> "creator";
            case "хранители", "хранитель", "guardians", "guardian" -> "guardians";
            default -> rankInput;
        };
        if (rank.equals("remove") || rank.equals("none")) {
            removeRank(targetId);
            sender.sendMessage("§aПривилегия снята с " + targetName + ".");
            if (target != null) target.sendMessage("§7Твоя донат-привилегия снята.");
            return true;
        }
        if (!getConfig().exists("privileges." + rank + ".label")) {
            sender.sendMessage("§cНеизвестный ранг. Используй /donaterank для подсказки.");
            return true;
        }
        setRank(targetId, rank);
        String display = getConfig().getString("privileges." + rank + ".label", rank);
        sender.sendMessage("§aВыдана привилегия " + display + " §aигроку " + targetName + ".");
        if (target != null) target.sendMessage("§aТебе выдана привилегия " + display + "§a.");
        return true;
    }

    /** Remember UUIDs so rank management also works for players who are offline. */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String path = "known." + player.getName().toLowerCase(Locale.ROOT);
        String uuid = player.getUniqueId().toString();
        if (!uuid.equals(ranks.getString(path, ""))) {
            ranks.set(path, uuid);
            ranks.save();
        }
        // Load the canonical donor assignment from NEXORA_DATA; ranks.yml remains a compatibility mirror.
        loadDonorRank(player.getUniqueId());
    }

    /** Emit a lightweight rank-specific particle ring around online donors. */
    private void updateDonorAuras() {
        if (!getConfig().getBoolean("cosmetics.aura.enabled", true)) return;
        for (Player player : getServer().getOnlinePlayers().values()) {
            String rank = getRankId(player.getUniqueId());
            if (rank.isEmpty() || !isAuraEnabled(player.getUniqueId())) continue;
            String particleName = getConfig().getString("cosmetics.aura.ranks." + rank, "");
            if (particleName.isBlank()) continue;
            ParticleEffect effect = parseParticle(particleName);
            if (effect == null) continue;

            double y = player.getY() + 0.25;
            double radius = 0.62;
            for (int point = 0; point < 4; point++) {
                double angle = (Math.PI / 2.0) * point;
                Vector3 position = new Vector3(
                    player.getX() + Math.cos(angle) * radius,
                    y,
                    player.getZ() + Math.sin(angle) * radius
                );
                player.getLevel().addParticleEffect(position, effect);
            }
        }
    }

    /** Toggle a donor's personal aura preference, persisted by UUID. */
    private void toggleAura(Player player, String[] args) {
        UUID uuid = player.getUniqueId();
        if (getRankId(uuid).isEmpty()) {
            player.sendMessage("§cАура доступна только обладателям донат-привилегии.");
            return;
        }
        if (!getConfig().getBoolean("cosmetics.aura.enabled", true)) {
            player.sendMessage("§cАуры временно отключены администрацией.");
            return;
        }
        String choice = args.length == 0 ? "toggle" : args[0].toLowerCase(Locale.ROOT);
        boolean enabled;
        if (choice.equals("on") || choice.equals("вкл") || choice.equals("включить")) {
            enabled = true;
        } else if (choice.equals("off") || choice.equals("выкл") || choice.equals("выключить")) {
            enabled = false;
        } else if (choice.equals("toggle") || choice.equals("переключить")) {
            enabled = !isAuraEnabled(uuid);
        } else {
            player.sendMessage("§eИспользуй: /aura, /aura on или /aura off");
            return;
        }
        ranks.set("settings.aura." + uuid, enabled);
        ranks.save();
        player.sendMessage(enabled ? "§aАура включена." : "§7Аура отключена.");
    }

    private boolean isAuraEnabled(UUID uuid) {
        return ranks == null || ranks.getBoolean("settings.aura." + uuid, true);
    }

    private ParticleEffect parseParticle(String name) {
        if (name == null || name.isBlank()) return null;
        try {
            return ParticleEffect.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private List<String> privilegeIds() {
        List<String> ids = new ArrayList<>();
        for (String id : getConfig().getStringList("display-order")) {
            if (getConfig().exists("privileges." + id + ".label")) ids.add(id);
        }
        return ids;
    }

    private boolean openChestMenu(Player player, String method, String rankId) {
        Plugin menus = getServer().getPluginManager().getPlugin("NEXORA_Menus");
        if (menus == null || !menus.isEnabled()) return false;
        try {
            Object result = rankId == null
                ? menus.getClass().getMethod(method, Player.class).invoke(menus, player)
                : menus.getClass().getMethod(method, Player.class, String.class).invoke(menus, player, rankId);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("Не удалось открыть сундук-меню доната: " + error);
            return false;
        }
    }

    private void openCatalog(Player player) {
        if (openChestMenu(player, "openDonateCatalog", null)) return;
        List<String> ids = privilegeIds();
        if (ids.isEmpty()) {
            player.sendMessage("§cКаталог привилегий пока пуст.");
            return;
        }
        FormWindowSimple form = new FormWindowSimple(
            getConfig().getString("title", "§l§0NEXORA"),
            getConfig().getString("subtitle", "§7Выбери привилегию")
        );
        for (String id : ids) {
            String path = "privileges." + id;
            String name = getConfig().getString(path + ".label", id);
            String shortInfo = getConfig().getString(path + ".short", "");
            form.addButton(new ElementButton(name + (shortInfo.isEmpty() ? "" : "\n§7" + shortInfo)));
        }
        form.addButton(new ElementButton("§cЗакрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int selected = form.getResponse().getClickedButtonId();
            if (selected >= 0 && selected < ids.size()) openDetails(player, ids.get(selected));
        }));
        player.showFormWindow((FormWindow) form);
    }

    private void openDetails(Player player, String id) {
        if (openChestMenu(player, "openDonateDetails", id)) return;
        String path = "privileges." + id;
        if (!getConfig().exists(path + ".label")) {
            openCatalog(player);
            return;
        }
        StringBuilder text = new StringBuilder();
        text.append(getConfig().getString(path + ".description", "§7Описание скоро появится.")).append("\n\n");
        text.append("§l§fВОЗМОЖНОСТИ\n");
        for (String benefit : getConfig().getStringList(path + ".benefits")) text.append(benefit).append("\n");
        text.append("\n§l§fКОСМЕТИКА\n");
        text.append("§d• §fПерсональная частица-аура\n");
        text.append("§7Управление: §e/aura §7или §e/aura on/off\n");
        text.append("\n§l§fДОПОЛНИТЕЛЬНЫЕ КОМАНДЫ\n");
        for (String command : getConfig().getStringList(path + ".commands")) text.append("§e/").append(command).append("\n");
        text.append("\n§7Лимит домов: §f").append(getConfig().getInt(path + ".homes", 3));
        text.append("\n\n§l§fСТОИМОСТЬ\n").append(getConfig().getString(path + ".price", "§eСкоро на сайте"));
        if (!getConfig().getBoolean("purchase-enabled", false)) {
            text.append("\n\n§8Покупка появится после запуска сайта NEXORA.");
        }
        FormWindowSimple form = new FormWindowSimple(
            getConfig().getString(path + ".label", id),
            text.toString()
        );
        form.addButton(new ElementButton("§aНазад к привилегиям"));
        form.addButton(new ElementButton("§cЗакрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            if (form.getResponse().getClickedButtonId() == 0) openCatalog(player);
        }));
        player.showFormWindow((FormWindow) form);
    }

    /** Public API for the premium NEXCoins wallet. */
    public long getNexCoins(UUID uuid) { return nexCoins == null ? 0L : nexCoins.balance(uuid); }
    public boolean addNexCoins(UUID uuid, long amount) { return nexCoins != null && nexCoins.deposit(uuid, amount); }
    public boolean takeNexCoins(UUID uuid, long amount) { return nexCoins != null && nexCoins.withdraw(uuid, amount); }

    private String normalizeRankId(String raw) {
        String id = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return switch (id) {
            case "aurvex", "nova", "vip", "вип" -> "vip";
            case "zyreth", "pulse", "premium", "премиум" -> "premium";
            case "veloria", "vortex", "creative", "креатив" -> "creative";
            case "kryon", "eclipse", "king", "король" -> "king";
            case "nymeris", "astral", "phoenix", "феникс" -> "phoenix";
            case "solvex", "phantom", "griefer", "грифер" -> "griefer";
            case "eclyra", "sovereign", "magister", "магистр" -> "magister";
            case "nexorion", "infinity", "creator", "создатель" -> "creator";
            case "guardians", "guardian", "хранитель", "хранители" -> "guardians";
            default -> id;
        };
    }

    private void moveConfigPath(String oldPath, String newPath) {
        if (!getConfig().exists(oldPath)) return;
        if (!getConfig().exists(newPath)) getConfig().set(newPath, getConfig().get(oldPath));
        getConfig().remove(oldPath);
    }

    private void migrateLegacyConfigIds() {
        String[][] aliases = {
            {"aurvex", "vip"}, {"nova", "vip"},
            {"zyreth", "premium"}, {"pulse", "premium"},
            {"veloria", "creative"}, {"vortex", "creative"},
            {"kryon", "king"}, {"eclipse", "king"},
            {"nymeris", "phoenix"}, {"astral", "phoenix"},
            {"solvex", "griefer"}, {"phantom", "griefer"},
            {"eclyra", "magister"}, {"sovereign", "magister"},
            {"nexorion", "creator"}, {"infinity", "creator"}
        };
        for (String[] alias : aliases) {
            String oldId = alias[0], newId = alias[1];
            moveConfigPath("privileges." + oldId, "privileges." + newId);
            moveConfigPath("cosmetics.chat.formats." + oldId, "cosmetics.chat.formats." + newId);
            moveConfigPath("cosmetics.join.messages." + oldId, "cosmetics.join.messages." + newId);
            moveConfigPath("cosmetics.aura.ranks." + oldId, "cosmetics.aura.ranks." + newId);
            moveConfigPath("cosmetics.kill.ranks." + oldId, "cosmetics.kill.ranks." + newId);
        }
    }

    public String getRankId(UUID uuid) {
        if (ranks == null || uuid == null) return "";
        String cached = donorRankCache.get(uuid);
        if (cached != null && getConfig().exists("privileges." + cached + ".label")) return cached;
        String stored = ranks.getString("players." + uuid, "").toLowerCase(Locale.ROOT);
        String rank = normalizeRankId(stored);
        if (!rank.equals(stored) && !rank.isEmpty()) {
            ranks.set("players." + uuid, rank);
            ranks.save();
        }
        if (!rank.isEmpty() && getConfig().exists("privileges." + rank + ".label")) {
            donorRankCache.put(uuid, rank);
            return rank;
        }
        return "";
    }

    /** Read donor assignment asynchronously from the dedicated API service. */
    private void loadDonorRank(UUID uuid) {
        donorRanks.getDonorRank(uuid).whenComplete((assignment, error) -> runMain(() -> {
            if (error != null) {
                getLogger().warning("Could not load donor rank for " + uuid + ": " + error.getMessage());
                return;
            }
            if (assignment.isPresent()) {
                String rank = normalizeRankId(assignment.get().rankName());
                if (getConfig().exists("privileges." + rank + ".label")) {
                    donorRankCache.put(uuid, rank);
                    ranks.set("players." + uuid, rank);
                }
            } else {
                donorRankCache.remove(uuid);
                ranks.remove("players." + uuid);
            }
            ranks.save();
            refreshOnlinePlayer(uuid);
        }));
    }

    /** Import legacy YAML assignments once; existing SQLite assignments always win. */
    private void migrateLegacyDonorRanks() {
        File markerFile = new File(getDataFolder(), "donor-rank-migration.yml");
        Config marker = new Config(markerFile, Config.YAML);
        if (marker.getBoolean("completed", false)) return;

        File legacyFile = new File(getDataFolder(), "ranks.yml");
        File backup = new File(getDataFolder(), "ranks.yml.pre-api.bak");
        try {
            if (legacyFile.exists() && !backup.exists()) {
                Files.copy(legacyFile.toPath(), backup.toPath());
            }
        } catch (IOException exception) {
            getLogger().warning("Could not back up legacy donor ranks: " + exception.getMessage());
        }

        cn.nukkit.utils.ConfigSection players = ranks.getSection("players");
        List<CompletableFuture<?>> imports = new ArrayList<>();
        if (players != null) {
            for (String rawUuid : players.getKeys(false)) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(rawUuid);
                } catch (IllegalArgumentException ignored) {
                    continue;
                }
                String rank = normalizeRankId(ranks.getString("players." + rawUuid, ""));
                if (rank.isEmpty() || !getConfig().exists("privileges." + rank + ".label")) continue;
                CompletableFuture<?> importFuture = donorRanks.getDonorRank(uuid)
                    .thenCompose(existing -> existing.isPresent()
                        ? CompletableFuture.completedFuture(existing.get())
                        : donorRanks.setDonorRank(uuid, rank, null, null))
                    .thenAccept(assignment -> donorRankCache.put(uuid, normalizeRankId(assignment.rankName())))
                    .toCompletableFuture();
                imports.add(importFuture);
            }
        }
        CompletableFuture.allOf(imports.toArray(CompletableFuture[]::new)).whenComplete((ignored, error) ->
            runMain(() -> {
                if (error != null) {
                    getLogger().error("Legacy donor rank migration failed; it will retry on next startup.", error);
                    return;
                }
                marker.set("completed", true);
                marker.set("migrated-count", imports.size());
                marker.save();
                getLogger().info("Legacy donor rank assignments imported into NEXORA_DATA: " + imports.size()
                    + ". Original ranks.yml and backup were preserved.");
            })
        );
    }

    public void setRank(UUID uuid, String rank) {
        String normalized = normalizeRankId(rank);
        if (uuid == null || !getConfig().exists("privileges." + normalized + ".label")) return;
        donorRanks.setDonorRank(uuid, normalized, null, null).whenComplete((assignment, error) -> runMain(() -> {
            if (error != null) {
                getLogger().error("Could not save donor rank for " + uuid, error);
                return;
            }
            donorRankCache.put(uuid, normalized);
            ranks.set("players." + uuid, normalized); // compatibility mirror for older integrations
            ranks.save();
            refreshOnlinePlayer(uuid);
        }));
    }

    /** Grant a donation rank only when it is strictly higher than the player's current rank. */
    public boolean grantRankIfHigher(UUID uuid, String requestedRank) {
        if (uuid == null || requestedRank == null) return false;
        String[] order = {"vip", "premium", "creative", "king", "phoenix", "griefer", "magister", "creator", "guardians"};
        String target = normalizeRankId(requestedRank);
        int targetLevel = -1;
        int currentLevel = -1;
        for (int i = 0; i < order.length; i++) {
            if (order[i].equals(target)) targetLevel = i;
        }
        String current = getRankId(uuid);
        for (int i = 0; i < order.length; i++) {
            if (order[i].equals(current)) currentLevel = i;
        }
        if (targetLevel < 0 || targetLevel <= currentLevel) return false;
        setRank(uuid, target);
        return true;
    }

    public void removeRank(UUID uuid) {
        if (uuid == null) return;
        donorRanks.removeDonorRank(uuid).whenComplete((removed, error) -> runMain(() -> {
            if (error != null) {
                getLogger().error("Could not remove donor rank for " + uuid, error);
                return;
            }
            donorRankCache.remove(uuid);
            ranks.remove("players." + uuid);
            ranks.save();
            refreshOnlinePlayer(uuid);
        }));
    }

    void runMain(Runnable task) {
        getServer().getScheduler().scheduleTask(this, task);
    }

    private void refreshOnlinePlayer(UUID uuid) {
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central != null && central.isEnabled()) {
            try {
                central.getClass().getMethod("refreshPlayer", UUID.class).invoke(central, uuid);
            } catch (ReflectiveOperationException | RuntimeException exception) {
                getLogger().warning("Не удалось обновить централизованные права: " + exception.getMessage());
            }
        }
        Player player = getServer().getPlayer(uuid).orElse(null);
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (player == null || survival == null || !survival.isEnabled()) return;
        try {
            survival.getClass().getMethod("refreshRankDisplay", Player.class).invoke(survival, player);
        } catch (ReflectiveOperationException exception) {
            getLogger().warning("Не удалось обновить отображение ранга: " + exception.getMessage());
        }
    }

    public String getPrefix(UUID uuid) {
        String rank = getRankId(uuid);
        return rank.isEmpty() ? "" : getConfig().getString("privileges." + rank + ".label", "");
    }

    public int getHomesLimit(UUID uuid) {
        String rank = getRankId(uuid);
        return rank.isEmpty() ? -1 : getConfig().getInt("privileges." + rank + ".homes", 3);
    }

    public boolean hasKit(UUID uuid, String kit) {
        if (kit == null || kit.isBlank()) return false;
        Plugin staff = getServer().getPluginManager().getPlugin("NEXORA_AdminRanks");
        if (staff != null && staff.isEnabled()) {
            try {
                Object allowed = staff.getClass().getMethod("hasKit", UUID.class, String.class).invoke(staff, uuid, kit);
                if (Boolean.TRUE.equals(allowed)) return true;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Fall through to the donation-rank configuration.
            }
        }
        String rank = getRankId(uuid);
        return !rank.isEmpty() && getConfig().getStringList("privileges." + rank + ".kits").contains(kit);
    }

    /** Compatibility API: permission policy is owned by NEXORA_Permissions. */
    public boolean hasPermission(UUID uuid, String permission) {
        return hasCentralPermission(uuid, permission);
    }

    /** Compatibility API: command policy is owned by NEXORA_Permissions. */
    public boolean hasCommand(UUID uuid, String command) {
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central == null || !central.isEnabled() || uuid == null) return false;
        try {
            Object result = central.getClass().getMethod("hasCommand", UUID.class, String.class)
                    .invoke(central, uuid, command);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("NEXORA_Permissions command check failed: " + error.getMessage());
            return false;
        }
    }

    /** Alias for plugins that prefer an access-oriented API name. */
    public boolean hasAccess(UUID uuid, String permission) {
        return hasCentralPermission(uuid, permission);
    }
} catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
    }

    /**
     * Unified command policy for NEXORA integrations.
     * Staff ranks are checked first; an explicit "*" preserves legacy staff access.
     * Donation ranks retain the existing managed-commands allow-list behavior.
     */
    public boolean hasCommand(UUID uuid, String command) {
        String normalized = normalizeCommand(command);
        if (normalized.isEmpty()) return false;

        String staffRank = getStaffRankId(uuid);
        if (!staffRank.isEmpty()) {
            List<String> allowed = getConfig().getStringList("staff-ranks." + staffRank + ".commands");
            List<String> defaults = getConfig().getStringList("default-commands");
            if (allowed.contains("*") || allowed.contains(normalized) || defaults.contains(normalized)) return true;
            // A staff member who also owns a donor rank keeps the donor perks (e.g. /god, /fly).
            String donorRank = getRankId(uuid);
            return !donorRank.isEmpty() && getConfig().getStringList("privileges." + donorRank + ".commands").contains(normalized);
        }

        if (!getConfig().getStringList("managed-commands").contains(normalized)) return true;
        String rank = getRankId(uuid);
        List<String> allowed = rank.isEmpty()
            ? getConfig().getStringList("default-commands")
            : getConfig().getStringList("privileges." + rank + ".commands");
        return allowed.contains("*") || allowed.contains(normalized);
    }

    private String normalizeCommand(String command) {
        String value = command == null ? "" : command.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", "");
        if (value.isEmpty()) return "";
        // Namespaced command forms must use the same access list as ordinary aliases.
        int namespaceSeparator = value.lastIndexOf(':');
        if (namespaceSeparator >= 0 && namespaceSeparator + 1 < value.length()) {
            value = value.substring(namespaceSeparator + 1);
        }
        return switch (value) {
            case "bal", "money" -> "balance";
            case "gm" -> "gamemode";
            case "teleport" -> "tp";
            case "w", "tell", "whisper" -> "msg";
            case "r" -> "reply";
            case "ec" -> "enderchest";
            case "apanel" -> "adminpanel";
            case "ac" -> "adminchat";
            case "market", "auction" -> "ah";
            case "dungeons", "подземелье" -> "dungeon";
            case "menus" -> "menu";
            case "farm" -> "farmitems";
            case "v" -> "vanish";
            case "warps" -> "warp";
            case "kits", "набор", "наборы" -> "kit";
            case "clans" -> "clan";
            case "raids", "рейд" -> "raid";
            case "кейс", "кейсы" -> "cases";
            case "косметика", "косметики" -> "cosmetics";
            case "beast" -> "beasts";
            case "auras", "аура", "ауры" -> "aura";
            case "диски" -> "disks";
            case "quest", "задания" -> "quests";
            case "seller", "sellmenu" -> "sell";
            case "донат", "привилегии" -> "donate";
            case "arts", "artifacts" -> "dshop";
            case "beast-aura", "beastauras" -> "beastaura";
            case "meteorite" -> "meteor";
            case "holo", "hologram" -> "floattext";
            case "nx" -> "nexora";
            case "nexoraplugins", "nplugins", "npl" -> "plugin";
            case "префикс", "преф" -> "prefix";
            case "enchantments", "зачарования" -> "ce";
            default -> value;
        };
    }

    /** Unified permission-node check for donation and administrative ranks. */
    public boolean hasPermission(UUID uuid, String permission) {
        if (permission == null || permission.isBlank()) return false;
        String normalized = permission.trim().toLowerCase(Locale.ROOT);

        String staffRank = getStaffRankId(uuid);
        if (!staffRank.isEmpty()) {
            List<String> allowed = getConfig().getStringList("staff-ranks." + staffRank + ".permissions");
            if (allowed.contains("*") || allowed.contains(normalized)) return true;
        }

        String rank = getRankId(uuid);
        return !rank.isEmpty() && getConfig().getStringList("privileges." + rank + ".permissions").contains(normalized);
    }

    /** Alias for plugins that prefer an access-oriented API name. */
    public boolean hasAccess(UUID uuid, String permission) {
        return hasPermission(uuid, permission);
    }
}
