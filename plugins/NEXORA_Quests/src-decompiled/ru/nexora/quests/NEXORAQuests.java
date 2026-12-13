/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.block.BlockBreakEvent
 *  cn.nukkit.event.entity.EntityDamageByEntityEvent
 *  cn.nukkit.event.entity.EntityDamageEvent
 *  cn.nukkit.event.entity.EntityDeathEvent
 *  cn.nukkit.event.player.PlayerJoinEvent
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 */
package ru.nexora.quests;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.entity.EntityDeathEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;

public final class NEXORAQuests
extends PluginBase
implements Listener {
    private Config data;
    private static final String[] DAILY = new String[]{"stone", "wood", "hunt", "play"};
    private static final String[] WEEKLY = new String[]{"miner", "hunter", "adventurer"};

    public void onEnable() {
        if (!this.getDataFolder().exists() && !this.getDataFolder().mkdirs()) {
            this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0430\u043f\u043a\u0443 NEXORA_Quests.");
            this.getServer().getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        this.data = new Config(new File(this.getDataFolder(), "players.yml"), 2);
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getServer().getScheduler().scheduleRepeatingTask((Plugin)this, this::tickPlaytime, 1200);
        this.getLogger().info("NEXORA Quests 1.0.0 \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d. \u0415\u0436\u0435\u0434\u043d\u0435\u0432\u043d\u044b\u0435 \u0438 \u043d\u0435\u0434\u0435\u043b\u044c\u043d\u044b\u0435 \u0437\u0430\u0434\u0430\u043d\u0438\u044f \u0430\u043a\u0442\u0438\u0432\u043d\u044b.");
    }

    public void onDisable() {
        if (this.data != null) {
            this.data.save();
        }
    }

    private String path(Player p) {
        return "players." + String.valueOf(p.getUniqueId());
    }

    private String dailyPath(Player p) {
        return this.path(p) + ".daily";
    }

    private String weeklyPath(Player p) {
        return this.path(p) + ".weekly";
    }

    private String today() {
        return LocalDate.now().toString();
    }

    private String week() {
        LocalDate d = LocalDate.now();
        WeekFields wf = WeekFields.ISO;
        return d.get(wf.weekBasedYear()) + "-W" + d.get(wf.weekOfWeekBasedYear());
    }

    private void prepare(Player p) {
        String root = this.path(p);
        if (!this.data.getString(root + ".daily-date", "").equals(this.today())) {
            this.data.set(root + ".daily-date", (Object)this.today());
            for (String id : DAILY) {
                this.data.set(this.dailyPath(p) + "." + id, (Object)0);
            }
            this.data.set(this.dailyPath(p) + ".claimed", (Object)"");
        }
        if (!this.data.getString(root + ".weekly-date", "").equals(this.week())) {
            this.data.set(root + ".weekly-date", (Object)this.week());
            for (String id : WEEKLY) {
                this.data.set(this.weeklyPath(p) + "." + id, (Object)0);
            }
            this.data.set(this.weeklyPath(p) + ".claimed", (Object)"");
        }
    }

    private int get(Player p, String period, String id) {
        this.prepare(p);
        return this.data.getInt((period.equals("daily") ? this.dailyPath(p) : this.weeklyPath(p)) + "." + id, 0);
    }

    private void add(Player p, String period, String id, int amount) {
        this.prepare(p);
        String base = (period.equals("daily") ? this.dailyPath(p) : this.weeklyPath(p)) + "." + id;
        int max = this.target(period, id);
        this.data.set(base, (Object)Math.min(max, this.data.getInt(base, 0) + amount));
    }

    private int target(String period, String id) {
        return switch (id) {
            case "stone" -> 32;
            case "wood" -> 16;
            case "hunt" -> 5;
            case "play" -> 30;
            case "miner" -> 250;
            case "hunter" -> 50;
            case "adventurer" -> 180;
            default -> 1;
        };
    }

    private String title(String id) {
        return switch (id) {
            case "stone" -> "\u00a7f\u26cf \u041a\u0430\u043c\u0435\u043d\u043d\u044b\u0439 \u043f\u0440\u043e\u043c\u044b\u0441\u0435\u043b";
            case "wood" -> "\u00a7a\u2663 \u041b\u0435\u0441\u043e\u0440\u0443\u0431";
            case "hunt" -> "\u00a7c\u2694 \u041e\u0445\u043e\u0442\u043d\u0438\u043a";
            case "play" -> "\u00a7b\u25f7 \u0412\u0440\u0435\u043c\u044f \u043f\u0440\u0438\u043a\u043b\u044e\u0447\u0435\u043d\u0438\u0439";
            case "miner" -> "\u00a76\u25c6 \u0412\u0435\u043b\u0438\u043a\u0438\u0439 \u0448\u0430\u0445\u0442\u0451\u0440";
            case "hunter" -> "\u00a7c\u2726 \u0418\u0441\u0442\u0440\u0435\u0431\u0438\u0442\u0435\u043b\u044c";
            case "adventurer" -> "\u00a7d\u2727 \u041f\u0443\u0442\u0435\u0448\u0435\u0441\u0442\u0432\u0435\u043d\u043d\u0438\u043a";
            default -> id;
        };
    }

    private String description(String id) {
        return switch (id) {
            case "stone" -> "\u0414\u043e\u0431\u0443\u0434\u044c 32 \u043a\u0430\u043c\u0435\u043d\u043d\u044b\u0445 \u0431\u043b\u043e\u043a\u0430.";
            case "wood" -> "\u0421\u0440\u0443\u0431\u0438 16 \u0431\u043b\u043e\u043a\u043e\u0432 \u0434\u0440\u0435\u0432\u0435\u0441\u0438\u043d\u044b.";
            case "hunt" -> "\u041f\u043e\u0431\u0435\u0434\u0438 5 \u043b\u044e\u0431\u044b\u0445 \u043c\u043e\u043d\u0441\u0442\u0440\u043e\u0432.";
            case "play" -> "\u041f\u0440\u043e\u0432\u0435\u0434\u0438 \u0432 \u0438\u0433\u0440\u0435 30 \u043c\u0438\u043d\u0443\u0442.";
            case "miner" -> "\u0414\u043e\u0431\u0443\u0434\u044c 250 \u043a\u0430\u043c\u0435\u043d\u043d\u044b\u0445 \u0431\u043b\u043e\u043a\u043e\u0432 \u0437\u0430 \u043d\u0435\u0434\u0435\u043b\u044e.";
            case "hunter" -> "\u041f\u043e\u0431\u0435\u0434\u0438 50 \u043c\u043e\u043d\u0441\u0442\u0440\u043e\u0432 \u0437\u0430 \u043d\u0435\u0434\u0435\u043b\u044e.";
            case "adventurer" -> "\u041f\u0440\u043e\u0432\u0435\u0434\u0438 \u0432 \u0438\u0433\u0440\u0435 180 \u043c\u0438\u043d\u0443\u0442 \u0437\u0430 \u043d\u0435\u0434\u0435\u043b\u044e.";
            default -> "";
        };
    }

    private int rewardTokens(String id) {
        return switch (id) {
            case "stone" -> 15;
            case "wood" -> 15;
            case "hunt" -> 25;
            case "play" -> 20;
            case "miner" -> 100;
            case "hunter" -> 150;
            case "adventurer" -> 120;
            default -> 0;
        };
    }

    private int rewardXp(String id) {
        return switch (id) {
            case "stone", "wood" -> 30;
            case "hunt", "play" -> 45;
            case "miner" -> 150;
            case "hunter" -> 200;
            case "adventurer" -> 175;
            default -> 0;
        };
    }

    private boolean claimed(Player p, String period, String id) {
        String key = period.equals("daily") ? this.dailyPath(p) + ".claimed" : this.weeklyPath(p) + ".claimed";
        String value = this.data.getString(key, "");
        return List.of(value.split(",")).contains(id);
    }

    private void claim(Player p, String period, String id) {
        this.prepare(p);
        if (this.get(p, period, id) < this.target(period, id) || this.claimed(p, period, id)) {
            return;
        }
        String key = period.equals("daily") ? this.dailyPath(p) + ".claimed" : this.weeklyPath(p) + ".claimed";
        String old = this.data.getString(key, "");
        this.data.set(key, old.isEmpty() ? id : old + "," + id);
        String root = this.path(p);
        this.data.set(root + ".tokens", (Object)(this.data.getInt(root + ".tokens", 0) + this.rewardTokens(id)));
        this.data.save();
        p.addExperience(this.rewardXp(id));
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0417\u0430\u0434\u0430\u043d\u0438\u0435 \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u043e!");
        p.sendMessage("\u00a77\u041d\u0430\u0433\u0440\u0430\u0434\u0430: \u00a7e+" + this.rewardTokens(id) + " \u0436\u0435\u0442\u043e\u043d\u043e\u0432 \u00a78\u0438 \u00a7b+" + this.rewardXp(id) + " XP\u00a77.");
        p.sendMessage("\u00a78\u0416\u0435\u0442\u043e\u043d\u044b \u043c\u043e\u0436\u043d\u043e \u0431\u0443\u0434\u0435\u0442 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c \u0432 \u0431\u0443\u0434\u0443\u0449\u0438\u0445 \u0441\u0438\u0441\u0442\u0435\u043c\u0430\u0445 NEXORA.");
    }

    private String bar(int value, int max) {
        int filled = Math.min(10, (int)Math.floor((double)value * 10.0 / (double)max));
        return "\u00a7a" + "\u25b0".repeat(filled) + "\u00a78" + "\u25b1".repeat(10 - filled);
    }

    private void openJournal(Player p) {
        this.prepare(p);
        String root = this.path(p);
        int tokens = this.data.getInt(root + ".tokens", 0);
        int done = 0;
        for (String id : DAILY) {
            if (!this.claimed(p, "daily", id)) continue;
            ++done;
        }
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u2726 NEXORA \u00b7 \u0416\u0423\u0420\u041d\u0410\u041b \u0417\u0410\u0414\u0410\u041d\u0418\u0419", "\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a7b\u041f\u0423\u0422\u042c \u041f\u0420\u0418\u041a\u041b\u042e\u0427\u0415\u041d\u0418\u0419\n\u00a77\u0415\u0436\u0435\u0434\u043d\u0435\u0432\u043d\u044b\u0435 \u0438 \u043d\u0435\u0434\u0435\u043b\u044c\u043d\u044b\u0435 \u0438\u0441\u043f\u044b\u0442\u0430\u043d\u0438\u044f\n\n\u00a7e\u2726 \u0416\u0435\u0442\u043e\u043d\u044b: \u00a7f" + tokens + "    \u00a7a\u2714 \u0421\u0435\u0433\u043e\u0434\u043d\u044f: \u00a7f" + done + "/4\n\u00a78\u041e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u0435\u0436\u0435\u0434\u043d\u0435\u0432\u043d\u044b\u0445 \u0437\u0430\u0434\u0430\u043d\u0438\u0439: \u00a7f00:00\n\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0440\u0430\u0437\u0434\u0435\u043b:");
        form.addButton(new ElementButton("\u00a7l\u00a7e\u2600 \u0415\u0416\u0415\u0414\u041d\u0415\u0412\u041d\u042b\u0415 \u0417\u0410\u0414\u0410\u041d\u0418\u042f\n\u00a78\u041d\u043e\u0432\u044b\u0435 \u0438\u0441\u043f\u044b\u0442\u0430\u043d\u0438\u044f \u043a\u0430\u0436\u0434\u044b\u0439 \u0434\u0435\u043d\u044c"));
        form.addButton(new ElementButton("\u00a7l\u00a76\u265b \u041d\u0415\u0414\u0415\u041b\u042c\u041d\u042b\u0415 \u0418\u0421\u041f\u042b\u0422\u0410\u041d\u0418\u042f\n\u00a78\u0411\u043e\u043b\u044c\u0448\u0438\u0435 \u0446\u0435\u043b\u0438 \u0438 \u043d\u0430\u0433\u0440\u0430\u0434\u044b"));
        form.addButton(new ElementButton("\u00a7l\u00a7b\u2726 \u041c\u041e\u0418 \u0416\u0415\u0422\u041e\u041d\u042b\n\u00a78\u0411\u0430\u043b\u0430\u043d\u0441 \u0438 \u0438\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f"));
        form.addButton(new ElementButton("\u00a7l\u00a77\u2715 \u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            switch (form.getResponse().getClickedButtonId()) {
                case 0: {
                    this.openList(p, "daily");
                    break;
                }
                case 1: {
                    this.openList(p, "weekly");
                    break;
                }
                case 2: {
                    this.openTokens(p);
                    break;
                }
            }
        }));
        p.showFormWindow((FormWindow)form);
    }

    private void openList(Player p, String period) {
        this.prepare(p);
        String[] ids = period.equals("daily") ? DAILY : WEEKLY;
        String heading = period.equals("daily") ? "\u00a7l\u00a70\u2600 \u0415\u0416\u0415\u0414\u041d\u0415\u0412\u041d\u042b\u0415 \u0417\u0410\u0414\u0410\u041d\u0418\u042f" : "\u00a7l\u00a70\u265b \u041d\u0415\u0414\u0415\u041b\u042c\u041d\u042b\u0415 \u0418\u0421\u041f\u042b\u0422\u0410\u041d\u0418\u042f";
        FormWindowSimple form = new FormWindowSimple(heading, "\u00a77\u0412\u044b\u043f\u043e\u043b\u043d\u044f\u0439 \u0446\u0435\u043b\u0438, \u0437\u0430\u0431\u0438\u0440\u0430\u0439 \u043d\u0430\u0433\u0440\u0430\u0434\u044b \u0438 \u0440\u0430\u0437\u0432\u0438\u0432\u0430\u0439\u0441\u044f.\n\u00a78\u041d\u0430\u0436\u043c\u0438 \u043d\u0430 \u0437\u0430\u0434\u0430\u043d\u0438\u0435 \u0434\u043b\u044f \u043f\u043e\u0434\u0440\u043e\u0431\u043d\u043e\u0441\u0442\u0435\u0439.");
        for (String id : ids) {
            int value = this.get(p, period, id);
            int max = this.target(period, id);
            String status = this.claimed(p, period, id) ? "\u00a7a\u2713 \u041f\u041e\u041b\u0423\u0427\u0415\u041d\u041e" : (value >= max ? "\u00a7e\u2605 \u0413\u041e\u0422\u041e\u0412\u041e \u041a \u0421\u0411\u041e\u0420\u0423" : "\u00a77\u0412 \u041f\u0420\u041e\u0426\u0415\u0421\u0421\u0415");
            form.addButton(new ElementButton(this.title(id) + "\n" + this.bar(value, max) + " \u00a7f" + value + "/" + max + "  " + status));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414 \u0412 \u0416\u0423\u0420\u041d\u0410\u041b"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected < ids.length) {
                this.openQuest(p, period, ids[selected]);
            } else {
                this.openJournal(p);
            }
        }));
        p.showFormWindow((FormWindow)form);
    }

    private void openQuest(Player p, String period, String id) {
        int value = this.get(p, period, id);
        int max = this.target(period, id);
        boolean isClaimed = this.claimed(p, period, id);
        boolean complete = value >= max;
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u2726 \u041a\u0410\u0420\u0422\u041e\u0427\u041a\u0410 \u0417\u0410\u0414\u0410\u041d\u0418\u042f", this.title(id) + "\n\n\u00a77" + this.description(id) + "\n\n\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a7f\u041f\u0420\u041e\u0413\u0420\u0415\u0421\u0421\n" + this.bar(value, max) + " \u00a7b" + value + "\u00a77/\u00a7f" + max + "\n\n\u00a7f\u041d\u0410\u0413\u0420\u0410\u0414\u0410\n\u00a7e\u2726 " + this.rewardTokens(id) + " \u0436\u0435\u0442\u043e\u043d\u043e\u0432\n\u00a7b\u2727 " + this.rewardXp(id) + " \u043e\u043f\u044b\u0442\u0430\n\n" + (isClaimed ? "\u00a7a\u041d\u0430\u0433\u0440\u0430\u0434\u0430 \u0443\u0436\u0435 \u043f\u043e\u043b\u0443\u0447\u0435\u043d\u0430." : (complete ? "\u00a7e\u0426\u0435\u043b\u044c \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u0430! \u0417\u0430\u0431\u0435\u0440\u0438 \u043d\u0430\u0433\u0440\u0430\u0434\u0443." : "\u00a77\u041f\u0440\u043e\u0434\u043e\u043b\u0436\u0430\u0439, \u0443 \u0442\u0435\u0431\u044f \u0432\u0441\u0451 \u043f\u043e\u043b\u0443\u0447\u0438\u0442\u0441\u044f!")) + "\n\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501");
        if (complete && !isClaimed) {
            form.addButton(new ElementButton("\u00a7l\u00a7a\u2726 \u0417\u0410\u0411\u0420\u0410\u0422\u042c \u041d\u0410\u0413\u0420\u0410\u0414\u0423"));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (complete && !isClaimed && selected == 0) {
                this.claim(p, period, id);
                this.openList(p, period);
            } else {
                this.openList(p, period);
            }
        }));
        p.showFormWindow((FormWindow)form);
    }

    private void openTokens(Player p) {
        int tokens = this.data.getInt(this.path(p) + ".tokens", 0);
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u2726 \u041a\u041e\u0428\u0415\u041b\u0401\u041a \u041f\u0420\u0418\u041a\u041b\u042e\u0427\u0415\u041d\u0426\u0410", "\u00a7e\u2726 \u0422\u0412\u041e\u0418 \u0416\u0415\u0422\u041e\u041d\u042b: \u00a7f" + tokens + "\n\n\u00a77\u0416\u0435\u0442\u043e\u043d\u044b \u0432\u044b\u0434\u0430\u044e\u0442\u0441\u044f \u0437\u0430 \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u043d\u044b\u0435 \u0437\u0430\u0434\u0430\u043d\u0438\u044f.\n\u00a78\u0412 \u0441\u043b\u0435\u0434\u0443\u044e\u0449\u0438\u0445 \u043e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u044f\u0445 \u0438\u0445 \u043c\u043e\u0436\u043d\u043e \u0431\u0443\u0434\u0435\u0442 \u0442\u0440\u0430\u0442\u0438\u0442\u044c \u0432 \u043c\u0430\u0433\u0430\u0437\u0438\u043d\u0435 NEXORA.");
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (!form.wasClosed()) {
                this.openJournal(p);
            }
        }));
        p.showFormWindow((FormWindow)form);
    }

    private void tickPlaytime() {
        for (Player p : this.getServer().getOnlinePlayers().values()) {
            this.prepare(p);
            this.add(p, "daily", "play", 1);
            this.add(p, "weekly", "adventurer", 1);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        this.prepare(e.getPlayer());
        this.data.save();
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        int id = e.getBlock().getId();
        if (id == 1 || id == this.stoneId()) {
            this.add(p, "daily", "stone", 1);
            this.add(p, "weekly", "miner", 1);
        }
        if (id == 17 || id == 162) {
            this.add(p, "daily", "wood", 1);
        }
    }

    private int stoneId() {
        return 1;
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent e) {
        EntityDamageEvent lastDamage = e.getEntity().getLastDamageCause();
        if (lastDamage instanceof EntityDamageByEntityEvent damage && damage.getDamager() instanceof Player player) {
            this.add(player, "daily", "hunt", 1);
            this.add(player, "weekly", "hunter", 1);
        }
    }

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof cn.nukkit.Player player) {
            cn.nukkit.plugin.Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
            if (donate != null && donate.isEnabled()) {
                try {
                    Object allowed = donate.getClass()
                            .getMethod("hasPermission", java.util.UUID.class, String.class)
                            .invoke(donate, player.getUniqueId(), permission);
                    if (allowed instanceof Boolean) return (Boolean) allowed;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Fall back to the native permission system.
                }
            }
        }
        return sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
            if (!hasUnifiedPermission(sender, "nexora.quests.admin")) {
                sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
                return true;
            }
            if (args.length >= 3 && args[1].equalsIgnoreCase("tokens")) {
                Player target = this.getServer().getPlayer(args[2]);
                if (target == null || args.length < 4) {
                    sender.sendMessage("\u00a7c/quests admin tokens <\u0438\u0433\u0440\u043e\u043a> <\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e>");
                    return true;
                }
                try {
                    int amount = Integer.parseInt(args[3]);
                    if (amount < 0) {
                        throw new NumberFormatException();
                    }
                    String root = this.path(target);
                    this.data.set(root + ".tokens", (Object)(this.data.getInt(root + ".tokens", 0) + amount));
                    this.data.save();
                    sender.sendMessage("\u00a7a\u0412\u044b\u0434\u0430\u043d\u043e \u0436\u0435\u0442\u043e\u043d\u043e\u0432: " + amount);
                }
                catch (NumberFormatException ex) {
                    sender.sendMessage("\u00a7c\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u0434\u043e\u043b\u0436\u043d\u043e \u0431\u044b\u0442\u044c \u043f\u043e\u043b\u043e\u0436\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u043c \u0447\u0438\u0441\u043b\u043e\u043c.");
                }
                return true;
            }
            sender.sendMessage("\u00a7e/quests admin tokens <\u0438\u0433\u0440\u043e\u043a> <\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e>");
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a7c\u042d\u0442\u0430 \u043a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
            return true;
        }
        Player p = (Player)sender;
        if (!p.hasPermission("nexora.quests.use")) {
            p.sendMessage("\u00a7c\u041d\u0435\u0442 \u043f\u0440\u0430\u0432.");
            return true;
        }
        this.openJournal(p);
        return true;
    }
}

