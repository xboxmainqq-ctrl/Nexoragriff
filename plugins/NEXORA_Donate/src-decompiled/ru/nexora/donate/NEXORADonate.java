/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 */
package ru.nexora.donate;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class NEXORADonate
extends PluginBase {
    private static final String PREFIX = "\u00a78[\u00a7dNEXORA\u00a78] \u00a7r";
    private static final int GLYPH_BASE = 63312;
    private static final String[][] GLYPH_TABLE = new String[][]{{"aurvex", "AURVEX"}, {"zyreth", "ZYRETH"}, {"veloria", "VELORIA"}, {"kryon", "KRYON"}, {"nymeris", "NYMERIS"}, {"solvex", "SOLVEX"}, {"eclyra", "ECLYRA"}, {"nexorion", "NEXORION"}};
    private static final Map<String, String> GLYPH_LABELS = new LinkedHashMap<String, String>();
    private static final Map<String, Integer> GLYPH_OFFSETS = new LinkedHashMap<String, Integer>();
    private Config ranks;

    public void onEnable() {
        if (!this.getDataFolder().exists()) {
            this.getDataFolder().mkdirs();
        }
        this.saveDefaultConfig();
        this.ranks = new Config(new File(this.getDataFolder(), "ranks.yml"), 2);
        this.getLogger().info("\u041a\u0430\u0442\u0430\u043b\u043e\u0433 \u0438 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u0430\u044f \u0441\u0438\u0441\u0442\u0435\u043c\u0430 \u0434\u043e\u043d\u0430\u0442-\u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u0439 NEXORA \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d\u044b.");
    }

    public void onDisable() {
        if (this.ranks != null) {
            this.ranks.save();
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("donate")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
                return true;
            }
            Player player = (Player)sender;
            this.openCatalog(player);
            return true;
        }
        if (!command.getName().equalsIgnoreCase("donaterank")) {
            return false;
        }
        if (!sender.isOp() && !sender.hasPermission("nexora.donate.manage")) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("\u00a7e/donaterank <\u0438\u0433\u0440\u043e\u043a> <\u0440\u0430\u043d\u0433|remove>");
            sender.sendMessage("\u00a77\u0420\u0430\u043d\u0433\u0438: aurvex, zyreth, veloria, kryon, nymeris, solvex, eclyra, nexorion");
            return true;
        }
        Player target = this.getServer().getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage("\u00a7c\u0418\u0433\u0440\u043e\u043a \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u043e\u043d\u043b\u0430\u0439\u043d.");
            return true;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        if (id.equals("remove") || id.equals("none")) {
            this.removeRank(target.getUniqueId());
            sender.sendMessage("\u00a7a\u0414\u043e\u043d\u0430\u0442-\u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u044f \u0441\u043d\u044f\u0442\u0430 \u0441 " + target.getName() + ".");
            target.sendMessage("\u00a77\u0422\u0432\u043e\u044f \u0434\u043e\u043d\u0430\u0442-\u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u044f \u0441\u043d\u044f\u0442\u0430.");
            return true;
        }
        if (!this.getConfig().exists("privileges." + id + ".label")) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u0430\u044f \u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u044f. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439 /donaterank \u0434\u043b\u044f \u0441\u043f\u0438\u0441\u043a\u0430.");
            return true;
        }
        this.setRank(target.getUniqueId(), id);
        sender.sendMessage("\u00a7a\u0412\u044b\u0434\u0430\u043d\u0430 \u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u044f \u00a7f" + id.toUpperCase(Locale.ROOT) + " \u00a7a\u0438\u0433\u0440\u043e\u043a\u0443 " + target.getName() + ".");
        target.sendMessage("\u00a7a\u0422\u0435\u0431\u0435 \u0432\u044b\u0434\u0430\u043d\u0430 \u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u044f \u00a7f" + id.toUpperCase(Locale.ROOT) + "\u00a7a.");
        return true;
    }

    private List<String> privilegeIds() {
        ArrayList<String> result = new ArrayList<String>();
        for (String id : this.getConfig().getStringList("display-order")) {
            if (!this.getConfig().exists("privileges." + id + ".label")) continue;
            result.add(id);
        }
        return result;
    }

    private void openCatalog(Player player) {
        List<String> ids = this.privilegeIds();
        if (ids.isEmpty()) {
            player.sendMessage("\u00a78[\u00a7dNEXORA\u00a78] \u00a7r\u00a7c\u041a\u0430\u0442\u0430\u043b\u043e\u0433 \u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u0439 \u043f\u043e\u043a\u0430 \u043f\u0443\u0441\u0442.");
            return;
        }
        FormWindowSimple form = new FormWindowSimple(this.getConfig().getString("title", "\u00a7l\u00a70NEXORA"), this.getConfig().getString("subtitle", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u043f\u0440\u0438\u0432\u0438\u043b\u0435\u0433\u0438\u044e NEXORA:"));
        for (String id : ids) {
            String base = "privileges." + id;
            String label = this.getConfig().getString(base + ".label", id.toUpperCase(Locale.ROOT));
            String gradient = this.getConfig().getString(base + ".gradient", id);
            String subtitle = this.getConfig().getString(base + ".short", "");
            form.addButton(new ElementButton(this.gradientText(label, gradient) + (String)(subtitle.isEmpty() ? "" : "\n\u00a78" + subtitle)));
        }
        form.addButton(new ElementButton("\u00a7c\u2715 \u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < ids.size()) {
                this.openDetails(player, (String)ids.get(choice));
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openDetails(Player player, String id) {
        String base = "privileges." + id;
        if (!this.getConfig().exists(base + ".label")) {
            this.openCatalog(player);
            return;
        }
        StringBuilder body = new StringBuilder();
        body.append(this.getConfig().getString(base + ".description", "\u00a77\u041e\u043f\u0438\u0441\u0430\u043d\u0438\u0435 \u0441\u043a\u043e\u0440\u043e \u043f\u043e\u044f\u0432\u0438\u0442\u0441\u044f.")).append("\n\n");
        body.append("\u00a7l\u00a7f\u041e\u0421\u041e\u0411\u0415\u041d\u041d\u041e\u0421\u0422\u0418 \u041f\u0420\u0418\u0412\u0418\u041b\u0415\u0413\u0418\u0418\n");
        for (String benefit : this.getConfig().getStringList(base + ".benefits")) {
            body.append(benefit).append("\n");
        }
        body.append("\n\u00a7l\u00a7f\u0421\u0422\u041e\u0418\u041c\u041e\u0421\u0422\u042c\n").append(this.getConfig().getString(base + ".price", "\u00a7e\u0421\u043a\u043e\u0440\u043e \u043d\u0430 \u0441\u0430\u0439\u0442\u0435"));
        if (!this.getConfig().getBoolean("purchase-enabled", false)) {
            body.append("\n\n\u00a78\u041f\u043e\u043a\u0443\u043f\u043a\u0430 \u043f\u043e\u044f\u0432\u0438\u0442\u0441\u044f \u043f\u043e\u0441\u043b\u0435 \u0437\u0430\u043f\u0443\u0441\u043a\u0430 \u0441\u0430\u0439\u0442\u0430 NEXORA.");
        }
        String label = this.getConfig().getString(base + ".label", id.toUpperCase(Locale.ROOT));
        FormWindowSimple form = new FormWindowSimple(this.gradientText(label, id), body.toString());
        form.addButton(new ElementButton("\u00a7a\u21a9 \u041a \u0421\u041f\u0418\u0421\u041a\u0423 \u041f\u0420\u0418\u0412\u0418\u041b\u0415\u0413\u0418\u0419"));
        form.addButton(new ElementButton("\u00a7c\u2715 \u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) {
                return;
            }
            if (form.getResponse().getClickedButtonId() == 0) {
                this.openCatalog(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private String gradientText(String string, String string2) {
        return string;
    }

    public String getRankId(UUID id) {
        String rank = this.ranks.getString("players." + String.valueOf(id), "");
        rank = switch (rank.toLowerCase(Locale.ROOT)) {
            case "vip" -> "aurvex";
            case "premium" -> "veloria";
            case "elite" -> "solvex";
            case "legend" -> "nexorion";
            default -> rank;
        };
        return this.getConfig().exists("privileges." + rank + ".label") ? rank : "";
    }

    public void setRank(UUID id, String rank) {
        this.ranks.set("players." + String.valueOf(id), (Object)rank.toLowerCase(Locale.ROOT));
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
        String rank = this.getRankId(id);
        if (rank.isEmpty()) {
            return "";
        }
        return this.gradientText(this.getConfig().getString("privileges." + rank + ".label", ""), rank);
    }

    public int getHomesLimit(UUID id) {
        String rank = this.getRankId(id);
        if (rank.isEmpty()) {
            return -1;
        }
        return this.getConfig().getInt("privileges." + rank + ".homes", 3);
    }

    public boolean hasKit(UUID id, String kit) {
        String rank = this.getRankId(id);
        return !rank.isEmpty() && this.getConfig().getStringList("privileges." + rank + ".kits").contains(kit);
    }

    static {
        int offset = 0;
        for (String[] row : GLYPH_TABLE) {
            GLYPH_LABELS.put(row[0], row[1]);
            GLYPH_OFFSETS.put(row[0], offset);
            offset += row[1].replace(" ", "").length();
        }
    }
}

