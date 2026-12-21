/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.Server
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.Location
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.mapbuilder;

import cn.nukkit.Player;
import cn.nukkit.Server;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.level.Level;
import cn.nukkit.level.Location;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Queue;
import java.util.regex.Pattern;

public final class NEXORAMapBuilder
extends PluginBase {
    private static final Pattern NAME = Pattern.compile("[a-zA-Z0-9_-]{1,32}");
    private static final int AIR = 0;
    private static final int STONE = 1;
    private static final int GRASS = 2;
    private static final int DIRT = 3;
    private static final int COBBLE = 4;
    private static final int PLANKS = 5;
    private static final int BEDROCK = 7;
    private static final int WATER = 9;
    private static final int SAND = 12;
    private static final int LOG = 17;
    private static final int LEAVES = 18;
    private static final int GLASS = 20;
    private static final int SANDSTONE = 24;
    private static final int WOOL = 35;
    private static final int BRICK = 45;
    private static final int BOOKSHELF = 47;
    private static final int MOSSY = 48;
    private static final int OBSIDIAN = 49;
    private static final int TORCH = 50;
    private static final int STAIRS = 53;
    private static final int FENCE = 85;
    private static final int NETHERRACK = 87;
    private static final int GLOWSTONE = 89;
    private static final int STONE_BRICK = 98;
    private static final int IRON_BARS = 101;
    private static final int GLASS_PANE = 102;
    private static final int WOOD_SLAB = 126;
    private static final int QUARTZ = 155;
    private static final int SEA_LANTERN = 169;
    private static final int PRISMARINE = 168;
    private Config locations;
    private final Queue<BlockChange> queue = new ArrayDeque<BlockChange>();
    private int taskId = -1;
    private int ox;
    private int oy;
    private int oz;
    private int cx;
    private int cz;
    private int cy;
    private int placed;
    private int removed;
    private Level activeLevel;
    private Player activePlayer;
    private boolean clearing;
    private static final int CLEAR_RADIUS = 60;
    private static final int CLEAR_TOP = 127;
    private static final int CLEAR_BUDGET = 1200;
    private static final int PLACE_BUDGET = 400;

    public void onEnable() {
        if (!this.getDataFolder().exists() && !this.getDataFolder().mkdirs()) {
            this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0430\u043f\u043a\u0443 \u0434\u0430\u043d\u043d\u044b\u0445 MapBuilder.");
            this.getServer().getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        this.locations = new Config(new File(this.getDataFolder(), "locations.yml"), 2);
        this.getLogger().info("NEXORA MapBuilder \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d. \u0422\u043e\u0447\u0435\u043a: " + this.locations.getSection("locations").size());
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nexora.admin") && !sender.isOp()) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            this.help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setspawn": {
                this.saveLocation(sender, "spawn");
                break;
            }
            case "setloc": {
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c/nexora setloc <\u0438\u043c\u044f>");
                    break;
                }
                this.saveLocation(sender, args[1]);
                break;
            }
            case "locations": {
                this.listLocations(sender);
                break;
            }
            case "tp": {
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c/nexora tp <\u0438\u043c\u044f>");
                    break;
                }
                this.teleportTo(sender, args[1]);
                break;
            }
            case "build": {
                String district;
                if (!(sender instanceof Player)) {
                    sender.sendMessage("\u00a7c\u0421\u0442\u0440\u043e\u0438\u0442\u0435\u043b\u044c\u0441\u0442\u0432\u043e \u0437\u0430\u043f\u0443\u0441\u043a\u0430\u0435\u0442\u0441\u044f \u0438\u0437 \u0438\u0433\u0440\u044b.");
                    break;
                }
                Player p = (Player)sender;
                String string = district = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "arden";
                if (!district.equals("arden")) {
                    sender.sendMessage("\u00a7c\u0414\u043e\u0441\u0442\u0443\u043f\u043d\u043e: /nexora build arden");
                    break;
                }
                this.buildArden(p);
                break;
            }
            default: {
                this.help(sender);
            }
        }
        return true;
    }

    private void saveLocation(CommandSender sender, String name) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a7c\u0422\u043e\u043b\u044c\u043a\u043e \u0432 \u0438\u0433\u0440\u0435.");
            return;
        }
        Player p = (Player)sender;
        if (!NAME.matcher(name).matches()) {
            sender.sendMessage("\u00a7c\u0418\u043c\u044f: \u043b\u0430\u0442\u0438\u043d\u0438\u0446\u0430, \u0446\u0438\u0444\u0440\u044b, _ \u0438\u043b\u0438 -, 1\u201332 \u0441\u0438\u043c\u0432\u043e\u043b\u0430.");
            return;
        }
        String path = "locations." + name.toLowerCase(Locale.ROOT);
        Location l = p.getLocation();
        this.locations.set(path + ".world", (Object)p.getLevel().getFolderName());
        this.locations.set(path + ".x", (Object)l.getX());
        this.locations.set(path + ".y", (Object)l.getY());
        this.locations.set(path + ".z", (Object)l.getZ());
        this.locations.set(path + ".yaw", (Object)l.getYaw());
        this.locations.set(path + ".pitch", (Object)l.getPitch());
        this.locations.save();
        sender.sendMessage("\u00a7a\u0422\u043e\u0447\u043a\u0430 \u00a7f" + name + " \u00a7a\u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430.");
    }

    private void listLocations(CommandSender sender) {
        ConfigSection saved = this.locations.getSection("locations");
        if (saved.isEmpty()) {
            sender.sendMessage("\u00a7e\u0422\u043e\u0447\u0435\u043a \u043f\u043e\u043a\u0430 \u043d\u0435\u0442.");
            return;
        }
        sender.sendMessage("\u00a76\u0421\u043e\u0445\u0440\u0430\u043d\u0451\u043d\u043d\u044b\u0435 \u0442\u043e\u0447\u043a\u0438 NEXORA:");
        for (String key : saved.keySet()) {
            sender.sendMessage("\u00a7e- \u00a7f" + key);
        }
    }

    private void teleportTo(CommandSender sender, String name) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a7c\u0422\u043e\u043b\u044c\u043a\u043e \u0432 \u0438\u0433\u0440\u0435.");
            return;
        }
        Player p = (Player)sender;
        if (!NAME.matcher(name).matches()) {
            sender.sendMessage("\u00a7c\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u043e\u0435 \u0438\u043c\u044f.");
            return;
        }
        String path = "locations." + name.toLowerCase(Locale.ROOT);
        if (!this.locations.exists(path)) {
            sender.sendMessage("\u00a7c\u0422\u043e\u0447\u043a\u0430 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u0430.");
            return;
        }
        Level level = Server.getInstance().getLevelByName(this.locations.getString(path + ".world", ""));
        if (level == null) {
            sender.sendMessage("\u00a7c\u041c\u0438\u0440 \u0442\u043e\u0447\u043a\u0438 \u043d\u0435 \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d.");
            return;
        }
        Location dest = new Location(this.locations.getDouble(path + ".x"), this.locations.getDouble(path + ".y"), this.locations.getDouble(path + ".z"), (double)((float)this.locations.getDouble(path + ".yaw")), (double)((float)this.locations.getDouble(path + ".pitch")), level);
        p.teleport(dest);
        sender.sendMessage("\u00a7a\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u0430\u0446\u0438\u044f \u043a \u00a7f" + name + "\u00a7a.");
    }

    private void buildArden(Player p) {
        if (this.taskId != -1) {
            p.sendMessage("\u00a7c\u0413\u0435\u043d\u0435\u0440\u0430\u0442\u043e\u0440 \u0443\u0436\u0435 \u0440\u0430\u0431\u043e\u0442\u0430\u0435\u0442.");
            return;
        }
        this.activeLevel = p.getLevel();
        this.activePlayer = p;
        this.ox = p.getFloorX();
        this.oy = Math.max(5, p.getFloorY());
        this.oz = p.getFloorZ();
        String marker = "builds.arden." + this.activeLevel.getFolderName();
        if (this.locations.getBoolean(marker + ".complete", false)) {
            p.sendMessage("\u00a7e\u0410\u0440\u0434\u0435\u043d \u0443\u0436\u0435 \u043e\u0442\u043c\u0435\u0447\u0435\u043d \u043a\u0430\u043a \u043f\u043e\u0441\u0442\u0440\u043e\u0435\u043d\u043d\u044b\u0439. \u041f\u043e\u0432\u0442\u043e\u0440\u043d\u044b\u0439 \u0437\u0430\u043f\u0443\u0441\u043a \u043e\u0442\u043a\u043b\u044e\u0447\u0451\u043d, \u0447\u0442\u043e\u0431\u044b \u043d\u0435 \u0437\u0430\u0442\u0435\u0440\u0435\u0442\u044c \u0433\u043e\u0440\u043e\u0434.");
            this.activeLevel = null;
            this.activePlayer = null;
            return;
        }
        this.queue.clear();
        this.placed = 0;
        this.removed = 0;
        this.clearing = true;
        this.cx = -60;
        this.cz = -60;
        this.cy = this.oy;
        this.locations.set(marker + ".active", (Object)true);
        this.locations.set(marker + ".originX", (Object)this.ox);
        this.locations.set(marker + ".originY", (Object)this.oy);
        this.locations.set(marker + ".originZ", (Object)this.oz);
        this.locations.save();
        p.sendMessage("\u00a76[\u0410\u0440\u0434\u0435\u043d] \u00a7e\u042d\u0442\u0430\u043f 1/2: \u043f\u043e\u0441\u0442\u0435\u043f\u0435\u043d\u043d\u043e \u043e\u0447\u0438\u0449\u0430\u044e \u043a\u0440\u0443\u0433\u043b\u0443\u044e \u043f\u043b\u043e\u0449\u0430\u0434\u043a\u0443 \u0440\u0430\u0434\u0438\u0443\u0441\u043e\u043c 60 \u0431\u043b\u043e\u043a\u043e\u0432.");
        p.sendMessage("\u00a7c\u0412\u043d\u0438\u043c\u0430\u043d\u0438\u0435: \u0442\u0435\u0440\u0440\u0438\u0442\u043e\u0440\u0438\u044f \u0432\u043d\u0443\u0442\u0440\u0438 \u043a\u0440\u0443\u0433\u0430 \u0431\u0443\u0434\u0435\u0442 \u043e\u0447\u0438\u0449\u0435\u043d\u0430 \u043e\u0442 \u0434\u0435\u0440\u0435\u0432\u044c\u0435\u0432, \u0433\u043e\u0440, \u0432\u043e\u0434\u044b \u0438 \u043f\u043e\u0441\u0442\u0440\u043e\u0435\u043a!");
        this.taskId = this.getServer().getScheduler().scheduleRepeatingTask((Plugin)this, () -> this.generationTick(marker), 1).getTaskId();
    }

    private void generationTick(String marker) {
        if (this.activeLevel == null) {
            this.stopGeneration();
            return;
        }
        if (this.clearing) {
            int budget = 1200;
            while (budget-- > 0) {
                int dx = this.cx;
                int dz = this.cz;
                if (dx * dx + dz * dz <= 3600) {
                    int wx = this.ox + dx;
                    int wz = this.oz + dz;
                    if (this.cy <= 127) {
                        if (this.activeLevel.getBlockIdAt(wx, this.cy, wz) != 0) {
                            this.activeLevel.setBlockAt(wx, this.cy, wz, 0);
                            ++this.removed;
                        }
                        ++this.cy;
                        continue;
                    }
                    this.queue.add(new BlockChange(wx, this.oy - 1, wz, 1));
                }
                this.cy = this.oy;
                ++this.cz;
                if (this.cz > 60) {
                    this.cz = -60;
                    ++this.cx;
                }
                if (this.cx <= 60) continue;
                this.clearing = false;
                this.queueArden(marker);
                if (this.activePlayer == null) break;
                this.activePlayer.sendMessage("\u00a7a[\u0410\u0440\u0434\u0435\u043d] \u041f\u043b\u043e\u0449\u0430\u0434\u043a\u0430 \u043e\u0447\u0438\u0449\u0435\u043d\u0430. \u00a7e\u041d\u0430\u0447\u0438\u043d\u0430\u044e \u043f\u043e\u0441\u0442\u0435\u043f\u0435\u043d\u043d\u043e\u0435 \u0441\u0442\u0440\u043e\u0438\u0442\u0435\u043b\u044c\u0441\u0442\u0432\u043e \u0433\u043e\u0440\u043e\u0434\u0430.");
                break;
            }
            if (this.activePlayer != null && this.removed > 0 && this.removed % 50000 < 1200) {
                this.activePlayer.sendMessage("\u00a7e[\u0410\u0440\u0434\u0435\u043d] \u0423\u0434\u0430\u043b\u0435\u043d\u043e \u0431\u043b\u043e\u043a\u043e\u0432: \u00a7f" + this.removed);
            }
            return;
        }
        int budget = 400;
        while (budget-- > 0 && !this.queue.isEmpty()) {
            BlockChange c = this.queue.poll();
            this.activeLevel.setBlockAt(c.x, c.y, c.z, c.id);
            ++this.placed;
        }
        if (this.queue.isEmpty()) {
            this.locations.set(marker + ".complete", (Object)true);
            this.locations.set(marker + ".active", (Object)false);
            this.putPoint("spawn", this.activeLevel, this.ox, this.oy + 1, this.oz, 0.0f, 0.0f);
            this.putPoint("castle", this.activeLevel, this.ox - 30, this.oy + 1, this.oz - 29, 0.0f, 0.0f);
            this.putPoint("market", this.activeLevel, this.ox + 23, this.oy + 1, this.oz - 29, 0.0f, 0.0f);
            this.putPoint("arena", this.activeLevel, this.ox, this.oy + 1, this.oz + 43, 0.0f, 0.0f);
            this.putPoint("sanctuary", this.activeLevel, this.ox - 34, this.oy + 1, this.oz + 25, 0.0f, 0.0f);
            this.locations.save();
            if (this.activePlayer != null) {
                this.activePlayer.sendMessage("\u00a7a[\u0410\u0440\u0434\u0435\u043d] \u0413\u043e\u0440\u043e\u0434 \u043f\u043e\u0441\u0442\u0440\u043e\u0435\u043d! \u0423\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u043e \u0431\u043b\u043e\u043a\u043e\u0432: \u00a7f" + this.placed);
            }
            this.stopGeneration();
        } else if (this.activePlayer != null && this.placed > 0 && this.placed % 10000 < 400) {
            this.activePlayer.sendMessage("\u00a76[\u0410\u0440\u0434\u0435\u043d] \u00a7e\u041f\u043e\u0441\u0442\u0430\u0432\u043b\u0435\u043d\u043e: \u00a7f" + this.placed + " \u00a77| \u0432 \u043e\u0447\u0435\u0440\u0435\u0434\u0438: \u00a7f" + this.queue.size());
        }
    }

    private void queueArden(String marker) {
        Level w = this.activeLevel;
        for (int x = -58; x <= 58; ++x) {
            for (int z = -58; z <= 58; ++z) {
                if (x * x + z * z > 3364) continue;
                this.b(w, this.ox + x, this.oy - 1, this.oz + z, 1);
                if (Math.abs(x) <= 3 || Math.abs(z) <= 3) {
                    this.b(w, this.ox + x, this.oy, this.oz + z, 4);
                    continue;
                }
                if (Math.abs(x) >= 54 || Math.abs(z) >= 54) continue;
                this.b(w, this.ox + x, this.oy, this.oz + z, 2);
            }
        }
        this.plaza(w, this.ox, this.oy, this.oz);
        this.castle(w, this.ox - 30, this.oy, this.oz - 29);
        this.marketHouse(w, this.ox + 23, this.oy, this.oz - 29, 15, 13);
        this.marketHouse(w, this.ox + 39, this.oy, this.oz - 13, 13, 15);
        this.marketHouse(w, this.ox + 23, this.oy, this.oz + 5, 15, 13);
        this.sanctuary(w, this.ox - 34, this.oy, this.oz + 25);
        this.guild(w, this.ox + 31, this.oy, this.oz + 28);
        this.arena(w, this.ox, this.oy, this.oz + 43);
        this.perimeter(w, this.ox, this.oy, this.oz);
        this.avenueTrees(w, this.ox, this.oy, this.oz);
        this.locations.set(marker + ".queuedBlocks", (Object)this.queue.size());
        this.locations.save();
    }

    private void stopGeneration() {
        if (this.taskId != -1) {
            this.getServer().getScheduler().cancelTask(this.taskId);
        }
        this.taskId = -1;
        this.activeLevel = null;
        this.activePlayer = null;
        this.clearing = false;
        this.queue.clear();
    }

    private void putPoint(String name, Level w, double x, double y, double z, float yaw, float pitch) {
        String q = "locations." + name;
        this.locations.set(q + ".world", (Object)w.getFolderName());
        this.locations.set(q + ".x", (Object)x);
        this.locations.set(q + ".y", (Object)y);
        this.locations.set(q + ".z", (Object)z);
        this.locations.set(q + ".yaw", (Object)Float.valueOf(yaw));
        this.locations.set(q + ".pitch", (Object)Float.valueOf(pitch));
    }

    private void b(Level w, int x, int y, int z, int id) {
        this.queue.add(new BlockChange(x, y, z, id));
    }

    private void fill(Level w, int x1, int y1, int z1, int x2, int y2, int z2, int id) {
        for (int x = x1; x <= x2; ++x) {
            for (int y = y1; y <= y2; ++y) {
                for (int z = z1; z <= z2; ++z) {
                    this.b(w, x, y, z, id);
                }
            }
        }
    }

    private void ring(Level w, int cx, int y, int cz, int r, int id) {
        for (int x = -r; x <= r; ++x) {
            for (int z = -r; z <= r; ++z) {
                if (Math.abs(x) != r && Math.abs(z) != r) continue;
                this.b(w, cx + x, y, cz + z, id);
            }
        }
    }

    private void lamp(Level w, int x, int y, int z) {
        this.fill(w, x, y, z, x, y + 3, z, 98);
        this.b(w, x, y + 4, z, 89);
        this.b(w, x, y + 5, z, 50);
    }

    private void plaza(Level w, int x, int y, int z) {
        this.fill(w, x - 13, y, z - 13, x + 13, y, z + 13, 98);
        this.ring(w, x, y + 1, z, 12, 155);
        this.ring(w, x, y + 1, z, 9, 168);
        this.ring(w, x, y + 1, z, 6, 155);
        this.fill(w, x - 4, y + 1, z - 4, x + 4, y + 1, z + 4, 169);
        this.fill(w, x - 3, y + 2, z - 3, x + 3, y + 2, z + 3, 9);
        this.fill(w, x - 1, y + 3, z - 1, x + 1, y + 7, z + 1, 155);
        this.fill(w, x - 2, y + 7, z - 2, x + 2, y + 9, z + 2, 168);
        this.b(w, x, y + 10, z, 89);
        for (int[] d : new int[][]{{-10, -10}, {10, -10}, {-10, 10}, {10, 10}}) {
            this.lamp(w, x + d[0], y + 1, z + d[1]);
        }
        for (int a = -2; a <= 2; ++a) {
            this.b(w, x + a, y + 2, z - 3, 20);
            this.b(w, x + a, y + 2, z + 3, 20);
        }
    }

    private void shell(Level w, int x, int y, int z, int sx, int sz, int wall, int roof) {
        int xx;
        this.fill(w, x, y, z, x + sx - 1, y + 5, z + sz - 1, wall);
        this.fill(w, x + 1, y + 1, z + 1, x + sx - 2, y + 4, z + sz - 2, 0);
        this.fill(w, x + 1, y, z + 1, x + sx - 2, y, z + sz - 2, 5);
        for (xx = x + 2; xx < x + sx - 2; xx += 4) {
            this.b(w, xx, y + 2, z, 20);
            this.b(w, xx, y + 2, z + sz - 1, 20);
        }
        for (int zz = z + 2; zz < z + sz - 2; zz += 4) {
            this.b(w, x, y + 2, zz, 20);
            this.b(w, x + sx - 1, y + 2, zz, 20);
        }
        for (int layer = 0; layer < 3; ++layer) {
            int inset = layer;
            this.fill(w, x + inset, y + 6 + layer, z + inset, x + sx - 1 - inset, y + 6 + layer, z + sz - 1 - inset, roof);
        }
        this.fill(w, x + sx / 2 - 1, y + 9, z + sz / 2 - 1, x + sx / 2 + 1, y + 11, z + sz / 2 + 1, wall);
        this.b(w, x + sx / 2, y + 12, z + sz / 2, 89);
        this.fill(w, x + sx / 2 - 1, y + 1, z - 2, x + sx / 2 + 1, y + 3, z - 1, 98);
        this.fill(w, x + sx / 2, y + 1, z, x + sx / 2, y + 2, z, 0);
        for (xx = x + 2; xx < x + sx - 2; xx += 5) {
            this.lamp(w, xx, y, z - 2);
        }
    }

    private void castle(Level w, int x, int y, int z) {
        this.shell(w, x, y, z, 27, 23, 98, 98);
        for (int[] c : new int[][]{{0, 0}, {23, 0}, {0, 19}, {23, 19}}) {
            this.fill(w, x + c[0], y + 1, z + c[1], x + c[0] + 3, y + 17, z + c[1] + 3, 98);
            this.fill(w, x + c[0] + 1, y + 3, z + c[1] + 1, x + c[0] + 2, y + 15, z + c[1] + 2, 0);
            this.fill(w, x + c[0] - 1, y + 18, z + c[1] - 1, x + c[0] + 4, y + 19, z + c[1] + 4, 155);
            this.b(w, x + c[0] + 1, y + 20, z + c[1] + 1, 89);
        }
        this.fill(w, x + 10, y + 1, z + 9, x + 16, y + 4, z + 13, 155);
        this.fill(w, x + 11, y + 2, z + 10, x + 15, y + 3, z + 12, 0);
        for (int xx = x + 4; xx < x + 23; xx += 3) {
            this.b(w, xx, y + 8, z + 11, 50);
        }
        this.fill(w, x + 5, y + 1, z + 5, x + 9, y + 1, z + 8, 2);
        this.fill(w, x + 17, y + 1, z + 5, x + 21, y + 1, z + 8, 2);
        for (int i = 1; i <= 8; ++i) {
            this.fill(w, x + 12 - i, y + i, z - 2 - i, x + 14 + i, y + i, z - 1 - i, 98);
        }
    }

    private void marketHouse(Level w, int x, int y, int z, int sx, int sz) {
        this.shell(w, x, y, z, sx, sz, 45, 35);
        this.fill(w, x + 2, y + 1, z + 1, x + sx - 3, y + 1, z + 2, 5);
        for (int xx = x + 2; xx < x + sx - 2; xx += 3) {
            this.b(w, xx, y + 3, z - 1, 35);
            this.b(w, xx + 1, y + 3, z - 1, 35);
            this.b(w, xx, y + 4, z - 1, 5);
        }
        this.fill(w, x + 3, y + 2, z + sz - 3, x + sx - 4, y + 3, z + sz - 3, 47);
    }

    private void sanctuary(Level w, int x, int y, int z) {
        this.shell(w, x, y, z, 25, 19, 17, 18);
        for (int n = 0; n < 2; ++n) {
            int px = x + 3 + n * 11;
            this.fill(w, px, y + 1, z + 3, px + 8, y + 1, z + 14, 2);
            this.fill(w, px, y + 2, z + 3, px + 8, y + 3, z + 3, 85);
            this.fill(w, px, y + 2, z + 14, px + 8, y + 3, z + 14, 85);
            this.fill(w, px, y + 2, z + 3, px, y + 3, z + 14, 85);
            this.fill(w, px + 8, y + 2, z + 3, px + 8, y + 3, z + 14, 85);
            this.fill(w, px + 3, y + 2, z + 8, px + 5, y + 2, z + 10, 9);
            for (int i = 0; i < 3; ++i) {
                this.b(w, px + 2 + i * 2, y + 2, z + 5, 18);
            }
        }
    }

    private void guild(Level w, int x, int y, int z) {
        int h;
        this.shell(w, x, y, z, 19, 19, 98, 155);
        this.fill(w, x + 6, y + 1, z + 6, x + 12, y + 20, z + 12, 98);
        this.fill(w, x + 7, y + 2, z + 7, x + 11, y + 18, z + 11, 0);
        for (h = 4; h < 18; h += 4) {
            this.fill(w, x + 7, y + h, z + 7, x + 11, y + h, z + 11, 5);
            this.b(w, x + 9, y + h + 1, z + 9, 89);
        }
        for (h = 3; h < 18; h += 3) {
            this.b(w, x + 6, y + h, z + 9, 20);
            this.b(w, x + 12, y + h, z + 9, 20);
        }
        this.fill(w, x + 5, y + 21, z + 5, x + 13, y + 21, z + 13, 155);
        this.b(w, x + 9, y + 22, z + 9, 89);
    }

    private void arena(Level w, int x, int y, int z) {
        int r;
        int cx = x;
        int cz = z;
        for (r = 17; r >= 12; --r) {
            this.ring(w, cx, y + 1, cz, r, 98);
        }
        this.fill(w, cx - 11, y, cz - 11, cx + 11, y, cz + 11, 12);
        for (r = 12; r <= 16; ++r) {
            this.ring(w, cx, y + 2, cz, r, 98);
            this.ring(w, cx, y + 3, cz, r, 155);
        }
        for (int[] d : new int[][]{{-16, -16}, {16, -16}, {-16, 16}, {16, 16}}) {
            this.fill(w, cx + d[0] - 1, y + 1, cz + d[1] - 1, cx + d[0] + 1, y + 9, cz + d[1] + 1, 98);
            this.fill(w, cx + d[0] - 2, y + 10, cz + d[1] - 2, cx + d[0] + 2, y + 10, cz + d[1] + 2, 155);
            this.b(w, cx + d[0], y + 11, cz + d[1], 89);
        }
        for (int i = -8; i <= 8; i += 4) {
            this.lamp(w, cx + i, y + 1, cz - 14);
            this.lamp(w, cx + i, y + 1, cz + 14);
        }
        this.fill(w, cx - 3, y + 1, cz - 3, cx + 3, y + 1, cz + 3, 4);
        this.b(w, cx, y + 2, cz, 169);
    }

    private void perimeter(Level w, int x, int y, int z) {
        for (int i = -54; i <= 54; ++i) {
            for (int h = 1; h <= 5; ++h) {
                this.b(w, x + i, y + h, z - 54, 98);
                this.b(w, x + i, y + h, z + 54, 98);
                this.b(w, x - 54, y + h, z + i, 98);
                this.b(w, x + 54, y + h, z + i, 98);
            }
            if (i % 4 != 0) continue;
            this.b(w, x + i, y + 6, z - 54, 155);
            this.b(w, x + i, y + 6, z + 54, 155);
            this.b(w, x - 54, y + 6, z + i, 155);
            this.b(w, x + 54, y + 6, z + i, 155);
        }
        for (int[] g : new int[][]{{0, -54}, {0, 54}, {-54, 0}, {54, 0}}) {
            int gx = x + g[0];
            int gz = z + g[1];
            this.fill(w, gx - 4, y + 1, gz - 1, gx + 4, y + 5, gz + 1, 0);
            for (int side : new int[]{-6, 6}) {
                this.fill(w, gx + side - 1, y + 1, gz - 2, gx + side + 1, y + 12, gz + 2, 98);
                this.fill(w, gx + side - 2, y + 13, gz - 3, gx + side + 2, y + 13, gz + 3, 155);
                this.b(w, gx + side, y + 14, gz, 89);
            }
        }
    }

    private void avenueTrees(Level w, int x, int y, int z) {
        for (int t = -44; t <= 44; t += 11) {
            for (int[] side : new int[][]{{-7, 0}, {7, 0}, {0, -7}, {0, 7}}) {
                int tx = x + side[0] + (side[1] == 0 ? t : 0);
                int tz = z + side[1] + (side[0] == 0 ? t : 0);
                this.fill(w, tx, y + 1, tz, tx, y + 4, tz, 17);
                this.fill(w, tx - 2, y + 4, tz - 2, tx + 2, y + 6, tz + 2, 18);
                this.fill(w, tx - 1, y + 7, tz - 1, tx + 1, y + 7, tz + 1, 18);
            }
        }
    }

    private void help(CommandSender s) {
        s.sendMessage("\u00a76NEXORA MapBuilder");
        s.sendMessage("\u00a7e/nexora setspawn \u00a77\u2014 \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c \u0441\u043f\u0430\u0432\u043d");
        s.sendMessage("\u00a7e/nexora setloc <\u0438\u043c\u044f> \u00a77\u2014 \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c \u0442\u043e\u0447\u043a\u0443");
        s.sendMessage("\u00a7e/nexora locations \u00a77\u2014 \u0441\u043f\u0438\u0441\u043e\u043a \u0442\u043e\u0447\u0435\u043a");
        s.sendMessage("\u00a7e/nexora tp <\u0438\u043c\u044f> \u00a77\u2014 \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442");
        s.sendMessage("\u00a7e/nexora build arden \u00a77\u2014 \u043e\u0447\u0438\u0441\u0442\u0438\u0442\u044c \u043c\u0435\u0441\u0442\u043e \u0438 \u043f\u043e\u0441\u0442\u0435\u043f\u0435\u043d\u043d\u043e \u043f\u043e\u0441\u0442\u0440\u043e\u0438\u0442\u044c \u0410\u0440\u0434\u0435\u043d");
    }

    private static final class BlockChange {
        final int x;
        final int y;
        final int z;
        final int id;

        BlockChange(int x, int y, int z, int id) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.id = id;
        }
    }
}

