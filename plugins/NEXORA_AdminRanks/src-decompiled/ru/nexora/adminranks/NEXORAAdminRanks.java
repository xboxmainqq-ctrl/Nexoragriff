/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 */
package ru.nexora.adminranks;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class NEXORAAdminRanks
extends PluginBase {
    private static final int GLYPH_BASE = 63312;
    private static final int STAFF_GLYPH_START = 51;
    private static final String[][] RANK_TABLE = new String[][]{{"helper", "\u0425\u0415\u041b\u041f\u0415\u0420"}, {"junior_moder", "\u041c\u041b\u0410\u0414\u0428\u0418\u0419 \u041c\u041e\u0414\u0415\u0420\u0410\u0422\u041e\u0420"}, {"moder", "\u041c\u041e\u0414\u0415\u0420\u0410\u0422\u041e\u0420"}, {"senior_moder", "\u0421\u0422\u0410\u0420\u0428\u0418\u0419 \u041c\u041e\u0414\u0415\u0420\u0410\u0422\u041e\u0420"}, {"admin", "\u0410\u0414\u041c\u0418\u041d\u0418\u0421\u0422\u0420\u0410\u0422\u041e\u0420"}, {"staff", "\u0413\u041b\u0410\u0412\u041d\u042b\u0419 \u0410\u0414\u041c\u0418\u041d\u0418\u0421\u0422\u0420\u0410\u0422\u041e\u0420"}};
    private static final Map<String, String> LABELS = new LinkedHashMap<String, String>();
    private static final Map<String, Integer> OFFSETS = new LinkedHashMap<String, Integer>();
    private static final Map<String, Integer> DEFAULT_HOMES = Map.of("helper", 3, "junior_moder", 3, "moder", 10, "senior_moder", 10, "admin", 20, "staff", 20);
    private static final List<String> BASIC_KITS = List.of("start", "daily");
    private static final List<String> FULL_KITS = List.of("start", "daily", "vip");
    private static final Map<String, String> ALIASES = Map.of("chief_admin", "staff", "chiefadmin", "staff", "main_admin", "staff", "glav_admin", "staff", "glavadmin", "staff", "\u0433\u043b\u0430\u0432\u0430\u0434\u043c\u0438\u043d", "staff", "\u0433\u043b\u0430\u0432\u043d\u044b\u0439_\u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440", "staff");
    private Config ranks;

    public void onEnable() {
        if (!this.getDataFolder().exists()) {
            this.getDataFolder().mkdirs();
        }
        this.saveDefaultConfig();
        this.ranks = new Config(new File(this.getDataFolder(), "ranks.yml"), 2);
        this.getLogger().info("\u041e\u0442\u0434\u0435\u043b\u044c\u043d\u0430\u044f \u0441\u0438\u0441\u0442\u0435\u043c\u0430 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u0438\u0432\u043d\u044b\u0445 \u0440\u0430\u043d\u0433\u043e\u0432 \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d\u0430.");
    }

    public void onDisable() {
        if (this.ranks != null) {
            this.ranks.save();
        }
    }

    private static String normalize(String raw) {
        String id = raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim().replace('-', '_');
        return ALIASES.getOrDefault(id, id);
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("adminrank")) {
            return false;
        }
        if (!sender.isOp() && !sender.hasPermission("nexora.adminranks.manage")) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("\u00a7e/adminrank <\u0438\u0433\u0440\u043e\u043a> <\u0440\u0430\u043d\u0433|remove>");
            sender.sendMessage("\u00a77\u0420\u0430\u043d\u0433\u0438: " + String.join((CharSequence)", ", LABELS.keySet()) + " \u00a78(staff = \u0413\u041b\u0410\u0412\u041d\u042b\u0419 \u0410\u0414\u041c\u0418\u041d\u0418\u0421\u0422\u0420\u0410\u0422\u041e\u0420, \u0442\u0430\u043a\u0436\u0435 chief_admin)");
            return true;
        }
        Player target = this.getServer().getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage("\u00a7c\u0418\u0433\u0440\u043e\u043a \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u043e\u043d\u043b\u0430\u0439\u043d.");
            return true;
        }
        String id = NEXORAAdminRanks.normalize(args[1]);
        if (id.equals("remove") || id.equals("none")) {
            this.removeRank(target.getUniqueId());
            sender.sendMessage("\u00a7a\u0410\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u0438\u0432\u043d\u044b\u0439 \u0440\u0430\u043d\u0433 \u0441\u043d\u044f\u0442 \u0441 " + target.getName() + ".");
            target.sendMessage("\u00a77\u0422\u0432\u043e\u0439 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u0438\u0432\u043d\u044b\u0439 \u0440\u0430\u043d\u0433 \u0441\u043d\u044f\u0442.");
            return true;
        }
        if (!LABELS.containsKey(id)) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u0440\u0430\u043d\u0433. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439 /adminrank \u0434\u043b\u044f \u0441\u043f\u0438\u0441\u043a\u0430.");
            return true;
        }
        this.setRank(target.getUniqueId(), id);
        sender.sendMessage("\u00a7a\u0412\u044b\u0434\u0430\u043d \u0440\u0430\u043d\u0433 \u00a7f" + LABELS.get(id) + " \u00a7a\u0438\u0433\u0440\u043e\u043a\u0443 " + target.getName() + ".");
        target.sendMessage("\u00a7a\u0422\u0435\u0431\u0435 \u0432\u044b\u0434\u0430\u043d \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u0438\u0432\u043d\u044b\u0439 \u0440\u0430\u043d\u0433 \u00a7f" + LABELS.get(id) + "\u00a7a.");
        return true;
    }

    public String getAdminRankId(UUID id) {
        String rank = NEXORAAdminRanks.normalize(this.ranks.getString("players." + String.valueOf(id), ""));
        return LABELS.containsKey(rank) ? rank : "";
    }

    public void setRank(UUID id, String rank) {
        this.ranks.set("players." + String.valueOf(id), (Object)NEXORAAdminRanks.normalize(rank));
        this.ranks.save();
        this.refreshOnlinePlayer(id);
    }

    public void removeRank(UUID id) {
        this.ranks.remove("players." + String.valueOf(id));
        this.ranks.save();
        this.refreshOnlinePlayer(id);
    }

    private void refreshOnlinePlayer(UUID id) {
        Player player = this.getServer().getPlayer(id).orElse(null);
        Plugin survival = this.getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (player == null || survival == null || !survival.isEnabled()) {
            return;
        }
        try {
            survival.getClass().getMethod("refreshRankDisplay", Player.class).invoke((Object)survival, player);
        }
        catch (ReflectiveOperationException ex) {
            this.getLogger().warning("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043e\u0431\u043d\u043e\u0432\u0438\u0442\u044c \u043e\u0442\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 \u0440\u0430\u043d\u0433\u0430: " + ex.getMessage());
        }
    }

    public String getPrefix(UUID id) {
        String rank = this.getAdminRankId(id);
        return rank.isEmpty() ? "" : this.gradient(LABELS.get(rank), OFFSETS.get(rank));
    }

    private String gradient(String value, int offset) {
        StringBuilder out = new StringBuilder();
        int pos = 0;
        for (int i = 0; i < value.length(); ++i) {
            char ch = value.charAt(i);
            if (ch == ' ') {
                out.append(' ');
                continue;
            }
            out.appendCodePoint(63312 + offset + pos);
            ++pos;
        }
        return out.toString();
    }

    public int getHomesLimit(UUID id) {
        String rank = this.getAdminRankId(id);
        return rank.isEmpty() ? -1 : this.getConfig().getInt("ranks." + rank + ".homes", DEFAULT_HOMES.get(rank).intValue());
    }

    public boolean hasKit(UUID id, String kit) {
        String rank = this.getAdminRankId(id);
        if (rank.isEmpty()) {
            return false;
        }
        List<String> kits = this.getConfig().exists("ranks." + rank + ".kits") ? this.getConfig().getStringList("ranks." + rank + ".kits") : (rank.equals("helper") || rank.equals("junior_moder") ? BASIC_KITS : FULL_KITS);
        return kits.contains(kit);
    }

    static {
        int offset = 51;
        for (String[] row : RANK_TABLE) {
            LABELS.put(row[0], row[1]);
            OFFSETS.put(row[0], offset);
            offset += row[1].replace(" ", "").length();
        }
    }
}

