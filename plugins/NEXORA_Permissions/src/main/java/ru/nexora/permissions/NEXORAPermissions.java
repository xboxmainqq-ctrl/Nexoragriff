package ru.nexora.permissions;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerCommandPreprocessEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Single permission policy for donor and staff ranks.
 * Rank assignments remain stored by NEXORA_Donate and NEXORA_AdminRanks.
 */
public final class NEXORAPermissions extends PluginBase implements Listener {
    private static final String[] DONOR_RANKS = {
        "vip", "premium", "creative", "king", "phoenix", "griefer",
        "magister", "creator", "guardians"
    };
    private static final String[] STAFF_RANKS = {
        "junior_helper", "helper", "senior_helper", "junior_moder",
        "moder", "senior_moder", "admin", "staff"
    };

    private Plugin donate;
    private Plugin adminRanks;
    private final java.util.Map<UUID, Object> attachments = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateLegacyPolicy();

        donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        adminRanks = getServer().getPluginManager().getPlugin("NEXORA_AdminRanks");
        if (donate == null || !donate.isEnabled() || adminRanks == null || !adminRanks.isEnabled()) {
            getLogger().error("NEXORA_Donate и NEXORA_AdminRanks должны быть загружены до NEXORA_Permissions.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(this, this);
        for (Player player : getServer().getOnlinePlayers().values()) {
            getServer().getScheduler().scheduleDelayedTask(this, () -> refreshPlayer(player), 1);
        }
        getLogger().info("NEXORA_Permissions включён: единая система донат- и админ-прав.");
    }

    @Override
    public void onDisable() {
        for (Player player : getServer().getOnlinePlayers().values()) removeAttachment(player);
        attachments.clear();
    }

    private void migrateLegacyPolicy() {
        if (getConfig().getInt("migration-version", 0) >= 1) return;
        File donateFile = new File(getServer().getDataPath() + "/plugins/NEXORA_Donate/config.yml");
        File donateBackupFile = new File(getServer().getDataPath() + "/plugins/NEXORA_Donate/config.yml.old");
        File staffFile = new File(getServer().getDataPath() + "/plugins/NEXORA_AdminRanks/config.yml");
        Config donor = donateFile.isFile() ? new Config(donateFile, Config.YAML) : null;
        Config donorBackup = donateBackupFile.isFile() ? new Config(donateBackupFile, Config.YAML) : null;
        Config staff = staffFile.isFile() ? new Config(staffFile, Config.YAML) : null;

        importDonorPolicy(donor);
        // Older Donate versions may have been upgraded by replacing config.yml.
        // Merge the saved backup too so custom access lists are not lost.
        importDonorPolicy(donorBackup);
        if (staff != null) {
            for (String rank : STAFF_RANKS) {
                copyList(staff, "staff-commands." + rank, "staff-ranks." + rank + ".commands");
                copyList(staff, "permissions." + rank, "staff-ranks." + rank + ".permissions");
            }
        }
        getConfig().set("migration-version", 1);
        saveConfig();
        getLogger().info("Старые списки доступа перенесены в NEXORA_Permissions. Исходные ранги не изменены.");
    }

    private void importDonorPolicy(Config donor) {
        if (donor == null) return;
        copyList(donor, "managed-commands", "managed-commands");
        copyList(donor, "default-commands", "default-commands");
        for (String rank : DONOR_RANKS) {
            copyList(donor, "privileges." + rank + ".commands", "donor-ranks." + rank + ".commands");
            copyList(donor, "privileges." + rank + ".permissions", "donor-ranks." + rank + ".permissions");
        }
        for (String rank : STAFF_RANKS) {
            copyList(donor, "staff-ranks." + rank + ".commands", "staff-ranks." + rank + ".commands");
            copyList(donor, "staff-ranks." + rank + ".permissions", "staff-ranks." + rank + ".permissions");
        }
    }

    private void copyList(Config source, String from, String to) {
        List<String> values = source.getStringList(from);
        if (values.isEmpty()) return;
        LinkedHashSet<String> merged = new LinkedHashSet<>(getConfig().getStringList(to));
        merged.addAll(values);
        getConfig().set(to, new ArrayList<>(merged));
    }

    public boolean hasPermission(UUID uuid, String permission) {
        if (uuid == null || permission == null || permission.isBlank()) return false;
        Player online = getServer().getPlayer(uuid).orElse(null);
        if (online != null && online.isOp()) return true;
        String wanted = permission.trim().toLowerCase(Locale.ROOT);
        String staffRank = rankId(adminRanks, "getAdminRankId", uuid);
        String donorRank = rankId(donate, "getRankId", uuid);
        return matchesPermission(effectivePermissions(staffRank, donorRank), wanted);
    }

    public boolean hasCommand(UUID uuid, String command) {
        if (uuid == null) return false;
        String normalized = normalizeCommand(command);
        if (normalized.isEmpty()) return false;

        String staffRank = rankId(adminRanks, "getAdminRankId", uuid);
        String donorRank = rankId(donate, "getRankId", uuid);
        List<String> defaults = getConfig().getStringList("default-commands");

        if (!staffRank.isEmpty()) {
            List<String> allowed = getConfig().getStringList("staff-ranks." + staffRank + ".commands");
            if (containsCommand(allowed, normalized) || containsCommand(defaults, normalized)) return true;
            return !donorRank.isEmpty()
                    && containsCommand(getConfig().getStringList("donor-ranks." + donorRank + ".commands"), normalized);
        }

        if (!getConfig().getStringList("managed-commands").contains(normalized)) return true;
        if (containsCommand(defaults, normalized)) return true;
        return !donorRank.isEmpty()
                && containsCommand(getConfig().getStringList("donor-ranks." + donorRank + ".commands"), normalized);
    }

    public void refreshPlayer(UUID uuid) {
        if (uuid == null) return;
        Player player = getServer().getPlayer(uuid).orElse(null);
        if (player != null) refreshPlayer(player);
    }

    public void refreshPlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        removeAttachment(player);
        Set<String> granted = expandedPermissions(effectivePermissions(
                rankId(adminRanks, "getAdminRankId", player.getUniqueId()),
                rankId(donate, "getRankId", player.getUniqueId())));
        if (!granted.isEmpty()) {
            try {
                Method add = player.getClass().getMethod("addAttachment", Plugin.class);
                Object attachment = add.invoke(player, this);
                Method set = attachment.getClass().getMethod("setPermission", String.class, boolean.class);
                for (String node : granted) set.invoke(attachment, node, true);
                attachments.put(player.getUniqueId(), attachment);
            } catch (ReflectiveOperationException | RuntimeException error) {
                getLogger().warning("Не удалось применить права игроку " + player.getName() + ": " + error.getMessage());
            }
        }
        player.sendCommandData();
    }

