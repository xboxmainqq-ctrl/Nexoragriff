package ru.nexora.adminranks;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerCommandPreprocessEvent;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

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
    private static final Map<String, String> COMMAND_ALIASES = Map.ofEntries(
        Map.entry("bal", "balance"), Map.entry("money", "balance"),
        Map.entry("tell", "msg"), Map.entry("w", "msg"), Map.entry("whisper", "msg"),
        Map.entry("t", "msg"), Map.entry("r", "reply"),
        Map.entry("ec", "enderchest"), Map.entry("ender", "enderchest"),
        Map.entry("gm", "gamemode"), Map.entry("gmc", "gamemode"),
        Map.entry("gms", "gamemode"), Map.entry("gma", "gamemode"),
        Map.entry("tpahere", "tphere"), Map.entry("van", "vanish"),
        Map.entry("v", "vanish"), Map.entry("apanel", "adminpanel"), Map.entry("ap", "adminpanel")
    );
    private static final Set<String> EXPANDED_PERMISSION_NODES = Set.of(
        "nexora.staff.chat", "nexora.staff.report", "nexora.staff.kick",
        "nexora.staff.mute", "nexora.staff.unmute", "nexora.staff.teleport",
        "nexora.moderation.warn", "nexora.moderation.ban", "nexora.moderation.unban",
        "nexora.moderation.tempban", "nexora.moderation.ipban", "nexora.moderation.invsee",
        "nexora.admin.economy", "nexora.admin.warps", "nexora.admin.server",
        "nexora.admin.manage", "nexora.adminranks.manage"
    );
    private static final Map<String, String> ALIASES = Map.ofEntries(
        Map.entry("chief_admin", "staff"), Map.entry("chiefadmin", "staff"),
        Map.entry("main_admin", "staff"), Map.entry("glav_admin", "staff"),
        Map.entry("glavadmin", "staff"), Map.entry("owner", "staff"),
        Map.entry("владелец", "staff"), Map.entry("ml_helper", "junior_helper"),
        Map.entry("старший_хелпер", "senior_helper"),
        Map.entry("старший_модер", "senior_moder")
    );

    private Config ranks;
    private final Map<UUID, Object> attachments = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        saveDefaultConfig();
        ranks = new Config(new File(getDataFolder(), "ranks.yml"), 2);
        getServer().getPluginManager().registerEvents(this, this);
        for (Player player : getServer().getOnlinePlayers().values()) applyRankPermissions(player);
        getLogger().info("Система рангов администрации NEXORA загружена.");
    }

    @Override
    public void onDisable() {
        for (Player player : getServer().getOnlinePlayers().values()) removeAttachment(player);
        if (ranks != null) ranks.save();
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        applyRankPermissions(event.getPlayer());
    }

    @EventHandler
    public void onStaffCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (getAdminRankId(player.getUniqueId()).isEmpty()) return;
        String message = event.getMessage();
        if (message == null || !message.startsWith("/")) return;
        String commandName = message.substring(1).trim().split("\\s+", 2)[0];
        if (!hasCommand(player.getUniqueId(), commandName)) {
            event.setCancelled(true);
            player.sendMessage("§cУ твоего административного ранга нет доступа к этой команде.");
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
        if (sender instanceof Player player) return hasPermission(player.getUniqueId(), permission);
        return false;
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
            ranks.reload();
            for (Player player : getServer().getOnlinePlayers().values()) applyRankPermissions(player);
            sender.sendMessage("§aНастройки NEXORA_AdminRanks перезагружены.");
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
            sender.sendMessage("§6" + target.getName() + "§7: " +
                (rank.isEmpty() ? "§fбез административного ранга" : LABELS.get(rank)));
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
        int actorLevel = sender instanceof Player actor ? level(getAdminRankId(actor.getUniqueId())) : Integer.MAX_VALUE;
        if (!sender.isOp() && actorLevel <= level(current)) {
            sender.sendMessage("§cНельзя изменять ранг игрока с равным или более высоким уровнем.");
            return true;
        }
        if (requested.equals("remove") || requested.equals("none")) {
            if (!sender.isOp() && current.equals("staff")) {
                sender.sendMessage("§cСнять ранг владельца может только оператор.");
                return true;
            }
            removeRank(target.getUniqueId());
            sender.sendMessage("§aАдминистративный ранг снят с " + target.getName() + ".");
            target.sendMessage("§7Твой административный ранг снят.");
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
        setRank(target.getUniqueId(), requested);
        sender.sendMessage("§aВыдан ранг " + LABELS.get(requested) + " §aигроку " + target.getName() + ".");
        target.sendMessage("§aТебе выдан административный ранг " + LABELS.get(requested) + "§a.");
        return true;
    }

    public String getAdminRankId(UUID id) {
        if (ranks == null || id == null) return "";
        String rank = normalize(ranks.getString("players." + id, ""));
        return LABELS.containsKey(rank) ? rank : "";
    }

    public void setRank(UUID id, String rank) {
        String normalized = normalize(rank);
        if (!LABELS.containsKey(normalized)) return;
        ranks.set("players." + id, normalized);
        ranks.save();
        refreshOnlinePlayer(id);
    }

    public void removeRank(UUID id) {
        ranks.remove("players." + id);
        ranks.save();
        refreshOnlinePlayer(id);
    }

    public String getPrefix(UUID id) {
        String rank = getAdminRankId(id);
        return rank.isEmpty() ? "" : LABELS.get(rank);
    }

    public int getHomesLimit(UUID id) {
        String rank = getAdminRankId(id);
        return rank.isEmpty() ? -1 : getConfig().getInt("ranks." + rank + ".homes", DEFAULT_HOMES.get(rank));
    }

    public boolean hasKit(UUID id, String kit) {
        String rank = getAdminRankId(id);
        if (rank.isEmpty()) return false;
        List<String> kits = getConfig().exists("ranks." + rank + ".kits")
            ? getConfig().getStringList("ranks." + rank + ".kits")
            : (level(rank) <= 3 ? BASIC_KITS : FULL_KITS);
        return kits.contains(kit);
    }

    /** Public permission API for NEXORA plugins and command integrations. */
    public boolean hasPermission(UUID playerId, String permission) {
        if (playerId == null || permission == null || permission.isBlank()) return false;
        String rank = getAdminRankId(playerId);
        if (rank.isEmpty()) return false;
        List<String> granted = getConfig().getStringList("permissions." + rank);
        String wanted = permission.toLowerCase(Locale.ROOT);
        for (String node : granted) {
            String value = node.toLowerCase(Locale.ROOT).trim();
            if (value.equals("*") || value.equals(wanted)) return true;
            if (value.endsWith(".*") && wanted.startsWith(value.substring(0, value.length() - 1))) return true;
        }
        return false;
    }

    /** Checks whether an administrative rank is allowed to use a command. */
    public boolean hasCommand(UUID playerId, String command) {
        if (playerId == null || command == null || command.isBlank()) return false;
        String rank = getAdminRankId(playerId);
        if (rank.isEmpty()) return false;
        String normalized = command.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("/")) normalized = normalized.substring(1);
        int space = normalized.indexOf(' ');
        if (space >= 0) normalized = normalized.substring(0, space);
        int namespace = normalized.indexOf(':');
        if (namespace >= 0) normalized = normalized.substring(namespace + 1);
        normalized = COMMAND_ALIASES.getOrDefault(normalized, normalized);
        List<String> allowed = getConfig().getStringList("staff-commands." + rank);
        for (String value : allowed) {
            String candidate = value.toLowerCase(Locale.ROOT).trim();
            if (candidate.equals("*") || candidate.equals(normalized)) return true;
        }
        return false;
    }

    private void refreshOnlinePlayer(UUID id) {
        Player player = getServer().getPlayer(id).orElse(null);
        if (player != null) applyRankPermissions(player);
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (player == null || survival == null || !survival.isEnabled()) return;
        try {
            survival.getClass().getMethod("refreshRankDisplay", Player.class).invoke(survival, player);
        } catch (ReflectiveOperationException ex) {
            getLogger().warning("Не удалось обновить отображение ранга: " + ex.getMessage());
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
            List<String> granted = getConfig().getStringList("permissions." + rank);
            boolean allStaff = granted.contains("*");
            boolean staffWildcard = granted.contains("nexora.staff.*");
            boolean moderationWildcard = granted.contains("nexora.moderation.*");
            boolean adminWildcard = granted.contains("nexora.admin.*");
            for (String node : granted) {
                if (!node.equals("*") && !node.endsWith(".*")) set.invoke(attachment, node, true);
            }
            // Nukkit may not expand wildcard nodes in permission attachments.
            for (String node : EXPANDED_PERMISSION_NODES) {
                boolean allowed = allStaff
                    || (staffWildcard && node.startsWith("nexora.staff."))
                    || (moderationWildcard && node.startsWith("nexora.moderation."))
                    || (adminWildcard && node.startsWith("nexora.admin."));
                if (allowed || granted.contains(node)) set.invoke(attachment, node, true);
            }
            attachments.put(player.getUniqueId(), attachment);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            getLogger().warning("Не удалось применить права для " + player.getName() + ": " + ex.getMessage());
        }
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

    static {
        for (int i = 0; i < RANK_TABLE.length; i++) {
            LABELS.put(RANK_TABLE[i][0], RANK_TABLE[i][1]);
            LEVELS.put(RANK_TABLE[i][0], i);
        }
    }
}
