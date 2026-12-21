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
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
    private final Map<UUID, Object> attachments = new LinkedHashMap<>();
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
        for (Player player : getServer().getOnlinePlayers().values()) removeAttachment(player);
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

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp() || sender.hasPermission(permission)) return true;
        return sender instanceof Player player && hasPermission(player.getUniqueId(), permission);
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
                for (Player player : getServer().getOnlinePlayers().values()) applyRankPermissions(player);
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

    /**
     * Ask NEXORA_Donate first: it owns the unified policy for both staff and donor ranks.
     * RankService remains the persistence source for administrative assignments.
     */
    private Boolean checkUnifiedDonatePolicy(String method, UUID playerId, String value) {
        Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate == null || !donate.isEnabled()) return null;
        try {
            Object result = donate.getClass()
                    .getMethod(method, UUID.class, String.class)
                    .invoke(donate, playerId, value);
            return result instanceof Boolean allowed ? allowed : null;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().warning("NEXORA_Donate unified policy call failed (" + method + "): "
                    + exception.getMessage());
            return null;
        }
    }

    /** Unified permission check; SQLite definitions are the fallback if Donate is unavailable. */
    public boolean hasPermission(UUID playerId, String permission) {
        if (playerId == null || permission == null || permission.isBlank()) return false;
        Boolean unified = checkUnifiedDonatePolicy("hasPermission", playerId, permission);
        if (Boolean.TRUE.equals(unified)) return true;
        // Keep permissions configured on the administrative rank itself as well.
        // Donate contributes donor/staff policy; SQLite contributes rank-specific
        // permissions and wildcard inheritance configured in NEXORA_AdminRanks.
        String rank = getAdminRankId(playerId);
        return !rank.isEmpty() && matchesPermission(effectivePermissions(rank), permission);
    }

    /** Unified command check; Donate applies aliases, managed commands and donor fallback. */
    public boolean hasCommand(UUID playerId, String command) {
        if (playerId == null || command == null || command.isBlank()) return false;
        Boolean unified = checkUnifiedDonatePolicy("hasCommand", playerId, command);
        // Donate grants commands from its unified staff/donor policy first.
        // If it does not grant this command, keep the AdminRanks allow-list as
        // a second configurable source instead of making Donate's false final.
        if (Boolean.TRUE.equals(unified)) return true;
        String rank = getAdminRankId(playerId);
        if (rank.isEmpty()) return false;
        String normalized = command.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("/")) normalized = normalized.substring(1);
        int space = normalized.indexOf(' ');
        if (space >= 0) normalized = normalized.substring(0, space);
        for (String value : getConfig().getStringList("staff-commands." + rank)) {
            String candidate = value.toLowerCase(Locale.ROOT).trim();
            if (candidate.equals("*") || candidate.equals(normalized)) return true;
        }
        return false;
    }

    private void seedDefaultRanks() {
        for (int i = 0; i < RANK_TABLE.length; i++) {
            String id = RANK_TABLE[i][0];
            String label = getConfig().getString("ranks." + id + ".label", RANK_TABLE[i][1]);
            Set<String> configuredPermissions = new LinkedHashSet<>(
                    getConfig().getStringList("permissions." + id));
            Rank existing = await(rankService.getRank(id), "read rank").orElse(null);

            // The YAML config remains the source of the legacy permission set.
            // Merge it into SQLite on every startup so ranks created by an older
            // API version cannot silently keep an empty permission list.
            LinkedHashSet<String> mergedPermissions = new LinkedHashSet<>();
            if (existing != null) mergedPermissions.addAll(existing.permissions());
            mergedPermissions.addAll(configuredPermissions);

            // The staff ladder is a real parent hierarchy: each higher rank inherits
            // every permission from the rank directly below it.
            String parent = i == 0 ? null : RANK_TABLE[i - 1][0];
            Rank rank = new Rank(
                    id,
                    existing == null ? label : existing.displayName(),
                    existing == null || existing.prefix().isBlank() ? label : existing.prefix(),
                    existing == null ? "" : existing.suffix(),
                    i * 10,
                    parent,
                    mergedPermissions
            );
            if (existing == null
                    || !existing.permissions().equals(rank.permissions())
                    || !java.util.Objects.equals(existing.parentRank(), parent)
                    || existing.weight() != i * 10) {
                await(rankService.saveRank(rank), "synchronize default rank hierarchy and permissions");
            }
        }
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
                    applyRankPermissions(player);
                    refreshRankDisplay(player);
                }));
    }

    private void refreshOnlinePlayer(UUID id) {
        Player player = getServer().getPlayer(id).orElse(null);
        if (player == null) return;
        applyRankPermissions(player);
        refreshRankDisplay(player);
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

    private void applyRankPermissions(Player player) {
        removeAttachment(player);
        String rank = getAdminRankId(player.getUniqueId());
        if (rank.isEmpty()) return;
        try {
            Method add = player.getClass().getMethod("addAttachment", Plugin.class);
            Object attachment = add.invoke(player, this);
            Method set = attachment.getClass().getMethod("setPermission", String.class, boolean.class);
            for (String node : effectivePermissions(rank)) {
                if (!node.equals("*")) set.invoke(attachment, node, true);
            }
            attachments.put(player.getUniqueId(), attachment);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            getLogger().warning("Could not apply permissions for " + player.getName() + ": " + ex.getMessage());
        }
    }

    private Set<String> effectivePermissions(String rankName) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        LinkedHashSet<String> visited = new LinkedHashSet<>();
        String current = normalize(rankName);
        while (current != null && visited.add(current)) {
            Rank rank = definitions.get(current);
            if (rank == null) break;
            for (String permission : rank.permissions()) result.add(permission.toLowerCase(Locale.ROOT));
            current = rank.parentRank() == null ? null : normalize(rank.parentRank());
        }
        return result;
    }

    private boolean matchesPermission(Set<String> permissions, String requested) {
        String wanted = requested.toLowerCase(Locale.ROOT);
        if (permissions.contains("*") || permissions.contains(wanted)) return true;
        String[] parts = wanted.split("\\.");
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < parts.length - 1; i++) {
            if (i > 0) prefix.append('.');
            prefix.append(parts[i]);
            if (permissions.contains(prefix + ".*")) return true;
        }
        return false;
    }

    private void removeAttachment(Player player) {
        Object attachment = attachments.remove(player.getUniqueId());
        if (attachment == null) return;
        try {
            for (Method method : player.getClass().getMethods()) {
                if (method.getName().equals("removeAttachment") && method.getParameterCount() == 1) {
                    method.invoke(player, attachment);
                    break;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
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
