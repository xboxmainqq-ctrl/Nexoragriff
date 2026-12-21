package ru.nexora.adminranks;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.rank.PlayerRank;
import ru.nexora.api.rank.Rank;
import ru.nexora.api.rank.RankService;

import java.io.File;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

public final class NEXORAAdminRanks extends PluginBase implements Listener {
    private static final String[][] RANK_TABLE = {
        {"junior_helper", "§7МЛ. ХЕЛПЕР"},
        {"helper", "§aХЕЛПЕР"},
        {"senior_helper", "§2СТ. ХЕЛПЕР"},
        {"junior_moder", "§bМЛ. МОДЕР"},
        {"moder", "§9МОДЕР"},
        {"senior_moder", "§3СТ. МОДЕР"},
        {"admin", "§cАДМИН"},
        {"staff", "§6ВЛАДЕЛЕЦ"}
    };
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    private static final Map<String, Integer> LEVELS = new LinkedHashMap<>();
    private static final Map<String, Integer> DEFAULT_HOMES = Map.of(
        "junior_helper", 3, "helper", 3, "senior_helper", 5,
        "junior_moder", 5, "moder", 10, "senior_moder", 10,
        "admin", 20, "staff", 30
    );
    private static final List<String> BASIC_KITS = List.of("start", "daily");
    private static final List<String> FULL_KITS = List.of("start", "daily", "vip");
    private static final Map<String, String> ALIASES = Map.ofEntries(
        Map.entry("chief_admin", "staff"), Map.entry("chiefadmin", "staff"),
        Map.entry("main_admin", "staff"), Map.entry("glav_admin", "staff"),
        Map.entry("glavadmin", "staff"), Map.entry("owner", "staff"),
        Map.entry("владелец", "staff"), Map.entry("ml_helper", "junior_helper"),
        Map.entry("старший_хелпер", "senior_helper"),
        Map.entry("старший_модер", "senior_moder")
    );

    private final Map<UUID, PlayerRank> assignments = new LinkedHashMap<>();
    private final Map<String, Rank> definitions = new LinkedHashMap<>();
    private RankService rankService;
    private Config legacyRanks;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        saveDefaultConfig();
        ensureAccessDefaults();

