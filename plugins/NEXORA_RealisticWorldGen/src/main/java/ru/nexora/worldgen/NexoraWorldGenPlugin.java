package ru.nexora.worldgen;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.level.Level;
import cn.nukkit.level.GameRule;
import cn.nukkit.level.Position;
import cn.nukkit.level.generator.Generator;
import cn.nukkit.plugin.PluginBase;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;

public final class NexoraWorldGenPlugin extends PluginBase {

    @Override
    public void onEnable() {
        StructureBlueprintRegistry.load(this);
        getServer().getPluginManager().registerEvents(new StructureLootListener(), this);
        registerLocateCommand();
        registerCoordCommand();
        if (!Generator.addGenerator(NexoraGenerator.class, "nexora", Generator.TYPE_INFINITE)) {
            getLogger().warning("Generator name 'nexora' is already registered; keeping the existing registration.");
        }
        getServer().getCommandMap().register("nexora", new Command("worldgen", "Manage NEXORA worlds", "/worldgen create <name> [seed] | /worldgen tp <name> | /worldgen delete <name> confirm") {
            {
                setPermission("nexora.worldgen.create");
            }

            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                if (!sender.hasPermission("nexora.worldgen.create")) {
                    sender.sendMessage("§cYou do not have permission.");
                    return true;
                }

                if (args.length >= 2 && args[0].equalsIgnoreCase("delete")) {
                    String worldName = args[1].trim();
                    if (!worldName.matches("[A-Za-z0-9_-]{1,32}")) {
                        sender.sendMessage("§cInvalid world name.");
                        return true;
                    }
                    if (args.length < 3 || !args[2].equalsIgnoreCase("confirm")) {
                        sender.sendMessage("§eThis permanently deletes world §f" + worldName + "§e.");
                        sender.sendMessage("§eRepeat the command to confirm: §f/worldgen delete " + worldName + " confirm");
                        return true;
                    }
                    deleteWorld(sender, worldName);
                    return true;
                }

                if (args.length >= 2 && args[0].equalsIgnoreCase("tp")) {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage("§cThis command can only be used in-game.");
                        return true;
                    }

                    String worldName = args[1].trim();
                    if (!worldName.matches("[A-Za-z0-9_\\-]{1,32}")) {
                        sender.sendMessage("§cInvalid world name.");
                        return true;
                    }
                    if (!getServer().isLevelGenerated(worldName)) {
                        sender.sendMessage("§cWorld '" + worldName + "' does not exist.");
                        return true;
                    }
                    if (!getServer().isLevelLoaded(worldName) && !getServer().loadLevel(worldName)) {
                        sender.sendMessage("§cCould not load world '" + worldName + "'. Check the console.");
                        return true;
                    }

                    Level target = getServer().getLevelByName(worldName);
                    if (target == null) {
                        sender.sendMessage("§cWorld '" + worldName + "' is unavailable.");
                        return true;
                    }

                    player.teleport(target.getSafeSpawn());
                    sender.sendMessage("§aTeleported to NEXORA world: §f" + worldName);
                    return true;
                }

                if (args.length < 2 || !args[0].equalsIgnoreCase("create")) {
                    sender.sendMessage("§eUsage: /worldgen create <name> [seed]");
                    sender.sendMessage("§eUsage: /worldgen tp <name>");
                    sender.sendMessage("§eUsage: /worldgen delete <name> confirm");
                    return true;
                }

                String worldName = args[1].trim();
                if (!worldName.matches("[A-Za-z0-9_\\-]{1,32}")) {
                    sender.sendMessage("§cWorld name may contain only English letters, numbers, _ and - (max 32).");
                    return true;
                }
                if (getServer().isLevelGenerated(worldName)) {
                    sender.sendMessage("§cA world with this name already exists.");
                    return true;
                }

                long seed = System.currentTimeMillis();
                if (args.length >= 3) {
                    try {
                        seed = Long.parseLong(args[2]);
                    } catch (NumberFormatException exception) {
                        sender.sendMessage("§cSeed must be a whole number.");
                        return true;
                    }
                }

                HashMap<String, Object> options = new HashMap<>();
                boolean created = getServer().generateLevel(worldName, seed, Generator.getGenerator("nexora"), options);
                if (created) {
                    sender.sendMessage("§aNEXORA world created: §f" + worldName + " §7(seed " + seed + ")");
                    getLogger().info("Created NEXORA world '" + worldName + "' with seed " + seed);
                } else {
                    sender.sendMessage("§cCould not create world. Check the server console.");
                }
                return true;
            }
        });
        getLogger().info("NEXORA Realistic WorldGen enabled. Generator: nexora");
    }

    private void registerCoordCommand() {
        getServer().getCommandMap().register("nexora", new Command("coord", "Show coordinates like Minecraft", "/coord") {
            @Override public boolean execute(CommandSender sender, String label, String[] args) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cЭта команда доступна только игроку в игре.");
                    return true;
                }
                // Use Bedrock's native coordinate HUD instead of printing coordinates to chat.
                // This is the same world gamerule used by vanilla Minecraft.
                player.getLevel().getGameRules().setGameRule(GameRule.SHOW_COORDINATES, true);
                return true;
            }
        });
    }

    private void registerLocateCommand() {
        cn.nukkit.command.CommandMap map = getServer().getCommandMap();
        Command previous = map.getCommand("locate");
        if (previous != null) map.unregister(previous);
        map.register("nexora", new Command("locate", "Locate NEXORA underground structures", "/locate <village|shrine|mine> or /locate tp <type>") {
            { setPermission("nexora.worldgen.locate"); }
            @Override public boolean execute(CommandSender sender, String label, String[] args) {
                boolean tp = args.length > 0 && args[0].equalsIgnoreCase("tp");
                int at = tp ? 1 : 0;
                if (args.length <= at) {
                    if (previous != null) return previous.execute(sender, label, args);
                    sender.sendMessage("§eИспользование: /locate <village|shrine|mine> или /locate tp <тип>"); return true;
                }
                int type = parseStructureType(args[at]);
                if (type == 0) { if (previous != null) return previous.execute(sender, label, args); sender.sendMessage("§cНеизвестная структура. Варианты: village, shrine, mine (деревня, святилище, шахта)."); return true; }
                if (!(sender instanceof Player player)) { sender.sendMessage("§cThis command can only be used in-game."); return true; }
                LocatedStructure found = findStructure(player.getLevel(), player.getFloorX() >> 4, player.getFloorZ() >> 4, type);
                if (found == null) { sender.sendMessage("§cРядом не найдено подходящей структуры. Попробуй искать дальше от спавна или исследуй новые территории."); return true; }
                int x = (found.chunkX << 4) + 8, z = (found.chunkZ << 4) + 8;
                String name = structureName(type);
                if (tp) {
                    // Place the player inside the chamber, not above its solid stone roof.
                    int localX = type == 1 ? 5 : (type == 2 ? 6 : 7);
                    int localZ = type == 1 ? 7 : 7;
                    double tx = (found.chunkX << 4) + localX + 0.5;
                    double tz = (found.chunkZ << 4) + localZ + 0.5;
                    double ty = found.y + (type == 1 ? 2.0 : 1.0);
                    player.teleport(new Position(tx, ty, tz, player.getLevel()));
                    sender.sendMessage("§aTeleported to §f" + name + " §aat §f"
                            + (int)tx + " " + (int)ty + " " + (int)tz);
                } else {
                    sender.sendMessage("§6" + name + "§e: §f" + x + " " + found.y + " " + z);
                    sender.sendMessage("§7Teleport: §f/locate tp " + args[at]);
                }
                return true;
            }
        });
    }
    private static int parseStructureType(String s) {
        if (s.equalsIgnoreCase("village") || s.equalsIgnoreCase("деревня") || s.equalsIgnoreCase("underground_village") || s.equalsIgnoreCase("nexora_village")) return 1;
        if (s.equalsIgnoreCase("shrine") || s.equalsIgnoreCase("святилище") || s.equalsIgnoreCase("храм") || s.equalsIgnoreCase("ancient_shrine") || s.equalsIgnoreCase("nexora_shrine")) return 2;
        if (s.equalsIgnoreCase("mine") || s.equalsIgnoreCase("шахта") || s.equalsIgnoreCase("шахту") || s.equalsIgnoreCase("abandoned_mine") || s.equalsIgnoreCase("nexora_mine")) return 3;
        return 0;
    }
    private static String structureName(int t) { return t == 1 ? "Underground Village" : t == 2 ? "Ancient Shrine" : "Abandoned Mine"; }
    private static LocatedStructure findStructure(Level level, int ox, int oz, int wanted) {
        long seed = level.getSeed();
        for (int radius = 0; radius <= 128; radius++) {
            LocatedStructure best = null; long bestDistance = Long.MAX_VALUE;
            for (int dz = -radius; dz <= radius; dz++) for (int dx = -radius; dx <= radius; dx++) {
                if (radius > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                int cx = ox + dx, cz = oz + dz; long hash = structureHash(cx, cz, seed);
                int roll = (int)((hash & Long.MAX_VALUE) % 240L); int type = roll == 0 ? 1 : (roll <= 2 ? 2 : (roll <= 7 ? 3 : 0));
                if (type != wanted) continue;
                int y = 22 + (int)((hash >>> 9) & 15L); long dist = (long)dx * dx + (long)dz * dz;
                if (dist >= bestDistance) continue;
                cn.nukkit.level.format.generic.BaseFullChunk chunk = level.getChunk(cx, cz, true);
                if (chunk == null || !hasMarker(chunk, type, y)) continue;
                best = new LocatedStructure(cx, cz, y); bestDistance = dist;
            }
            if (best != null) return best;
        }
        return null;
    }
    private static boolean hasMarker(cn.nukkit.level.format.generic.BaseFullChunk c, int t, int y) {
        // These markers match the actual blocks emitted by each structure builder.
        if (t == 1) return c.getBlockId(8,y+3,8)==89;
        if (t == 2) return c.getBlockId(8,y+3,8)==155 && c.getBlockId(8,y+2,8)==89;
        return c.getBlockId(8,y+1,8)==66 && c.getBlockId(7,y+1,9)==54;
    }
    private static long structureHash(int x, int z, long seed) {
        // Must exactly match NexoraGenerator.decorationHash(x, 0, z, seed ^ salt).
        long h = (seed ^ 0x6A09E667F3BCC909L)
                + x * 0x9E3779B97F4A7C15L
                + z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }
    private static final class LocatedStructure { final int chunkX, chunkZ, y; LocatedStructure(int x,int z,int y) { this.chunkX=x; this.chunkZ=z; this.y=y; } }

    private void deleteWorld(CommandSender sender, String worldName) {
        Level defaultLevel = getServer().getDefaultLevel();
        if (defaultLevel != null && defaultLevel.getFolderName().equalsIgnoreCase(worldName)) {
            sender.sendMessage("§cThe default world cannot be deleted while the server is running.");
            return;
        }

        Path worldsRoot = Paths.get(getServer().getDataPath(), "worlds").toAbsolutePath().normalize();
        Path worldPath = worldsRoot.resolve(worldName).normalize();
        if (!worldPath.getParent().equals(worldsRoot) || Files.isSymbolicLink(worldPath)
                || !Files.isDirectory(worldPath)) {
            sender.sendMessage("§cUnsafe or invalid world folder. Nothing was deleted.");
            return;
        }

        try {
            Path realRoot = worldsRoot.toRealPath();
            Path realWorld = worldPath.toRealPath();
            if (!realWorld.getParent().equals(realRoot)) {
                sender.sendMessage("§cWorld folder is outside the worlds directory. Nothing was deleted.");
                return;
            }

            Level loaded = getServer().getLevelByName(worldName);
            if (loaded != null) {
                if (defaultLevel == null) {
                    sender.sendMessage("§cDefault world is unavailable. Nothing was deleted.");
                    return;
                }

                // Nukkit refuses to unload a level while players are still inside it.
                // Move everyone to the default world's safe spawn before unloading.
                // Teleporting removes a player from the source level's player map.
                // Iterate over a snapshot to avoid ConcurrentModificationException.
                for (Player player : new ArrayList<>(loaded.getPlayers().values())) {
                    if (!player.teleport(defaultLevel.getSafeSpawn())) {
                        sender.sendMessage("§cCould not move all players out of the world. Nothing was deleted.");
                        return;
                    }
                }
                if (!loaded.getPlayers().isEmpty()) {
                    sender.sendMessage("§cThe world is still occupied. Nothing was deleted.");
                    return;
                }

                if (!loaded.save(true)) {
                    sender.sendMessage("§cCould not save the world. Nothing was deleted.");
                    return;
                }
                if (!getServer().unloadLevel(loaded)) {
                    sender.sendMessage("§cCould not unload the world (another plugin may have cancelled it).");
                    return;
                }
            }

            deleteDirectory(realWorld);
            sender.sendMessage("§aWorld §f" + worldName + " §ahas been deleted.");
            getLogger().info("Deleted world '" + worldName + "' from " + realWorld);
        } catch (IOException | RuntimeException exception) {
            sender.sendMessage("§cCould not delete world '" + worldName + "'. Check the console.");
            getLogger().error("Failed to delete world '" + worldName + "'", exception);
        }
    }

    private static void deleteDirectory(Path directory) throws IOException {
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exception) throws IOException {
                if (exception != null) throw exception;
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}