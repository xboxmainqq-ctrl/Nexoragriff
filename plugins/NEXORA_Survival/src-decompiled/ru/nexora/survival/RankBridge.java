/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.utils.Config
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.survival;

import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;
import ru.nexora.survival.NEXORASurvival;

final class RankBridge {
    private final NEXORASurvival plugin;
    private final Plugin donate;
    private final Plugin staff;

    RankBridge(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.donate = plugin.getServer().getPluginManager().getPlugin("NEXORA_Donate");
        this.staff = plugin.getServer().getPluginManager().getPlugin("NEXORA_AdminRanks");
    }

    boolean ready() {
        return this.donate != null && this.staff != null && this.donate.isEnabled() && this.staff.isEnabled();
    }

    private Object call(Plugin target, String method, Class<?>[] types, Object ... args) {
        if (target == null || !target.isEnabled()) {
            return null;
        }
        try {
            Method m = target.getClass().getMethod(method, types);
            return m.invoke((Object)target, args);
        }
        catch (ReflectiveOperationException ex) {
            this.plugin.getLogger().warning("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0432\u044b\u0437\u0432\u0430\u0442\u044c API " + target.getName() + "." + method + ": " + ex.getMessage());
            return null;
        }
    }

    private String id(Plugin target, String method, UUID uuid) {
        String s;
        Object value = this.call(target, method, new Class[]{UUID.class}, uuid);
        return value instanceof String ? (s = (String)value) : "";
    }

    String rankId(UUID uuid) {
        String staffId = this.id(this.staff, "getAdminRankId", uuid);
        if (!staffId.isEmpty()) {
            return staffId;
        }
        String donateId = this.id(this.donate, "getRankId", uuid);
        return donateId.isEmpty() ? "player" : donateId;
    }

    String prefix(UUID uuid) {
        String staffPrefix = (String)this.call(this.staff, "getPrefix", new Class[]{UUID.class}, uuid);
        if (staffPrefix != null && !staffPrefix.isEmpty()) {
            return staffPrefix;
        }
        String donatePrefix = (String)this.call(this.donate, "getPrefix", new Class[]{UUID.class}, uuid);
        return donatePrefix == null || donatePrefix.isEmpty() ? "\u00a77\u0418\u0433\u0440\u043e\u043a" : donatePrefix;
    }

    int homesLimit(UUID uuid) {
        Number n;
        Object value = this.call(this.staff, "getHomesLimit", new Class[]{UUID.class}, uuid);
        if (value instanceof Number && (n = (Number)value).intValue() >= 0) {
            return n.intValue();
        }
        value = this.call(this.donate, "getHomesLimit", new Class[]{UUID.class}, uuid);
        return value instanceof Number && (n = (Number)value).intValue() >= 0 ? n.intValue() : 3;
    }

    boolean hasPermission(UUID uuid, String permission) {
        Object staffAllowed = this.call(this.staff, "hasPermission", new Class[]{UUID.class, String.class}, uuid, permission);
        if (Boolean.TRUE.equals(staffAllowed)) return true;
        Object donorAllowed = this.call(this.donate, "hasPermission", new Class[]{UUID.class, String.class}, uuid, permission);
        return Boolean.TRUE.equals(donorAllowed);
    }

    boolean hasCommand(UUID uuid, String command) {
        Object staffAllowed = this.call(this.staff, "hasCommand", new Class[]{UUID.class, String.class}, uuid, command);
        if (Boolean.TRUE.equals(staffAllowed)) return true;
        Object donorAllowed = this.call(this.donate, "hasCommand", new Class[]{UUID.class, String.class}, uuid, command);
        return Boolean.TRUE.equals(donorAllowed);
    }

    boolean hasKit(UUID uuid, String kit) {
        Object staffAllowed = this.call(this.staff, "hasKit", new Class[]{UUID.class, String.class}, uuid, kit);
        if (Boolean.TRUE.equals(staffAllowed)) {
            return true;
        }
        Object donateAllowed = this.call(this.donate, "hasKit", new Class[]{UUID.class, String.class}, uuid, kit);
        if (Boolean.TRUE.equals(donateAllowed)) {
            return true;
        }
        return "player".equals(this.rankId(uuid)) && ("start".equals(kit) || "daily".equals(kit));
    }