        NEXORAAPI api = NEXORAAPI.getInstance();
        if (api == null || api.getServiceManager() == null) {
            getLogger().error("NEXORA_API is not initialized. NEXORA_AdminRanks cannot start.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        rankService = api.getServiceManager().get(RankService.class).orElse(null);
        if (rankService == null) {
            getLogger().error("RankService is unavailable. Check that NEXORA_DATA loaded successfully.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        legacyRanks = new Config(new File(getDataFolder(), "ranks.yml"), 2);
        try {
            seedDefaultRanks();
            loadRankDefinitions();
            migrateLegacyAssignments();
            for (Player player : getServer().getOnlinePlayers().values()) refreshPlayerRank(player);
        } catch (Exception exception) {
            getLogger().error("Could not initialize NEXORA ranks from NEXORA_DATA.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, () -> {
            for (Player player : getServer().getOnlinePlayers().values()) refreshPlayerRank(player);
        }, 20 * 30);
        getLogger().info("NEXORA_AdminRanks enabled through NEXORA_API / RankService (SQLite).");
    }

    @Override
    public void onDisable() {
        assignments.clear();
        definitions.clear();
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        refreshPlayerRank(event.getPlayer());
    }

    /**
     * One-time additive migration for servers that already have an older config.yml.
     * saveDefaultConfig() does not replace existing files, so new panel and helper
     * permissions must be merged into the installed config without deleting custom entries.
     */
    private void ensureAccessDefaults() {
        if (getConfig().getInt("access-schema-version", 0) >= 1) return;

        Map<String, List<String>> permissionDefaults = Map.of(
            "junior_helper", List.of("nexora.staff.chat", "nexora.staff.report",
                "nexora.adminpanel.access", "nexora.adminpanel.chat"),
            "helper", List.of("nexora.staff.chat", "nexora.staff.report", "nexora.staff.kick",
                "nexora.staff.mute", "nexora.staff.unmute", "nexora.adminpanel.access",
                "nexora.adminpanel.chat"),
            "senior_helper", List.of("nexora.staff.chat", "nexora.staff.report", "nexora.staff.kick",
                "nexora.staff.mute", "nexora.staff.unmute", "nexora.staff.teleport",
                "nexora.adminpanel.access", "nexora.adminpanel.chat"),
            "junior_moder", List.of("nexora.staff.*", "nexora.moderation.warn",
                "nexora.adminpanel.access", "nexora.adminpanel.chat"),
            "moder", List.of("nexora.staff.*", "nexora.moderation.warn", "nexora.moderation.ban",
                "nexora.moderation.unban", "nexora.moderation.tempban", "nexora.moderation.invsee",
                "nexora.adminpanel.access", "nexora.adminpanel.chat"),
            "senior_moder", List.of("nexora.staff.*", "nexora.moderation.*",
                "nexora.adminpanel.access", "nexora.adminpanel.chat"),
            "admin", List.of("nexora.staff.*", "nexora.moderation.*", "nexora.admin.economy",
                "nexora.admin.warps", "nexora.admin.server", "nexora.admin.manage",
                "nexora.adminranks.manage", "nexora.adminpanel.access", "nexora.adminpanel.chat"),
            "staff", List.of("*")
        );

        Map<String, List<String>> commandDefaults = Map.of(
            "junior_helper", List.of("adminpanel", "adminchat", "reports"),
            "helper", List.of("adminpanel", "adminchat", "reports", "kick", "mute", "unmute"),
            "senior_helper", List.of("adminpanel", "adminchat", "reports", "kick", "mute", "unmute", "tp", "tphere"),
            "junior_moder", List.of("adminpanel", "adminchat", "reports", "kick", "mute", "unmute", "warn", "tp", "tphere"),
            "moder", List.of("adminpanel", "adminchat", "reports", "kick", "mute", "unmute", "warn",
                "ban", "unban", "tempban", "tp", "tphere", "invsee"),
            "senior_moder", List.of("adminpanel", "adminchat", "reports", "kick", "mute", "unmute", "warn",
                "ban", "unban", "tempban", "ipban", "tp", "tphere", "invsee"),
            "admin", List.of("adminpanel", "adminchat")
        );

        mergeConfigListDefaults("permissions", permissionDefaults);
        mergeConfigListDefaults("staff-commands", commandDefaults);
        getConfig().set("access-schema-version", 1);
        saveConfig();
        getLogger().info("Administrative rank access defaults migrated into config.yml.");
    }

    private void mergeConfigListDefaults(String section, Map<String, List<String>> defaults) {
        for (Map.Entry<String, List<String>> entry : defaults.entrySet()) {
            String path = section + "." + entry.getKey();
            List<String> merged = new ArrayList<>(getConfig().getStringList(path));
            for (String value : entry.getValue()) {
                if (!merged.contains(value)) merged.add(value);
            }
            getConfig().set(path, merged);
        }
    }

    private static String normalize(String raw) {
        String id = raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim().replace('-', '_');
        return ALIASES.getOrDefault(id, id);
    }

    private int level(String rank) {
        return LEVELS.getOrDefault(normalize(rank), -1);
    }

    private boolean hasCentralPermission(UUID playerId, String permission) {
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central == null || !central.isEnabled() || playerId == null) return false;
        try {
            Object result = central.getClass().getMethod("hasPermission", UUID.class, String.class)
                    .invoke(central, playerId, permission);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("NEXORA_Permissions check failed: " + error.getMessage());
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
        if (!command.getName().equalsIgnoreCase("adminrank")) return false;
        if (!hasUnifiedPermission(sender, "nexora.adminranks.manage")) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help") || args[0].equalsIgnoreCase("list")) {
            sender.sendMessage("§6Администрация NEXORA §8— §fкоманды:");
            sender.sendMessage("§e/adminrank <игрок> <ранг|remove> §7— выдать или снять ранг");
            sender.sendMessage("§e/adminrank info <игрок> §7— посмотреть ранг");
            sender.sendMessage("§e/adminrank list §7— список рангов");
            sender.sendMessage("§e/adminrank reload §7— перезагрузить настройки");
            sender.sendMessage("§7Ранги: " + String.join(", ", LABELS.keySet()));
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            try {
                loadRankDefinitions();
                for (Player player : getServer().getOnlinePlayers().values()) refreshPermissions(player.getUniqueId());
                sender.sendMessage("§aНастройки NEXORA_AdminRanks перезагружены.");
            } catch (Exception exception) {
                sender.sendMessage("§cНе удалось обновить ранги: " + exception.getMessage());
                getLogger().error("Rank reload failed.", exception);
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("info")) {
            if (args.length < 2) {
                sender.sendMessage("§eИспользование: /adminrank info <игрок>");
                return true;
            }
            Player target = getServer().getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage("§cИгрок должен быть онлайн.");
                return true;
            }
            String rank = getAdminRankId(target.getUniqueId());
            PlayerRank assignment = assignments.get(target.getUniqueId());
            sender.sendMessage("§6" + target.getName() + "§7: " +
                (rank.isEmpty() ? "§fбез административного ранга" : getPrefix(target.getUniqueId())));
            if (assignment != null && assignment.expiresAt() != null) {
                sender.sendMessage("§7Истекает: §f" + assignment.expiresAt());
            }
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§eИспользование: /adminrank <игрок> <ранг|remove>");
            return true;
        }
        Player target = getServer().getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage("§cИгрок должен быть онлайн.");
            return true;
        }
        String requested = normalize(args[1]);
        String current = getAdminRankId(target.getUniqueId());
        int actorLevel = sender instanceof Player actor
                ? level(getAdminRankId(actor.getUniqueId())) : Integer.MAX_VALUE;
        if (!sender.isOp() && actorLevel <= level(current)) {
            sender.sendMessage("§cНельзя изменять ранг игрока с равным или более высоким уровнем.");
            return true;
        }
        if (requested.equals("remove") || requested.equals("none")) {
            if (!sender.isOp() && current.equals("staff")) {
                sender.sendMessage("§cСнять ранг владельца может только оператор.");
                return true;
            }
            try {
                removeRank(target.getUniqueId());
                sender.sendMessage("§aАдминистративный ранг снят с " + target.getName() + ".");
                target.sendMessage("§7Твой административный ранг снят.");
            } catch (Exception exception) {
                sender.sendMessage("§cНе удалось снять ранг: " + exception.getMessage());
            }
            return true;
        }
        if (!LABELS.containsKey(requested)) {
            sender.sendMessage("§cНеизвестный ранг. Используй /adminrank list.");
            return true;
        }
        if (!sender.isOp() && level(requested) >= actorLevel) {
            sender.sendMessage("§cНельзя выдать ранг равный или выше своего.");
            return true;
        }
        if (requested.equals("staff") && !sender.isOp()) {
            sender.sendMessage("§cРанг владельца может выдать только оператор.");
            return true;
        }
        try {
            setRank(target.getUniqueId(), requested);
            sender.sendMessage("§aВыдан ранг " + LABELS.get(requested) + " §aигроку " + target.getName() + ".");
            target.sendMessage("§aТебе выдан административный ранг " + LABELS.get(requested) + "§a.");
        } catch (Exception exception) {
            sender.sendMessage("§cНе удалось выдать ранг: " + exception.getMessage());
            getLogger().error("Could not assign rank " + requested + " to " + target.getName(), exception);
        }
        return true;
    }

    public String getAdminRankId(UUID id) {
        if (id == null) return "";
        PlayerRank assignment = assignments.get(id);
        if (assignment == null || assignment.isExpired(Instant.now())) return "";
        String rank = normalize(assignment.rankName());
        return LABELS.containsKey(rank) ? rank : "";
    }

    /** Compatibility entry point retained for Survival's RankBridge. */
    public void setRank(UUID id, String rank) {
        if (id == null) return;
        String normalized = normalize(rank);
        if (!LABELS.containsKey(normalized)) return;
        PlayerRank assigned = await(rankService.setPlayerRank(id, normalized, null, null), "assign rank");
        assignments.put(id, assigned);
        refreshOnlinePlayer(id);
    }

    /** Compatibility entry point retained for Survival's RankBridge. */
    public void removeRank(UUID id) {
        if (id == null) return;
        await(rankService.removePlayerRank(id), "remove rank");
        assignments.remove(id);
        refreshOnlinePlayer(id);
    }

    public String getPrefix(UUID id) {
        String rank = getAdminRankId(id);
        if (rank.isEmpty()) return "";
        Rank definition = definitions.get(rank);
        return definition == null || definition.prefix().isEmpty()
                ? LABELS.get(rank) : definition.prefix();
    }

    public int getHomesLimit(UUID id) {
        String rank = getAdminRankId(id);
        if (rank.isEmpty()) return -1;
        return getConfig().getInt("ranks." + rank + ".homes", DEFAULT_HOMES.get(rank));
    }

    public boolean hasKit(UUID id, String kit) {
        String rank = getAdminRankId(id);
        if (rank.isEmpty()) return false;
        List<String> kits = getConfig().exists("ranks." + rank + ".kits")
            ? getConfig().getStringList("ranks." + rank + ".kits")
            : (level(rank) <= 3 ? BASIC_KITS : FULL_KITS);
        return kits.contains(kit);
    }

    /** Compatibility API: all permission policy is delegated to NEXORA_Permissions. */
    public boolean hasPermission(UUID playerId, String permission) {
        return hasCentralPermission(playerId, permission);
    }

    /** Compatibility API: all command policy is delegated to NEXORA_Permissions. */
    public boolean hasCommand(UUID playerId, String command) {
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central == null || !central.isEnabled() || playerId == null) return false;
        try {
            Object result = central.getClass().getMethod("hasCommand", UUID.class, String.class)
                    .invoke(central, playerId, command);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("NEXORA_Permissions command check failed: " + error.getMessage());
            return false;
        }
    }

