/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import ru.nexora.survival.NEXORASurvival;
import ru.nexora.survival.Store;

final class ReportModule {
    private static final long COOLDOWN_MS = 60000L;
    private static final int MAX_REASON_LENGTH = 120;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());
    private final NEXORASurvival plugin;
    private final Store store;

    ReportModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.store = new Store(new File(plugin.getDataFolder(), "reports.yml"));
    }

    void flush() {
        this.store.flush();
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        if (command.equals("reports")) {
            this.list(sender);
            return true;
        }
        if (!command.equals("report")) {
            return false;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("close")) {
            this.close(sender, args);
        } else {
            this.create(sender, args);
        }
        return true;
    }

    private void create(CommandSender sender, String[] args) {
        String cooldownPath;
        long last;
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0416\u0430\u043b\u043e\u0431\u0443 \u043c\u043e\u0436\u043d\u043e \u043e\u0442\u043f\u0440\u0430\u0432\u0438\u0442\u044c \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0437 \u0438\u0433\u0440\u044b.");
            return;
        }
        Player player = (Player)sender;
        if (args.length < 2) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/report <\u0438\u0433\u0440\u043e\u043a> <\u043f\u0440\u0438\u0447\u0438\u043d\u0430>");
            player.sendMessage("\u00a77\u041f\u0440\u0438\u043c\u0435\u0440: \u00a7f/report Steve \u0433\u0440\u0438\u0444\u0438\u0442 \u043c\u043e\u0439 \u0434\u043e\u043c");
            return;
        }
        String target = NEXORASurvival.clean(args[0]);
        String reason = NEXORASurvival.clean(String.join((CharSequence)" ", Arrays.copyOfRange(args, 1, args.length)));
        if (!target.matches("[A-Za-z0-9_]{3,16}")) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0423\u043a\u0430\u0436\u0438 \u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u043d\u0438\u043a \u0438\u0433\u0440\u043e\u043a\u0430 (3\u201316 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432).");
            return;
        }
        if (target.equalsIgnoreCase(player.getName())) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u043e\u0442\u043f\u0440\u0430\u0432\u0438\u0442\u044c \u0436\u0430\u043b\u043e\u0431\u0443 \u043d\u0430 \u0441\u0430\u043c\u043e\u0433\u043e \u0441\u0435\u0431\u044f.");
            return;
        }
        if (reason.length() < 4 || reason.length() > 120) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041f\u0440\u0438\u0447\u0438\u043d\u0430 \u0434\u043e\u043b\u0436\u043d\u0430 \u0441\u043e\u0434\u0435\u0440\u0436\u0430\u0442\u044c \u043e\u0442 4 \u0434\u043e 120 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432.");
            return;
        }
        long now = System.currentTimeMillis();
        if (now - (last = this.store.cfg.getLong(cooldownPath = "cooldowns." + String.valueOf(player.getUniqueId()), 0L)) < 60000L) {
            long seconds = Math.max(1L, (60000L - (now - last) + 999L) / 1000L);
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041f\u043e\u0434\u043e\u0436\u0434\u0438 \u0435\u0449\u0451 " + seconds + " \u0441\u0435\u043a. \u043f\u0435\u0440\u0435\u0434 \u0441\u043b\u0435\u0434\u0443\u044e\u0449\u0435\u0439 \u0436\u0430\u043b\u043e\u0431\u043e\u0439.");
            return;
        }
        int id = Math.max(1, this.store.cfg.getInt("next-id", 1));
        String base = "reports." + id;
        this.store.cfg.set(base + ".reporter", (Object)player.getName());
        this.store.cfg.set(base + ".reporterUuid", (Object)player.getUniqueId().toString());
        this.store.cfg.set(base + ".target", (Object)target);
        this.store.cfg.set(base + ".reason", (Object)reason);
        this.store.cfg.set(base + ".created", (Object)now);
        this.store.cfg.set(base + ".status", (Object)"open");
        this.store.cfg.set("next-id", (Object)(id + 1));
        this.store.cfg.set(cooldownPath, (Object)now);
        this.store.touch();
        this.store.flush();
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0416\u0430\u043b\u043e\u0431\u0430 \u2116\u00a7f" + id + " \u00a7a\u043e\u0442\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0430 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u0438.");
        String alert = "\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u043e\u0432\u0430\u044f \u0436\u0430\u043b\u043e\u0431\u0430 \u2116" + id + " \u00a78| \u00a7f" + target + " \u00a78| \u00a77\u043e\u0442 \u00a7f" + player.getName() + " \u00a78| \u00a77" + reason + " \u00a78\u2014 \u00a7e/reports";
        for (Player online : this.plugin.getServer().getOnlinePlayers().values()) {
            if (!NEXORASurvival.isAdmin((CommandSender)online)) continue;
            online.sendMessage(alert);
        }
    }

    private void list(CommandSender sender) {
        int id2;
        if (!NEXORASurvival.isAdmin(sender)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041f\u0440\u043e\u0441\u043c\u0430\u0442\u0440\u0438\u0432\u0430\u0442\u044c \u0436\u0430\u043b\u043e\u0431\u044b \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u044f.");
            return;
        }
        ConfigSection all = this.store.cfg.getSection("reports");
        ArrayList<Integer> ids = new ArrayList<Integer>();
        for (String key : all.getKeys(false)) {
            try {
                int parsedId = Integer.parseInt(key);
                if (!this.store.cfg.getString("reports." + key + ".status", "open").equals("open")) continue;
                ids.add(parsedId);
            }
            catch (NumberFormatException ignored) {}
        }
        ids.sort(Comparator.reverseOrder());
        sender.sendMessage("\u00a78\u00a7m------------------------");
        sender.sendMessage("\u00a7c\u00a7l\u0416\u0410\u041b\u041e\u0411\u042b \u00a78| \u00a77\u043e\u0442\u043a\u0440\u044b\u0442\u043e: \u00a7f" + ids.size());
        int shown = 0;
        Iterator iterator = ids.iterator();
        while (iterator.hasNext()) {
            id2 = (Integer)iterator.next();
            if (shown++ >= 10) break;
            String base = "reports." + id2;
            long created = this.store.cfg.getLong(base + ".created", 0L);
            sender.sendMessage("\u00a78#" + id2 + " \u00a7f" + this.store.cfg.getString(base + ".target", "?") + " \u00a78| \u00a77\u043e\u0442 \u00a7f" + this.store.cfg.getString(base + ".reporter", "?"));
            sender.sendMessage(" \u00a77" + this.store.cfg.getString(base + ".reason", "") + " \u00a78(" + DATE.format(Instant.ofEpochMilli(created)) + ")");
            sender.sendMessage(" \u00a78\u0417\u0430\u043a\u0440\u044b\u0442\u044c: \u00a7e/report close " + id2);
        }
        if (ids.isEmpty()) {
            sender.sendMessage("\u00a77\u041e\u0442\u043a\u0440\u044b\u0442\u044b\u0445 \u0436\u0430\u043b\u043e\u0431 \u043d\u0435\u0442.");
        }
        sender.sendMessage("\u00a78\u00a7m------------------------");
    }

    private void close(CommandSender sender, String[] args) {
        int id;
        if (!NEXORASurvival.isAdmin(sender)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0417\u0430\u043a\u0440\u044b\u0432\u0430\u0442\u044c \u0436\u0430\u043b\u043e\u0431\u044b \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u044f.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/report close <\u043d\u043e\u043c\u0435\u0440>");
            return;
        }
        try {
            id = Integer.parseInt(args[1]);
        }
        catch (NumberFormatException ex) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u043e\u043c\u0435\u0440 \u0436\u0430\u043b\u043e\u0431\u044b \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0447\u0438\u0441\u043b\u043e\u043c.");
            return;
        }
        String base = "reports." + id;
        if (id < 1 || !this.store.cfg.exists(base + ".reporter")) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0416\u0430\u043b\u043e\u0431\u0430 \u2116" + id + " \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u0430.");
            return;
        }
        if (this.store.cfg.getString(base + ".status", "open").equals("closed")) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e\u0416\u0430\u043b\u043e\u0431\u0430 \u2116" + id + " \u0443\u0436\u0435 \u0437\u0430\u043a\u0440\u044b\u0442\u0430.");
            return;
        }
        this.store.cfg.set(base + ".status", (Object)"closed");
        this.store.cfg.set(base + ".closedBy", (Object)sender.getName());
        this.store.cfg.set(base + ".closedAt", (Object)System.currentTimeMillis());
        this.store.touch();
        this.store.flush();
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0416\u0430\u043b\u043e\u0431\u0430 \u2116" + id + " \u0437\u0430\u043a\u0440\u044b\u0442\u0430.");
    }
}

