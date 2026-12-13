/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.Position
 *  cn.nukkit.level.generator.Generator
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 */
package ru.nexora.worldgen;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import cn.nukkit.level.generator.Generator;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import ru.nexora.worldgen.NexoraGenerator;

public final class NexoraWorldGenPlugin
extends PluginBase {
    private static final String PREFIX = "\u00a76\u2726 NEXORA \u00a78\u00bb ";
    private static final String PERMISSION = "nexora.worldgen.create";
    private static final String NAME_PATTERN = "[A-Za-z0-9_\\-]{1,32}";
    private static final Set<Integer> UNSAFE_TOP = Set.of(8, 9, 10, 11, 17, 18, 51, 79, 81, 111, 161, 162);
    private static final int STEP_TICKS = 5;
    private static final int CHUNK_TIMEOUT_STEPS = 80;
    private static final int MAX_CANDIDATES = 60;
    private static final int SEARCH_RADIUS_CHUNKS = 14;

    public void onEnable() {
        if (!Generator.addGenerator(NexoraGenerator.class, (String)"nexora", (int)1)) {
            this.getLogger().warning("Generator name 'nexora' is already registered; keeping the existing registration.");
        }
        this.getLogger().info("NEXORA Realistic WorldGen enabled. Generator: nexora");
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("worldgen")) {
            return false;
        }
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("create")) {
            this.create(sender, args);
        } else if (args.length >= 2 && args[0].equalsIgnoreCase("tp")) {
            this.teleport(sender, args[1].trim());
        } else {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/worldgen create <\u0438\u043c\u044f> [seed] \u00a77\u2014 \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043c\u0438\u0440");
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/worldgen tp <\u0438\u043c\u044f> \u00a77\u2014 \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u0438\u0440\u043e\u0432\u0430\u0442\u044c\u0441\u044f \u0432 \u043c\u0438\u0440");
        }
        return true;
    }

    private void create(CommandSender sender, String[] args) {
        boolean created;
        Level level;
        String worldName = args[1].trim();
        if (!worldName.matches(NAME_PATTERN)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u043c\u044f \u043c\u0438\u0440\u0430: \u0442\u043e\u043b\u044c\u043a\u043e \u0430\u043d\u0433\u043b\u0438\u0439\u0441\u043a\u0438\u0435 \u0431\u0443\u043a\u0432\u044b, \u0446\u0438\u0444\u0440\u044b, _ \u0438 - (\u0434\u043e 32 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432).");
            return;
        }
        if (this.getServer().isLevelGenerated(worldName)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041c\u0438\u0440 \u0441 \u0442\u0430\u043a\u0438\u043c \u0438\u043c\u0435\u043d\u0435\u043c \u0443\u0436\u0435 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u0435\u0442. \u0417\u0430\u0439\u0442\u0438: \u00a7e/worldgen tp " + worldName);
            return;
        }
        long seed = System.currentTimeMillis();
        if (args.length >= 3) {
            try {
                seed = Long.parseLong(args[2]);
            }
            catch (NumberFormatException exception) {
                sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7cSeed \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0446\u0435\u043b\u044b\u043c \u0447\u0438\u0441\u043b\u043e\u043c.");
                return;
            }
        }
        Level level2 = level = (created = this.getServer().generateLevel(worldName, seed, Generator.getGenerator((String)"nexora"), new HashMap())) ? this.getServer().getLevelByName(worldName) : null;
        if (level == null) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043c\u0438\u0440. \u041f\u043e\u0434\u0440\u043e\u0431\u043d\u043e\u0441\u0442\u0438 \u0432 \u043a\u043e\u043d\u0441\u043e\u043b\u0438 \u0441\u0435\u0440\u0432\u0435\u0440\u0430.");
            return;
        }
        this.getLogger().info("Created NEXORA world '" + worldName + "' with seed " + seed);
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041c\u0438\u0440 \u0441\u043e\u0437\u0434\u0430\u043d: \u00a7f" + worldName + " \u00a77(seed " + seed + ")\u00a7a. \u0413\u043e\u0442\u043e\u0432\u043b\u044e \u0442\u043e\u0447\u043a\u0443 \u0432\u0445\u043e\u0434\u0430...");
        this.findSpawn(level, spawn -> {
            level.setSpawnLocation(new Vector3(spawn.x, spawn.y, spawn.z));
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041c\u0438\u0440 \u0433\u043e\u0442\u043e\u0432. \u0417\u0430\u0439\u0442\u0438: \u00a7e/worldgen tp " + worldName);
        }, problem -> sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c" + problem));
    }

    private void teleport(CommandSender sender, String worldName) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
            return;
        }
        Player player = (Player)sender;
        if (!worldName.matches(NAME_PATTERN)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0432\u0435\u0440\u043d\u043e\u0435 \u0438\u043c\u044f \u043c\u0438\u0440\u0430.");
            return;
        }
        if (!this.getServer().isLevelGenerated(worldName)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041c\u0438\u0440\u0430 '" + worldName + "' \u043d\u0435 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u0435\u0442. \u0421\u043e\u0437\u0434\u0430\u0442\u044c: \u00a7e/worldgen create " + worldName);
            return;
        }
        if (!this.getServer().isLevelLoaded(worldName) && !this.getServer().loadLevel(worldName)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0437\u0430\u0433\u0440\u0443\u0437\u0438\u0442\u044c \u043c\u0438\u0440 '" + worldName + "'. \u0421\u043c\u043e\u0442\u0440\u0438 \u043a\u043e\u043d\u0441\u043e\u043b\u044c \u0441\u0435\u0440\u0432\u0435\u0440\u0430.");
            return;
        }
        Level level = this.getServer().getLevelByName(worldName);
        if (level == null) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041c\u0438\u0440 '" + worldName + "' \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u0435\u043d.");
            return;
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0418\u0449\u0443 \u0431\u0435\u0437\u043e\u043f\u0430\u0441\u043d\u043e\u0435 \u043c\u0435\u0441\u0442\u043e \u0432 \u043c\u0438\u0440\u0435 \u00a7f" + worldName + "\u00a77...");
        this.findSpawn(level, spawn -> {
            if (!player.isOnline()) {
                return;
            }
            if (level.getSpawnLocation().getY() >= 255.0) {
                level.setSpawnLocation(new Vector3(spawn.x, spawn.y, spawn.z));
            }
            if (player.teleport(spawn)) {
                player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442 \u0432 \u043c\u0438\u0440: \u00a7f" + worldName);
            } else {
                player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442 \u043e\u0442\u043c\u0435\u043d\u0451\u043d (\u0435\u0433\u043e \u043c\u043e\u0433 \u0437\u0430\u0431\u043b\u043e\u043a\u0438\u0440\u043e\u0432\u0430\u0442\u044c \u0434\u0440\u0443\u0433\u043e\u0439 \u043f\u043b\u0430\u0433\u0438\u043d). \u0421\u043c\u043e\u0442\u0440\u0438 \u043a\u043e\u043d\u0441\u043e\u043b\u044c.");
                this.getLogger().warning("Teleport of " + player.getName() + " to '" + worldName + "' was refused by the server or a plugin.");
            }
        }, problem -> {
            if (player.isOnline()) {
                player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c" + problem);
            }
        });
    }

    private void findSpawn(Level level, Consumer<Position> found, Consumer<String> failed) {
        ArrayList<int[]> candidates = new ArrayList<int[]>();
        for (int cx = -14; cx <= 14; cx += 2) {
            for (int cz = -14; cz <= 14; cz += 2) {
                candidates.add(new int[]{cx, cz});
            }
        }
        candidates.sort(Comparator.comparingInt(c -> c[0] * c[0] + c[1] * c[1]));
        if (candidates.size() > 60) {
            candidates = new ArrayList(candidates.subList(0, 60));
        }
        new SpawnSearch(level, candidates, found, failed).step();
    }

    private final class SpawnSearch {
        private final Level level;
        private final List<int[]> candidates;
        private final Consumer<Position> found;
        private final Consumer<String> failed;
        private int index;
        private int waited;
        private Position firstSurface;

        SpawnSearch(Level level, List<int[]> candidates, Consumer<Position> found, Consumer<String> failed) {
            this.level = level;
            this.candidates = candidates;
            this.found = found;
            this.failed = failed;
        }

        void step() {
            try {
                if (!NexoraWorldGenPlugin.this.getServer().isLevelLoaded(this.level.getFolderName())) {
                    this.failed.accept("\u041c\u0438\u0440 \u0431\u044b\u043b \u0432\u044b\u0433\u0440\u0443\u0436\u0435\u043d, \u043f\u043e\u043a\u0430 \u0433\u043e\u0442\u043e\u0432\u0438\u043b\u0430\u0441\u044c \u0442\u043e\u0447\u043a\u0430 \u0432\u0445\u043e\u0434\u0430.");
                    return;
                }
                if (this.index >= this.candidates.size()) {
                    this.finishWithoutLand();
                    return;
                }
                int[] chunk = this.candidates.get(this.index);
                if (!this.level.populateChunk(chunk[0], chunk[1], true)) {
                    if (++this.waited > 80) {
                        NexoraWorldGenPlugin.this.getLogger().error("Chunk " + chunk[0] + "," + chunk[1] + " of '" + this.level.getFolderName() + "' did not generate in time. Check the console for generator errors above.");
                        this.failed.accept("\u0427\u0430\u043d\u043a\u0438 \u043c\u0438\u0440\u0430 \u043d\u0435 \u0441\u0433\u0435\u043d\u0435\u0440\u0438\u0440\u043e\u0432\u0430\u043b\u0438\u0441\u044c \u0432\u043e\u0432\u0440\u0435\u043c\u044f. \u0421\u043c\u043e\u0442\u0440\u0438 \u043e\u0448\u0438\u0431\u043a\u0438 \u0433\u0435\u043d\u0435\u0440\u0430\u0442\u043e\u0440\u0430 \u0432 \u043a\u043e\u043d\u0441\u043e\u043b\u0438 \u0441\u0435\u0440\u0432\u0435\u0440\u0430.");
                        return;
                    }
                    NexoraWorldGenPlugin.this.getServer().getScheduler().scheduleDelayedTask((Plugin)NexoraWorldGenPlugin.this, this::step, 5);
                    return;
                }
                this.waited = 0;
                ++this.index;
                Position top = this.surfaceAt(chunk[0] * 16 + 8, chunk[1] * 16 + 8);
                if (top != null) {
                    if (this.firstSurface == null) {
                        this.firstSurface = top;
                    }
                    if (this.isDry(chunk[0] * 16 + 8, top, chunk[1] * 16 + 8)) {
                        this.found.accept(top);
                        return;
                    }
                }
                NexoraWorldGenPlugin.this.getServer().getScheduler().scheduleDelayedTask((Plugin)NexoraWorldGenPlugin.this, this::step, 1);
            }
            catch (RuntimeException exception) {
                NexoraWorldGenPlugin.this.getLogger().error("Spawn search failed in '" + this.level.getFolderName() + "'", (Throwable)exception);
                this.failed.accept("\u041e\u0448\u0438\u0431\u043a\u0430 \u043f\u0440\u0438 \u043f\u043e\u0438\u0441\u043a\u0435 \u0442\u043e\u0447\u043a\u0438 \u0432\u0445\u043e\u0434\u0430: " + exception.getMessage());
            }
        }

        private void finishWithoutLand() {
            if (this.firstSurface != null) {
                NexoraWorldGenPlugin.this.getLogger().warning("No dry land found near 0,0 in '" + this.level.getFolderName() + "'; using the centre.");
                this.found.accept(this.firstSurface);
            } else {
                this.failed.accept("\u041d\u0435 \u043d\u0430\u0448\u0451\u043b \u043f\u043e\u0432\u0435\u0440\u0445\u043d\u043e\u0441\u0442\u044c \u0432 \u043c\u0438\u0440\u0435 \u2014 \u0433\u0435\u043d\u0435\u0440\u0430\u0442\u043e\u0440 \u0432\u0435\u0440\u043d\u0443\u043b \u043f\u0443\u0441\u0442\u044b\u0435 \u0447\u0430\u043d\u043a\u0438. \u0421\u043c\u043e\u0442\u0440\u0438 \u043a\u043e\u043d\u0441\u043e\u043b\u044c.");
            }
        }

        private Position surfaceAt(int x, int z) {
            int min = this.level.getMinBlockY();
            for (int y = this.level.getMaxBlockY(); y > min; --y) {
                if (this.level.getBlockIdAt(x, y, z) == 0) continue;
                return new Position((double)x + 0.5, (double)y + 1.0, (double)z + 0.5, this.level);
            }
            return null;
        }

        private boolean isDry(int x, Position spawn, int z) {
            int groundId = this.level.getBlockIdAt(x, (int)spawn.y - 1, z);
            return !UNSAFE_TOP.contains(groundId);
        }
    }
}