    private void seedDefaultRanks() {
        boolean configChanged = false;
        LinkedHashSet<String> inheritedPermissions = new LinkedHashSet<>();
        for (int i = 0; i < RANK_TABLE.length; i++) {
            String id = RANK_TABLE[i][0];
            String label = getConfig().getString("ranks." + id + ".label", RANK_TABLE[i][1]);
            Rank existing = await(rankService.getRank(id), "read rank").orElse(null);

            // Preserve any permissions stored by older versions before moving policy
            // out of NEXORA_DATA and into NEXORA_Permissions.
            LinkedHashSet<String> migratedPermissions = new LinkedHashSet<>(inheritedPermissions);
            migratedPermissions.addAll(getConfig().getStringList("permissions." + id));
            if (existing != null) migratedPermissions.addAll(existing.permissions());
            inheritedPermissions = new LinkedHashSet<>(migratedPermissions);
            if (!migratedPermissions.equals(new LinkedHashSet<>(getConfig().getStringList("permissions." + id)))) {
                getConfig().set("permissions." + id, new ArrayList<>(migratedPermissions));
                configChanged = true;
            }

            // RankService stores rank identity and hierarchy only; permission policy
            // is imported by NEXORA_Permissions from this config during its startup.
            String parent = i == 0 ? null : RANK_TABLE[i - 1][0];
            Rank rank = new Rank(
                    id,
                    existing == null ? label : existing.displayName(),
                    existing == null || existing.prefix().isBlank() ? label : existing.prefix(),
                    existing == null ? "" : existing.suffix(),
                    i * 10,
                    parent,
                    new LinkedHashSet<>()
            );
            if (existing == null
                    || !existing.permissions().isEmpty()
                    || !java.util.Objects.equals(existing.parentRank(), parent)
                    || existing.weight() != i * 10) {
                await(rankService.saveRank(rank), "synchronize rank identity and hierarchy");
            }
        }
        if (configChanged) saveConfig();
    }