    public boolean isStaff(UUID uuid) {
        return uuid != null && !rankId(adminRanks, "getAdminRankId", uuid).isEmpty();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        getServer().getScheduler().scheduleDelayedTask(this, () -> refreshPlayer(player), 1);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removeAttachment(event.getPlayer());
    }

    @EventHandler
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.isOp()) return;
        String message = event.getMessage();
        if (message == null || message.isBlank()) return;
        String trimmed = message.trim();
        if (trimmed.startsWith("/")) trimmed = trimmed.substring(1);
        if (trimmed.isEmpty()) return;
        String command = normalizeCommand(trimmed.split("\\s+", 2)[0]);
        if (!getConfig().getStringList("managed-commands").contains(command)) return;
        if (hasCommand(player.getUniqueId(), command)) return;
        event.setCancelled(true);
        player.sendMessage("§6✦ NEXORA §8» §cУ твоей привилегии нет доступа к команде §f/" + command + "§c.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("nexorapermissions")) return false;
        if (!sender.isOp() && (!(sender instanceof Player player)
                || !hasPermission(player.getUniqueId(), "nexora.permissions.manage"))) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            for (Player player : getServer().getOnlinePlayers().values()) refreshPlayer(player);
            sender.sendMessage("§aПрава NEXORA_Permissions перезагружены.");
            return true;
        }
        sender.sendMessage("§e/nexorapermissions reload §7— перезагрузить централизованные права.");
        return true;
    }

    private String rankId(Plugin plugin, String method, UUID uuid) {
        if (plugin == null || !plugin.isEnabled() || uuid == null) return "";
        try {
            Object value = plugin.getClass().getMethod(method, UUID.class).invoke(plugin, uuid);
            return value instanceof String rank ? rank.trim().toLowerCase(Locale.ROOT) : "";
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
    }

    private Set<String> effectivePermissions(String staffRank, String donorRank) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (staffRank != null && !staffRank.isEmpty()) {
            result.addAll(getConfig().getStringList("staff-ranks." + staffRank + ".permissions"));
        }
        if (donorRank != null && !donorRank.isEmpty()) {
            result.addAll(getConfig().getStringList("donor-ranks." + donorRank + ".permissions"));
        }
        return result;
    }

    private Set<String> expandedPermissions(Set<String> configured) {
        LinkedHashSet<String> known = new LinkedHashSet<>(getConfig().getStringList("permission-nodes"));
        for (String rank : DONOR_RANKS) known.addAll(getConfig().getStringList("donor-ranks." + rank + ".permissions"));
        for (String rank : STAFF_RANKS) known.addAll(getConfig().getStringList("staff-ranks." + rank + ".permissions"));
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String raw : configured) {
            String node = raw.toLowerCase(Locale.ROOT).trim();
            if (node.equals("*")) {
                result.addAll(known);
            } else if (node.endsWith(".*")) {
                String prefix = node.substring(0, node.length() - 1);
                for (String candidate : known) if (candidate.startsWith(prefix) && !candidate.endsWith(".*")) result.add(candidate);
            } else if (!node.isEmpty()) {
                result.add(node);
            }
        }
        result.remove("*");
        return result;
    }

    private boolean matchesPermission(Set<String> permissions, String wanted) {
        for (String raw : permissions) {
            String node = raw.toLowerCase(Locale.ROOT).trim();
            if (node.equals("*") || node.equals(wanted)) return true;
            if (node.endsWith(".*") && wanted.startsWith(node.substring(0, node.length() - 1))) return true;
        }
        return false;
    }

    private boolean containsCommand(List<String> values, String wanted) {
        for (String value : values) {
            String candidate = normalizeCommand(value);
            if (candidate.equals("*") || candidate.equals(wanted)) return true;
        }
        return false;
    }

    private String normalizeCommand(String command) {
        String value = command == null ? "" : command.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", "");
        if (value.isEmpty()) return "";
        int separator = value.lastIndexOf(':');
        if (separator >= 0 && separator + 1 < value.length()) value = value.substring(separator + 1);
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
}