    int migrateLegacy() {
        if (!this.ready()) {
            this.plugin.getLogger().error("NEXORA_Donate \u0438 NEXORA_AdminRanks \u0434\u043e\u043b\u0436\u043d\u044b \u0431\u044b\u0442\u044c \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u044b \u0432\u043c\u0435\u0441\u0442\u0435 \u0441 Survival. \u0421\u0442\u0430\u0440\u044b\u0435 \u043d\u0430\u0437\u043d\u0430\u0447\u0435\u043d\u0438\u044f \u043d\u0435 \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u044b.");
            return -1;
        }
        File markerFile = new File(this.plugin.getDataFolder(), "rank-migration.yml");
        Config marker = new Config(markerFile, 2);
        if (marker.getBoolean("completed", false)) {
            return 0;
        }
        File legacyFile = new File(this.plugin.getDataFolder(), "ranks.yml");
        if (!legacyFile.exists()) {
            marker.set("completed", (Object)true);
            marker.save();
            return 0;
        }
        Config legacy = new Config(legacyFile, 2);
        ConfigSection players = legacy.getSection("players");
        int migrated = 0;
        for (String rawUuid : players.getKeys(false)) {
            String old;
            UUID uuid;
            try {
                uuid = UUID.fromString(rawUuid);
            }
            catch (IllegalArgumentException ex) {
                continue;
            }
            if ((old = (switch (old = players.getString(rawUuid, "").toLowerCase(Locale.ROOT)) {
                case "vip" -> "aurvex";
                case "premium" -> "veloria";
                case "elite" -> "solvex";
                case "legend" -> "nexorion";
                case "chief_admin" -> "staff";
                default -> old;
            })).isEmpty() || old.equals("player")) continue;
            if (this.isStaff(old)) {
                if (!this.id(this.staff, "getAdminRankId", uuid).isEmpty()) continue;
                this.call(this.staff, "setRank", new Class[]{UUID.class, String.class}, uuid, old);
                if (!old.equals(this.id(this.staff, "getAdminRankId", uuid))) continue;
                ++migrated;
                continue;
            }
            if (!this.isDonate(old) || !this.id(this.donate, "getRankId", uuid).isEmpty()) continue;
            this.call(this.donate, "setRank", new Class[]{UUID.class, String.class}, uuid, old);
            if (!old.equals(this.id(this.donate, "getRankId", uuid))) continue;
            ++migrated;
        }
        marker.set("completed", (Object)true);
        marker.set("migrated-count", (Object)migrated);
        marker.save();
        this.plugin.getLogger().info("\u041f\u0435\u0440\u0435\u043d\u043e\u0441 \u0441\u0442\u0430\u0440\u044b\u0445 \u0440\u0430\u043d\u0433\u043e\u0432 \u0437\u0430\u0432\u0435\u0440\u0448\u0451\u043d. \u041d\u0430\u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0439 \u043f\u0435\u0440\u0435\u043d\u0435\u0441\u0435\u043d\u043e: " + migrated + ". \u0421\u0442\u0430\u0440\u044b\u0439 ranks.yml \u043e\u0441\u0442\u0430\u0432\u043b\u0435\u043d \u043a\u0430\u043a \u0440\u0435\u0437\u0435\u0440\u0432\u043d\u0430\u044f \u043a\u043e\u043f\u0438\u044f.");
        return migrated;
    }

    private boolean isStaff(String id) {
        return switch (id) {
            case "helper", "junior_moder", "moder", "senior_moder", "admin", "staff", "chief_admin" -> true;
            default -> false;
        };
    }

    private boolean isDonate(String id) {
        return switch (id) {
            case "aurvex", "zyreth", "veloria", "kryon", "nymeris", "solvex", "eclyra", "nexorion" -> true;
            default -> false;
        };
    }
}