    private void loadRankDefinitions() {
        definitions.clear();
        for (Rank rank : await(rankService.getRanks(), "load ranks")) {
            definitions.put(normalize(rank.name()), rank);
        }
    }

    private void migrateLegacyAssignments() {
        File markerFile = new File(getDataFolder(), "rank-migration.yml");
        Config marker = new Config(markerFile, 2);
        if (marker.getBoolean("completed", false)) return;

        int migrated = 0;
        ConfigSectionView:
        {
            cn.nukkit.utils.ConfigSection players = legacyRanks.getSection("players");
            if (players != null) {
                for (String rawUuid : players.getKeys(false)) {
                    UUID uuid;
                    try {
                        uuid = UUID.fromString(rawUuid);
                    } catch (IllegalArgumentException ignored) {
                        continue;
                    }
                    String rank = normalize(players.getString(rawUuid, ""));
                    if (!LABELS.containsKey(rank)) continue;
                    if (await(rankService.getPlayerRank(uuid), "check legacy assignment").isPresent()) continue;
                    await(rankService.setPlayerRank(uuid, rank, null, null), "migrate legacy assignment");
                    migrated++;
                }
            }
        }
        marker.set("completed", true);
        marker.set("migrated-count", migrated);
        marker.save();
        getLogger().info("Legacy admin ranks migrated to NEXORA_DATA: " + migrated
                + ". Original ranks.yml has been preserved.");
    }

