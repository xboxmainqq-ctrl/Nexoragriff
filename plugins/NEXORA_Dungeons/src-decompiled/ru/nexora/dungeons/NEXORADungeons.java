/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.block.Block
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.entity.Entity
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.entity.EntityDeathEvent
 *  cn.nukkit.event.player.PlayerQuitEvent
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.item.Item
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.Position
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 */
package ru.nexora.dungeons;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDeathEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.item.Item;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NEXORADungeons
extends PluginBase
implements Listener {
    private Config config;
    private final Map<UUID, Run> runs = new ConcurrentHashMap<UUID, Run>();
    private final Map<Long, Run> mobOwners = new ConcurrentHashMap<Long, Run>();
    private static final Difficulty EASY = new Difficulty("easy", "\u00a7a\u041b\u0451\u0433\u043a\u0430\u044f", 3, 2, 80, 3, 20);
    private static final Difficulty NORMAL = new Difficulty("normal", "\u00a7e\u041e\u0431\u044b\u0447\u043d\u0430\u044f", 5, 3, 160, 7, 30);
    private static final Difficulty HARD = new Difficulty("hard", "\u00a7c\u0418\u0441\u043f\u044b\u0442\u0430\u043d\u0438\u0435", 7, 4, 300, 15, 45);

    public void onEnable() {
        if (!this.getDataFolder().exists() && !this.getDataFolder().mkdirs()) {
            this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0430\u043f\u043a\u0443 NEXORA_Dungeons.");
            this.getServer().getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        this.config = new Config(new File(this.getDataFolder(), "config.yml"), 2);
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getLogger().info("NEXORA Dungeons 1.0.0 \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439 /dungeon.");
    }

    public void onDisable() {
        for (Run run : new ArrayList<Run>(this.runs.values())) {
            this.cleanup(run);
        }
        this.runs.clear();
        this.mobOwners.clear();
        if (this.config != null) {
            this.config.save();
        }
    }

    private Position readPosition(String key) {
        Level level;
        if (!this.config.exists(key + ".world")) {
            return null;
        }
        String world = this.config.getString(key + ".world");
        if (!this.getServer().isLevelLoaded(world)) {
            this.getServer().loadLevel(world);
        }
        if ((level = this.getServer().getLevelByName(world)) == null) {
            return null;
        }
        return new Position(this.config.getDouble(key + ".x"), this.config.getDouble(key + ".y"), this.config.getDouble(key + ".z"), level);
    }

    private void savePosition(String key, Player p) {
        this.config.set(key + ".world", (Object)p.getLevel().getName());
        this.config.set(key + ".x", (Object)p.getX());
        this.config.set(key + ".y", (Object)p.getY());
        this.config.set(key + ".z", (Object)p.getZ());
        this.config.save();
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0422\u043e\u0447\u043a\u0430 \u00ab" + key + "\u00bb \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430.");
    }

    private void put(Level level, int x, int y, int z, int id, int meta) {
        level.setBlock(new Vector3((double)x, (double)y, (double)z), Block.get((int)id, (int)meta), false, false);
    }

    private void buildMine(Player p) {
        int z;
        int i;
        int x;
        int x2;
        int x3;
        int d2;
        int h;
        int z2;
        Level level = p.getLevel();
        int cx = p.getFloorX();
        int cy = p.getFloorY();
        int cz = p.getFloorZ();
        Random random = new Random(7319L);
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e\u0421\u0442\u0440\u043e\u044e \u0437\u0430\u0431\u0440\u043e\u0448\u0435\u043d\u043d\u0443\u044e \u0448\u0430\u0445\u0442\u0443... \u042d\u0442\u043e \u043c\u043e\u0436\u0435\u0442 \u0437\u0430\u043d\u044f\u0442\u044c \u043d\u0435\u0441\u043a\u043e\u043b\u044c\u043a\u043e \u0441\u0435\u043a\u0443\u043d\u0434.");
        for (int x4 = -24; x4 <= 24; ++x4) {
            for (z2 = -24; z2 <= 24; ++z2) {
                double distance = Math.sqrt(x4 * x4 + z2 * z2);
                if (distance > 24.0) continue;
                int wx = cx + x4;
                int wz = cz + z2;
                for (int y = 0; y <= 9; ++y) {
                    this.put(level, wx, cy + y, wz, 0, 0);
                }
                int floor = random.nextInt(100) < 13 ? 48 : (random.nextInt(100) < 10 ? 13 : 4);
                this.put(level, wx, cy - 1, wz, floor, 0);
                if (distance >= 21.5) {
                    int height = 7 + random.nextInt(3);
                    for (h = 0; h < height; ++h) {
                        int rock = random.nextInt(100) < 18 ? 48 : (random.nextBoolean() ? 1 : 4);
                        this.put(level, wx, cy + h, wz, rock, 0);
                    }
                    if (random.nextInt(100) < 72) {
                        this.put(level, wx, cy + 9, wz, random.nextInt(100) < 20 ? 48 : 1, 0);
                    }
                    if (random.nextInt(100) >= 12) continue;
                    this.put(level, wx, cy + 8, wz, 89, 0);
                    continue;
                }
                if (random.nextInt(100) >= 3) continue;
                this.put(level, wx, cy - 1, wz, 2, 0);
                this.put(level, wx, cy, wz, 31, 1);
            }
        }
        int[] x4 = new int[]{-15, -5, 5, 15};
        z2 = x4.length;
        for (d2 = 0; d2 < z2; ++d2) {
            int sx = x4[d2];
            for (int sz : new int[]{-15, 0, 15}) {
                for (h = 0; h < 7; ++h) {
                    this.put(level, cx + sx, cy + h, cz + sz, 17, 0);
                    this.put(level, cx + sx + 1, cy + h, cz + sz, 17, 0);
                }
                for (int dx = 0; dx < 3; ++dx) {
                    this.put(level, cx + sx + dx, cy + 6, cz + sz, 17, 0);
                }
                this.put(level, cx + sx, cy + 7, cz + sz, 5, 0);
                this.put(level, cx + sx + 1, cy + 7, cz + sz, 5, 0);
            }
        }
        for (x3 = -17; x3 <= 17; ++x3) {
            if (x3 % 3 == 0) {
                this.put(level, cx + x3, cy - 1, cz - 8, 5, 0);
            }
            this.put(level, cx + x3, cy, cz - 8, 66, 0);
            if (x3 % 3 != 0) continue;
            this.put(level, cx + x3, cy, cz - 7, 5, 0);
            this.put(level, cx + x3, cy, cz - 9, 5, 0);
        }
        for (int z3 = -23; z3 <= -17; ++z3) {
            this.put(level, cx - 4, cy, cz + z3, 17, 0);
            this.put(level, cx + 4, cy, cz + z3, 17, 0);
            this.put(level, cx - 4, cy + 1, cz + z3, 17, 0);
            this.put(level, cx + 4, cy + 1, cz + z3, 17, 0);
            if (z3 % 2 != 0) continue;
            for (x2 = -4; x2 <= 4; ++x2) {
                this.put(level, cx + x2, cy + 3, cz + z3, 5, 0);
            }
        }
        for (x3 = -13; x3 <= -7; ++x3) {
            for (z2 = 9; z2 <= 15; ++z2) {
                this.put(level, cx + x3, cy - 1, cz + z2, 5, 0);
            }
        }
        int[] x5 = new int[]{-13, -7};
        z2 = x5.length;
        for (d2 = 0; d2 < z2; ++d2) {
            int x6 = x5[d2];
            for (int z4 : new int[]{9, 15}) {
                for (h = 0; h < 3; ++h) {
                    this.put(level, cx + x6, cy + h, cz + z4, 85, 0);
                }
                this.put(level, cx + x6, cy + 3, cz + z4, 89, 0);
            }
        }
        for (x = -12; x <= -8; ++x) {
            this.put(level, cx + x, cy + 2, cz + 9, 35, 7);
            this.put(level, cx + x, cy + 2, cz + 15, 35, 7);
        }
        this.put(level, cx - 10, cy, cz + 11, 54, 0);
        this.put(level, cx - 9, cy, cz + 11, 54, 0);
        this.put(level, cx - 11, cy + 1, cz + 12, 50, 5);
        for (x = 10; x <= 16; ++x) {
            for (z2 = 8; z2 <= 14; ++z2) {
                if ((x - 13) * (x - 13) + (z2 - 11) * (z2 - 11) > 9) continue;
                this.put(level, cx + x, cy - 1, cz + z2, 9, 0);
            }
        }
        for (i = 0; i < 18; ++i) {
            x2 = 10 + random.nextInt(8);
            z = 7 + random.nextInt(9);
            this.put(level, cx + x2, cy, cz + z, random.nextBoolean() ? 39 : 40, 0);
            if (random.nextInt(3) != 0) continue;
            this.put(level, cx + x2, cy + 1, cz + z, 89, 0);
        }
        for (i = 0; i < 95; ++i) {
            x2 = random.nextInt(43) - 21;
            if (x2 * x2 + (z = random.nextInt(43) - 21) * z > 400) continue;
            int y = random.nextInt(5) + 3;
            if (random.nextBoolean()) {
                this.put(level, cx + x2, cy + y, cz + z, 18, random.nextInt(4));
                continue;
            }
            this.put(level, cx + x2, cy + y, cz + z, 106, random.nextInt(4));
        }
        for (i = 0; i < 24; ++i) {
            x2 = random.nextInt(39) - 19;
            z = random.nextInt(39) - 19;
            this.put(level, cx + x2, cy + 1, cz + z, 30, 0);
        }
        int[] ores = new int[]{16, 15, 14, 21, 56};
        for (int i2 = 0; i2 < 42; ++i2) {
            double a = random.nextDouble() * Math.PI * 2.0;
            int x7 = (int)Math.round(Math.cos(a) * 22.0);
            int z5 = (int)Math.round(Math.sin(a) * 22.0);
            this.put(level, cx + x7, cy + 1 + random.nextInt(4), cz + z5, ores[random.nextInt(ores.length)], 0);
        }
        for (x2 = -18; x2 <= 18; x2 += 6) {
            this.put(level, cx + x2, cy + 3, cz - 12, 50, 5);
            this.put(level, cx + x2, cy + 3, cz + 12, 50, 5);
        }
        this.savePosition("spawn", p);
        p.sendMessage("\u00a7a\u0428\u0430\u0445\u0442\u0430 \u0433\u043e\u0442\u043e\u0432\u0430! \u00a77\u0422\u043e\u0447\u043a\u0430 \u0432\u0445\u043e\u0434\u0430 \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430 \u0437\u0434\u0435\u0441\u044c.");
        p.sendMessage("\u00a77\u0422\u0435\u043f\u0435\u0440\u044c \u043f\u043e\u0441\u0442\u0430\u0432\u044c \u0442\u043e\u0447\u043a\u0443 \u0432\u044b\u0445\u043e\u0434\u0430 \u0438 \u0432\u044b\u043f\u043e\u043b\u043d\u0438 \u00a7e/dungeon setexit\u00a77.");
    }

    private void openMenu(Player p) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u2726 NEXORA \u00b7 \u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u042f", "\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a7b\u0418\u0421\u041f\u042b\u0422\u0410\u041d\u0418\u0415 \u0413\u0415\u0420\u041e\u042f\n\u00a77\u041f\u0440\u043e\u0439\u0434\u0438 \u0432\u043e\u043b\u043d\u044b \u043c\u043e\u043d\u0441\u0442\u0440\u043e\u0432 \u0438 \u043e\u0434\u043e\u043b\u0435\u0439 \u0444\u0438\u043d\u0430\u043b\u044c\u043d\u043e\u0433\u043e \u0431\u043e\u0441\u0441\u0430.\n\u00a78\u0427\u0435\u043c \u0432\u044b\u0448\u0435 \u0441\u043b\u043e\u0436\u043d\u043e\u0441\u0442\u044c \u2014 \u0442\u0435\u043c \u0446\u0435\u043d\u043d\u0435\u0435 \u043d\u0430\u0433\u0440\u0430\u0434\u0430.\n\n\u00a7a\u041b\u0401\u0413\u041a\u0410\u042f \u00a78\u00b7 \u00a7f3 \u0432\u043e\u043b\u043d\u044b\n\u00a7e\u041e\u0411\u042b\u0427\u041d\u0410\u042f \u00a78\u00b7 \u00a7f5 \u0432\u043e\u043b\u043d\n\u00a7c\u0418\u0421\u041f\u042b\u0422\u0410\u041d\u0418\u0415 \u00a78\u00b7 \u00a7f7 \u0432\u043e\u043b\u043d\n\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0443\u0440\u043e\u0432\u0435\u043d\u044c \u0441\u043b\u043e\u0436\u043d\u043e\u0441\u0442\u0438:");
        form.addButton(new ElementButton("\u00a7l\u00a7a\u2694 \u041b\u0401\u0413\u041a\u041e\u0415 \u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u0415\n\u00a78\u0414\u043b\u044f \u043d\u0430\u0447\u0438\u043d\u0430\u044e\u0449\u0438\u0445"));
        form.addButton(new ElementButton("\u00a7l\u00a7e\u2694 \u041e\u0411\u042b\u0427\u041d\u041e\u0415 \u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u0415\n\u00a78\u041d\u0430\u0441\u0442\u043e\u044f\u0449\u0435\u0435 \u0438\u0441\u043f\u044b\u0442\u0430\u043d\u0438\u0435"));
        form.addButton(new ElementButton("\u00a7l\u00a7c\u2620 \u0421\u041b\u041e\u0416\u041d\u041e\u0415 \u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u0415\n\u00a78\u0414\u043b\u044f \u043f\u043e\u0434\u0433\u043e\u0442\u043e\u0432\u043b\u0435\u043d\u043d\u044b\u0445"));
        form.addButton(new ElementButton("\u00a77\u2715 \u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            switch (form.getResponse().getClickedButtonId()) {
                case 0: {
                    this.start(p, EASY);
                    break;
                }
                case 1: {
                    this.start(p, NORMAL);
                    break;
                }
                case 2: {
                    this.start(p, HARD);
                    break;
                }
            }
        }));
        p.showFormWindow((FormWindow)form);
    }

    private void start(Player p, Difficulty difficulty) {
        if (this.runs.containsKey(p.getUniqueId())) {
            p.sendMessage("\u00a7c\u0422\u044b \u0443\u0436\u0435 \u043f\u0440\u043e\u0445\u043e\u0434\u0438\u0448\u044c \u043f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439 /dungeon leave.");
            return;
        }
        Position spawn = this.readPosition("spawn");
        if (spawn == null) {
            p.sendMessage("\u00a7c\u041f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435 \u0435\u0449\u0451 \u043d\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043d\u043e. \u0410\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440 \u0434\u043e\u043b\u0436\u0435\u043d \u0432\u044b\u043f\u043e\u043b\u043d\u0438\u0442\u044c /dungeon setspawn \u0438 /dungeon setexit.");
            return;
        }
        Run run = new Run(p, difficulty);
        this.runs.put(p.getUniqueId(), run);
        p.teleport(spawn);
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7f\u041f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435: " + difficulty.title);
        p.sendMessage("\u00a77\u041f\u043e\u0431\u0435\u0436\u0434\u0430\u0439 \u0432\u0441\u0435\u0445 \u0432\u0440\u0430\u0433\u043e\u0432 \u043a\u0430\u0436\u0434\u043e\u0439 \u0432\u043e\u043b\u043d\u044b. \u00a7e\u0412\u044b\u0445\u043e\u0434: /dungeon leave");
        this.spawnWave(run);
    }

    private void spawnWave(Run run) {
        if (!run.player.isOnline()) {
            this.cleanup(run);
            return;
        }
        ++run.wave;
        run.alive.clear();
        boolean bossWave = run.wave == run.difficulty.waves;
        int count = bossWave ? 1 : run.difficulty.baseMobs + (run.wave - 1);
        run.player.sendMessage("\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501");
        run.player.sendMessage(bossWave ? "\u00a7c\u2620 \u0424\u0418\u041d\u0410\u041b\u042c\u041d\u042b\u0419 \u0411\u041e\u0421\u0421! \u00a77\u0412\u043e\u043b\u043d\u0430 " + run.wave + "/" + run.difficulty.waves : "\u00a7b\u2694 \u0412\u041e\u041b\u041d\u0410 " + run.wave + "/" + run.difficulty.waves + " \u00a77\u00b7 \u0412\u0440\u0430\u0433\u043e\u0432: " + count);
        for (int i = 0; i < count; ++i) {
            String string;
            if (bossWave) {
                string = "IronGolem";
            } else {
                switch ((run.wave + i) % 3) {
                    case 0: {
                        string = "Zombie";
                        break;
                    }
                    case 1: {
                        string = "Skeleton";
                        break;
                    }
                    default: {
                        string = "Spider";
                    }
                }
            }
            String type = string;
            double angle = Math.PI * 2 * (double)i / (double)Math.max(1, count);
            Position pos = new Position(run.player.getX() + Math.cos(angle) * 4.0, run.player.getY(), run.player.getZ() + Math.sin(angle) * 4.0, run.player.getLevel());
            Entity mob = Entity.createEntity((String)type, (Position)pos, (Object[])new Object[0]);
            if (mob == null) {
                run.player.sendMessage("\u00a7c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0440\u043e\u0442\u0438\u0432\u043d\u0438\u043a\u0430: " + type);
                continue;
            }
            if (bossWave) {
                mob.setNameTag("\u00a7c\u2620 \u041f\u041e\u0412\u0415\u041b\u0418\u0422\u0415\u041b\u042c \u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u042f");
                mob.setNameTagVisible(true);
                mob.setNameTagAlwaysVisible(true);
                mob.setMaxHealth(run.difficulty.health * 4);
                mob.setHealth((float)(run.difficulty.health * 4));
            } else {
                mob.setNameTag("\u00a7c\u0421\u0442\u0440\u0430\u0436 \u043f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u044f");
                mob.setNameTagVisible(true);
            }
            mob.spawnToAll();
            run.alive.add(mob.getId());
            run.entities.put(mob.getId(), mob);
            this.mobOwners.put(mob.getId(), run);
        }
        if (run.alive.isEmpty()) {
            run.player.sendMessage("\u00a7c\u0412 \u044d\u0442\u043e\u0439 \u0432\u043e\u043b\u043d\u0435 \u043d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u0432\u0440\u0430\u0433\u043e\u0432. \u041f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435 \u043e\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u043e.");
            this.finish(run, false);
        }
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent event) {
        long id = event.getEntity().getId();
        Run run = this.mobOwners.remove(id);
        if (run == null || !this.runs.containsKey(run.player.getUniqueId())) {
            return;
        }
        run.alive.remove(id);
        if (run.alive.isEmpty()) {
            if (run.wave >= run.difficulty.waves) {
                this.finish(run, true);
            } else {
                this.getServer().getScheduler().scheduleDelayedTask((Plugin)this, () -> {
                    if (this.runs.get(run.player.getUniqueId()) == run) {
                        this.spawnWave(run);
                    }
                }, 40);
            }
        }
    }

    private void finish(Run run, boolean success) {
        this.cleanupMobs(run);
        this.runs.remove(run.player.getUniqueId());
        if (!run.player.isOnline()) {
            return;
        }
        if (success) {
            run.player.addExperience(run.difficulty.rewardXp);
            giveOrDrop(run.player, Item.get((int)266, (Integer)0, (int)run.difficulty.rewardGold), "dungeon reward");
            run.player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u0415 \u041f\u0420\u041e\u0419\u0414\u0415\u041d\u041e!");
            run.player.sendMessage("\u00a77\u041d\u0430\u0433\u0440\u0430\u0434\u0430: \u00a7b+" + run.difficulty.rewardXp + " XP \u00a78\u0438 \u00a76+" + run.difficulty.rewardGold + " \u0437\u043e\u043b\u043e\u0442\u044b\u0445 \u0441\u043b\u0438\u0442\u043a\u043e\u0432\u00a77.");
        } else {
            run.player.sendMessage("\u00a7c\u041f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435 \u0437\u0430\u0432\u0435\u0440\u0448\u0435\u043d\u043e \u0431\u0435\u0437 \u043d\u0430\u0433\u0440\u0430\u0434\u044b.");
        }
        Position exit = this.readPosition("exit");
        if (exit != null) {
            run.player.teleport(exit);
        }
    }

    private void giveOrDrop(Player player, Item item, String source) {
        if (item == null || item.isNull()) return;
        Item[] leftovers = player.getInventory().addItem(item);
        if (leftovers == null) return;
        for (Item leftover : leftovers) {
            if (leftover == null || leftover.isNull()) continue;
            player.getLevel().dropItem(player, leftover, null, true, 40);
            getLogger().warning("Не поместилась награда (" + source + ") игроку " + player.getName()
                    + "; остаток выброшен рядом с ним.");
        }
    }

    private void cleanupMobs(Run run) {
        for (Map.Entry<Long, Entity> entry : new HashMap<Long, Entity>(run.entities).entrySet()) {
            Entity entity = entry.getValue();
            if (entity != null && !entity.isClosed()) {
                entity.close();
            }
            this.mobOwners.remove(entry.getKey());
        }
        run.entities.clear();
        run.alive.clear();
    }

    private void cleanup(Run run) {
        this.cleanupMobs(run);
        this.runs.remove(run.player.getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Run run = this.runs.get(event.getPlayer().getUniqueId());
        if (run != null) {
            this.cleanup(run);
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
            return true;
        }
        Player p = (Player)sender;
        if (args.length > 0) {
            if (!p.hasPermission("nexora.dungeons.admin") && !p.isOp()) {
                p.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
                return true;
            }
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "buildmine": {
                    this.buildMine(p);
                    return true;
                }
                case "setspawn": {
                    this.savePosition("spawn", p);
                    return true;
                }
                case "setexit": {
                    this.savePosition("exit", p);
                    return true;
                }
                case "leave": {
                    Run run = this.runs.get(p.getUniqueId());
                    if (run == null) {
                        p.sendMessage("\u00a77\u0422\u044b \u0441\u0435\u0439\u0447\u0430\u0441 \u043d\u0435 \u0432 \u043f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435.");
                        return true;
                    }
                    this.cleanup(run);
                    Position exit = this.readPosition("exit");
                    if (exit != null) {
                        p.teleport(exit);
                    }
                    p.sendMessage("\u00a7e\u0422\u044b \u043f\u043e\u043a\u0438\u043d\u0443\u043b \u043f\u043e\u0434\u0437\u0435\u043c\u0435\u043b\u044c\u0435. \u041d\u0430\u0433\u0440\u0430\u0434\u0430 \u043d\u0435 \u0432\u044b\u0434\u0430\u043d\u0430.");
                    return true;
                }
            }
            p.sendMessage("\u00a7e/dungeon \u00a77| \u00a7e/dungeon buildmine \u00a77| \u00a7e/dungeon setspawn \u00a77| \u00a7e/dungeon setexit \u00a77| \u00a7e/dungeon leave");
            return true;
        }
        if (!p.hasPermission("nexora.dungeons.use")) {
            p.sendMessage("\u00a7c\u041d\u0435\u0442 \u043f\u0440\u0430\u0432.");
            return true;
        }
        this.openMenu(p);
        return true;
    }

    private static final class Run {
        final Player player;
        final Difficulty difficulty;
        final Set<Long> alive = new HashSet<Long>();
        final Map<Long, Entity> entities = new HashMap<Long, Entity>();
        int wave = 0;

        Run(Player player, Difficulty difficulty) {
            this.player = player;
            this.difficulty = difficulty;
        }
    }

    private static final class Difficulty {
        final String id;
        final String title;
        final int waves;
        final int baseMobs;
        final int rewardXp;
        final int rewardGold;
        final int health;

        Difficulty(String id, String title, int waves, int baseMobs, int rewardXp, int rewardGold, int health) {
            this.id = id;
            this.title = title;
            this.waves = waves;
            this.baseMobs = baseMobs;
            this.rewardXp = rewardXp;
            this.rewardGold = rewardGold;
            this.health = health;
        }
    }
}