    private void refreshPlayerRank(Player player) {
        UUID id = player.getUniqueId();
        rankService.getPlayerRank(id).whenComplete((assignment, error) ->
                getServer().getScheduler().scheduleTask(this, () -> {
                    if (!player.isOnline()) return;
                    if (error != null) {
                        getLogger().warning("Could not load rank for " + player.getName() + ": " + error.getMessage());
                        return;
                    }
                    if (assignment.isPresent()) assignments.put(id, assignment.get());
                    else assignments.remove(id);
                    refreshPermissions(id);
                    refreshRankDisplay(player);
                }));
    }

    private void refreshOnlinePlayer(UUID id) {
        Player player = getServer().getPlayer(id).orElse(null);
        if (player == null) return;
        refreshPermissions(id);
        refreshRankDisplay(player);
    }

    private void refreshPermissions(UUID id) {
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central == null || !central.isEnabled()) return;
        try {
            central.getClass().getMethod("refreshPlayer", UUID.class).invoke(central, id);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("Could not refresh centralized permissions: " + error.getMessage());
        }
    }

    private void refreshRankDisplay(Player player) {
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null || !survival.isEnabled()) return;
        try {
            survival.getClass().getMethod("refreshRankDisplay", Player.class).invoke(survival, player);
        } catch (ReflectiveOperationException ex) {
            getLogger().warning("Could not refresh rank display: " + ex.getMessage());
        }
    }

    private <T> T await(CompletionStage<T> stage, String operation) {
        try {
            return stage.toCompletableFuture().get(10, TimeUnit.SECONDS);
        } catch (Exception exception) {
            throw new IllegalStateException("NEXORA_DATA operation failed: " + operation, exception);
        }
    }

    static {
        for (int i = 0; i < RANK_TABLE.length; i++) {
            LABELS.put(RANK_TABLE[i][0], RANK_TABLE[i][1]);
            LEVELS.put(RANK_TABLE[i][0], i);
        }
    }
}
