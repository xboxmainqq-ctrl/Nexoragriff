/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.block.Block
 *  cn.nukkit.block.BlockPistonBase
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.entity.Entity
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.block.BlockBreakEvent
 *  cn.nukkit.event.block.BlockBurnEvent
 *  cn.nukkit.event.block.BlockFromToEvent
 *  cn.nukkit.event.block.BlockIgniteEvent
 *  cn.nukkit.event.block.BlockPistonEvent
 *  cn.nukkit.event.block.BlockPlaceEvent
 *  cn.nukkit.event.entity.EntityBlockChangeEvent
 *  cn.nukkit.event.entity.EntityDamageByEntityEvent
 *  cn.nukkit.event.entity.EntityExplodeEvent
 *  cn.nukkit.event.entity.EntityInteractEvent
 *  cn.nukkit.event.player.PlayerInteractEvent
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.particle.FlameParticle
 *  cn.nukkit.level.particle.Particle
 *  cn.nukkit.math.BlockFace
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.regions;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.block.BlockPistonBase;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.block.BlockBurnEvent;
import cn.nukkit.event.block.BlockFromToEvent;
import cn.nukkit.event.block.BlockIgniteEvent;
import cn.nukkit.event.block.BlockPistonEvent;
import cn.nukkit.event.block.BlockPlaceEvent;
import cn.nukkit.event.entity.EntityBlockChangeEvent;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityExplodeEvent;
import cn.nukkit.event.entity.EntityInteractEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.level.Level;
import cn.nukkit.level.particle.FlameParticle;
import cn.nukkit.level.particle.Particle;
import cn.nukkit.math.BlockFace;
import cn.nukkit.math.Vector3;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.io.IOException;
import java.lang.invoke.CallSite;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import ru.nexora.regions.NEXORARegions;
import ru.nexora.regions.RegionsStore;

final class RegionsModule
implements Listener {
    private static final int BUCKET = 325;
    private static final int FLINT_AND_STEEL = 259;
    private final NEXORARegions plugin;
    private final RegionsStore store;
    private final Map<UUID, Long> lastWarning = new HashMap<UUID, Long>();
    private final Map<UUID, int[]> selections = new HashMap<UUID, int[]>();

    RegionsModule(NEXORARegions plugin) {
        this.plugin = plugin;
        File target = new File(plugin.getDataFolder(), "regions.yml");
        File legacy = new File("plugins/NEXORA_Survival/claims.yml");
        if (!target.exists() && legacy.isFile()) {
            try {
                Files.copy(legacy.toPath(), target.toPath(), new CopyOption[0]);
                plugin.getLogger().info("\u0421\u0442\u0430\u0440\u044b\u0435 \u043f\u0440\u0438\u0432\u0430\u0442\u044b \u043f\u0435\u0440\u0435\u043d\u0435\u0441\u0435\u043d\u044b \u0438\u0437 NEXORA_Survival/claims.yml.");
            }
            catch (IOException ex) {
                plugin.getLogger().warning("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043f\u0435\u0440\u0435\u043d\u0435\u0441\u0442\u0438 \u0441\u0442\u0430\u0440\u044b\u0435 \u043f\u0440\u0438\u0432\u0430\u0442\u044b: " + ex.getMessage());
            }
        }
        this.store = new RegionsStore(target);
    }

    void flush() {
        this.store.flush();
    }

    private String key(Level level, int chunkX, int chunkZ) {
        return level.getName().replaceAll("[^A-Za-z0-9_-]", "_") + "_" + chunkX + "_" + chunkZ;
    }

    private String ownerOf(String key) {
        return this.store.cfg.getString("claims." + key + ".owner", "");
    }

    private int claimCount(UUID owner) {
        int count = 0;
        ConfigSection all = this.store.cfg.getSection("claims");
        for (String k : all.getKeys(false)) {
            if (!this.ownerOf(k).equals(owner.toString())) continue;
            ++count;
        }
        return count;
    }

    private boolean isTrusted(String owner, UUID player) {
        return this.store.cfg.exists("trust." + owner + "." + String.valueOf(player));
    }

    private boolean isCoOwner(String claimKey, UUID player) {
        return this.store.cfg.exists("claims." + claimKey + ".members." + String.valueOf(player));
    }

    private String flagValue(String claimKey, String flag) {
        String fallback = switch (flag) {
            case "pvp" -> "allow";
            case "explosions", "fire", "mob-grief" -> "deny";
            default -> "deny";
        };
        return this.store.cfg.getString("claims." + claimKey + ".flags." + flag, fallback);
    }

    private boolean flagDeniedAt(Level level, int x, int z, String flag) {
        if (level == null) {
            return false;
        }
        if (this.plugin.inSpawnProtection(level, x, z)) {
            return true;
        }
        String id = this.claimKeyAt(level, x, z);
        return !id.isEmpty() && "deny".equalsIgnoreCase(this.flagValue(id, flag));
    }

    private boolean isClaimOwnerOrAdmin(Player player, String claimKey) {
        return NEXORARegions.isAdmin((CommandSender)player) || this.ownerOf(claimKey).equals(player.getUniqueId().toString());
    }

    private void showFlagHelp(Player player) {
        player.sendMessage("\u00a76\u00a7l\u2726 NEXORA \u2022 \u0424\u043b\u0430\u0433\u0438 \u0440\u0435\u0433\u0438\u043e\u043d\u0430");
        player.sendMessage("\u00a7e/rg flag \u00a77\u2014 \u043f\u043e\u043a\u0430\u0437\u0430\u0442\u044c \u0432\u0441\u0435 \u0444\u043b\u0430\u0433\u0438 \u0438 \u0438\u0445 \u043d\u0430\u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435.");
        player.sendMessage("\u00a7e/rg flag PvP deny \u00a77\u2014 \u0437\u0430\u043f\u0440\u0435\u0442\u0438\u0442\u044c \u0443\u0440\u043e\u043d \u043c\u0435\u0436\u0434\u0443 \u0438\u0433\u0440\u043e\u043a\u0430\u043c\u0438.");
        player.sendMessage("\u00a7e/rg flag PvP allow \u00a77\u2014 \u0440\u0430\u0437\u0440\u0435\u0448\u0438\u0442\u044c PvP.");
        player.sendMessage("\u00a7e/rg flag explosions deny \u00a77\u2014 \u0437\u0430\u043f\u0440\u0435\u0442\u0438\u0442\u044c \u0432\u0437\u0440\u044b\u0432\u0430\u043c \u043b\u043e\u043c\u0430\u0442\u044c \u0431\u043b\u043e\u043a\u0438.");
        player.sendMessage("\u00a7e/rg flag explosions allow \u00a77\u2014 \u0440\u0430\u0437\u0440\u0435\u0448\u0438\u0442\u044c \u0432\u0437\u0440\u044b\u0432\u0430\u043c \u043b\u043e\u043c\u0430\u0442\u044c \u0431\u043b\u043e\u043a\u0438.");
        player.sendMessage("\u00a7e/rg flag fire deny \u00a77\u2014 \u0437\u0430\u043f\u0440\u0435\u0442\u0438\u0442\u044c \u043e\u0433\u043d\u044e \u0437\u0430\u0433\u043e\u0440\u0430\u0442\u044c\u0441\u044f \u0438 \u0440\u0430\u0441\u043f\u0440\u043e\u0441\u0442\u0440\u0430\u043d\u044f\u0442\u044c\u0441\u044f.");
        player.sendMessage("\u00a7e/rg flag fire allow \u00a77\u2014 \u0440\u0430\u0437\u0440\u0435\u0448\u0438\u0442\u044c \u043e\u0433\u043e\u043d\u044c.");
        player.sendMessage("\u00a7e/rg flag mob-grief deny \u00a77\u2014 \u0437\u0430\u043f\u0440\u0435\u0442\u0438\u0442\u044c \u043c\u043e\u0431\u0430\u043c \u043c\u0435\u043d\u044f\u0442\u044c \u0431\u043b\u043e\u043a\u0438 \u0438 \u043d\u0430\u0436\u0438\u043c\u0430\u0442\u044c \u043f\u043b\u0438\u0442\u044b.");
        player.sendMessage("\u00a7e/rg flag mob-grief allow \u00a77\u2014 \u0440\u0430\u0437\u0440\u0435\u0448\u0438\u0442\u044c \u043c\u043e\u0431\u0430\u043c \u0442\u0430\u043a\u0438\u0435 \u0432\u0437\u0430\u0438\u043c\u043e\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f.");
        player.sendMessage("\u00a78\u0417\u043d\u0430\u0447\u0435\u043d\u0438\u0435 deny = \u0437\u0430\u043f\u0440\u0435\u0442, allow = \u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u0438\u0435.");
        String id = this.claimKeyAt(player.getLevel(), player.getFloorX(), player.getFloorZ());
        if (!id.isEmpty()) {
            player.sendMessage("\u00a7a\u0424\u043b\u0430\u0433\u0438 \u044d\u0442\u043e\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430: \u00a7fPvP=" + this.flagValue(id, "pvp") + " \u00a77| \u00a7fexplosions=" + this.flagValue(id, "explosions") + " \u00a77| \u00a7ffire=" + this.flagValue(id, "fire") + " \u00a77| \u00a7fmob-grief=" + this.flagValue(id, "mob-grief"));
        } else {
            player.sendMessage("\u00a77\u0412\u0441\u0442\u0430\u043d\u044c \u0432\u043d\u0443\u0442\u0440\u044c \u0441\u0432\u043e\u0435\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430, \u0447\u0442\u043e\u0431\u044b \u0438\u0437\u043c\u0435\u043d\u0438\u0442\u044c \u0435\u0433\u043e \u0444\u043b\u0430\u0433\u0438.");
        }
    }

    private void setFlag(Player player, String[] args) {
        if (args.length < 2) {
            this.showFlagHelp(player);
            return;
        }
        String flag = args[0].toLowerCase(Locale.ROOT);
        if (flag.equals("explosion")) {
            flag = "explosions";
        }
        if (flag.equals("mobgrief") || flag.equals("mob_grief")) {
            flag = "mob-grief";
        }
        if (!List.of("pvp", "explosions", "fire", "mob-grief").contains(flag)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u0444\u043b\u0430\u0433. \u041d\u0430\u043f\u0438\u0448\u0438 \u00a7e/rg flag\u00a7c \u0434\u043b\u044f \u0441\u043f\u0438\u0441\u043a\u0430.");
            return;
        }
        String value = args[1].toLowerCase(Locale.ROOT);
        if (!value.equals("allow") && !value.equals("deny")) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: \u00a7e/rg flag " + flag + " allow\u00a7c \u0438\u043b\u0438 \u00a7e/rg flag " + flag + " deny");
            return;
        }
        String id = this.claimKeyAt(player.getLevel(), player.getFloorX(), player.getFloorZ());
        if (id.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0422\u044b \u0434\u043e\u043b\u0436\u0435\u043d \u0441\u0442\u043e\u044f\u0442\u044c \u0432\u043d\u0443\u0442\u0440\u0438 \u0441\u0432\u043e\u0435\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
            return;
        }
        if (!this.isClaimOwnerOrAdmin(player, id)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041c\u0435\u043d\u044f\u0442\u044c \u0444\u043b\u0430\u0433\u0438 \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0440\u0435\u0433\u0438\u043e\u043d\u0430 \u0438\u043b\u0438 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440.");
            return;
        }
        this.store.cfg.set("claims." + id + ".flags." + flag, (Object)value);
        this.store.touch();
        String label = switch (flag) {
            case "pvp" -> "PvP";
            case "explosions" -> "\u0412\u0437\u0440\u044b\u0432\u044b";
            case "fire" -> "\u041e\u0433\u043e\u043d\u044c";
            default -> "\u0412\u0437\u0430\u0438\u043c\u043e\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f \u043c\u043e\u0431\u043e\u0432";
        };
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0424\u043b\u0430\u0433 \u00a7f" + label + " \u00a7a\u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d: " + (value.equals("deny") ? "\u00a7cDENY \u00a77(\u0437\u0430\u043f\u0440\u0435\u0449\u0435\u043d\u043e)" : "\u00a7aALLOW \u00a77(\u0440\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u043e)") + "\u00a7a.");
    }

    private String claimKeyAt(Level level, int x, int z) {
        if (level == null) {
            return "";
        }
        ConfigSection all = this.store.cfg.getSection("claims");
        for (String id : all.getKeys(false)) {
            String base = "claims." + id;
            if (!this.store.cfg.getString(base + ".world", "").equals(level.getName())) continue;
            if (this.store.cfg.exists(base + ".minX")) {
                int minX = this.store.cfg.getInt(base + ".minX");
                int maxX = this.store.cfg.getInt(base + ".maxX");
                int minZ = this.store.cfg.getInt(base + ".minZ");
                int maxZ = this.store.cfg.getInt(base + ".maxZ");
                if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
                return id;
            }
            if (x >> 4 != this.store.cfg.getInt(base + ".cx", Integer.MIN_VALUE) || z >> 4 != this.store.cfg.getInt(base + ".cz", Integer.MIN_VALUE)) continue;
            return id;
        }
        return "";
    }

    private String ownerAt(Level level, int x, int z) {
        String id = this.claimKeyAt(level, x, z);
        return id.isEmpty() ? "" : this.ownerOf(id);
    }

    private boolean overlapsClaim(Level level, int minX, int maxX, int minZ, int maxZ) {
        return this.overlapsClaim(level, minX, maxX, minZ, maxZ, "");
    }

    private boolean overlapsClaim(Level level, int minX, int maxX, int minZ, int maxZ, String excludedId) {
        ConfigSection all = this.store.cfg.getSection("claims");
        for (String id : all.getKeys(false)) {
            int d;
            int c;
            int b;
            int a;
            String base;
            if (id.equals(excludedId) || !this.store.cfg.getString((base = "claims." + id) + ".world", "").equals(level.getName())) continue;
            if (this.store.cfg.exists(base + ".minX")) {
                a = this.store.cfg.getInt(base + ".minX");
                b = this.store.cfg.getInt(base + ".maxX");
                c = this.store.cfg.getInt(base + ".minZ");
                d = this.store.cfg.getInt(base + ".maxZ");
            } else {
                a = this.store.cfg.getInt(base + ".cx", 0) << 4;
                b = a + 15;
                c = this.store.cfg.getInt(base + ".cz", 0) << 4;
                d = c + 15;
            }
            if (minX > b || maxX < a || minZ > d || maxZ < c) continue;
            return true;
        }
        return false;
    }

    private void showSelectionBorder(Player player, int[] p) {
        if (p == null || p[0] == Integer.MIN_VALUE || p[2] == Integer.MIN_VALUE) {
            return;
        }
        int minX = Math.min(p[0], p[2]);
        int maxX = Math.max(p[0], p[2]);
        int minZ = Math.min(p[1], p[3]);
        int maxZ = Math.max(p[1], p[3]);
        int y = player.getFloorY() + 1;
        Level level = player.getLevel();
        int stepX = Math.max(1, (maxX - minX) / 40);
        int stepZ = Math.max(1, (maxZ - minZ) / 40);
        for (int x = minX; x <= maxX; x += stepX) {
            level.addParticle((Particle)new FlameParticle(new Vector3((double)x + 0.5, (double)y, (double)minZ + 0.5)));
            if (maxZ == minZ) continue;
            level.addParticle((Particle)new FlameParticle(new Vector3((double)x + 0.5, (double)y, (double)maxZ + 0.5)));
        }
        for (int z = minZ; z <= maxZ; z += stepZ) {
            level.addParticle((Particle)new FlameParticle(new Vector3((double)minX + 0.5, (double)y, (double)z + 0.5)));
            if (maxX == minX) continue;
            level.addParticle((Particle)new FlameParticle(new Vector3((double)maxX + 0.5, (double)y, (double)z + 0.5)));
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7b\u0413\u0440\u0430\u043d\u0438\u0446\u0430 \u0432\u044b\u0434\u0435\u043b\u0435\u043d\u0438\u044f \u043e\u0442\u043c\u0435\u0447\u0435\u043d\u0430 \u0447\u0430\u0441\u0442\u0438\u0446\u0430\u043c\u0438.");
    }

    private void warn(Player player, String text) {
        long now = System.currentTimeMillis();
        if (now - this.lastWarning.getOrDefault(player.getUniqueId(), 0L) < 2000L) {
            return;
        }
        this.lastWarning.put(player.getUniqueId(), now);
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb " + text);
    }

    private boolean allowed(Player player, Level level, int x, int z) {
        String owner;
        if (NEXORARegions.isAdmin((CommandSender)player)) {
            return true;
        }
        if (this.plugin.inSpawnProtection(level, x, z)) {
            this.warn(player, "\u00a7c\u0421\u043f\u0430\u0432\u043d \u0437\u0430\u0449\u0438\u0449\u0451\u043d \u043e\u0442 \u0441\u0442\u0440\u043e\u0438\u0442\u0435\u043b\u044c\u0441\u0442\u0432\u0430.");
            return false;
        }
        String claimKey = this.claimKeyAt(level, x, z);
        String string = owner = claimKey.isEmpty() ? "" : this.ownerOf(claimKey);
        if (owner.isEmpty() || owner.equals(player.getUniqueId().toString()) || this.isCoOwner(claimKey, player.getUniqueId())) {
            return true;
        }
        if (this.isTrusted(owner, player.getUniqueId())) {
            return true;
        }
        this.warn(player, "\u00a7c\u042d\u0442\u0430 \u0442\u0435\u0440\u0440\u0438\u0442\u043e\u0440\u0438\u044f \u043f\u0440\u0438\u043d\u0430\u0434\u043b\u0435\u0436\u0438\u0442 \u00a7e" + this.store.cfg.getString("claims." + claimKey + ".ownerName", "\u0434\u0440\u0443\u0433\u043e\u043c\u0443 \u0438\u0433\u0440\u043e\u043a\u0443") + "\u00a7c.");
        return false;
    }

    private String protectionDomain(Level level, int x, int z) {
        if (level == null) {
            return "";
        }
        if (this.plugin.inSpawnProtection(level, x, z)) {
            return "spawn";
        }
        return this.ownerAt(level, x, z);
    }

    private boolean protectedAt(Level level, int x, int z) {
        return !this.protectionDomain(level, x, z).isEmpty();
    }

    @EventHandler
    public void onExplosion(EntityExplodeEvent event) {
        event.getBlockList().removeIf(block -> this.flagDeniedAt(block.getLevel(), block.getFloorX(), block.getFloorZ(), "explosions"));
        if (event.getIgnitions() != null) {
            event.getIgnitions().removeIf(block -> this.flagDeniedAt(block.getLevel(), block.getFloorX(), block.getFloorZ(), "fire"));
        }
    }

    @EventHandler
    public void onPiston(BlockPistonEvent event) {
        BlockPistonBase piston = event.getBlock();
        Level level = piston.getLevel();
        String domain = this.protectionDomain(level, piston.getFloorX(), piston.getFloorZ());
        BlockFace direction = event.getDirection();
        for (Block moved : event.getBlocks()) {
            String sourceDomain = this.protectionDomain(level, moved.getFloorX(), moved.getFloorZ());
            String targetDomain = this.protectionDomain(level, moved.getFloorX() + direction.getXOffset(), moved.getFloorZ() + direction.getZOffset());
            if (domain.equals(sourceDomain) && sourceDomain.equals(targetDomain)) continue;
            event.setCancelled(true);
            return;
        }
        for (Block destroyed : event.getDestroyedBlocks()) {
            if (domain.equals(this.protectionDomain(level, destroyed.getFloorX(), destroyed.getFloorZ()))) continue;
            event.setCancelled(true);
            return;
        }
    }

    @EventHandler
    public void onLiquidFlow(BlockFromToEvent event) {
        String targetDomain;
        Block from = event.getFrom();
        Block to = event.getTo();
        if (from == null || to == null) {
            return;
        }
        String sourceDomain = this.protectionDomain(from.getLevel(), from.getFloorX(), from.getFloorZ());
        if (!(sourceDomain.equals(targetDomain = this.protectionDomain(to.getLevel(), to.getFloorX(), to.getFloorZ())) || sourceDomain.isEmpty() && targetDomain.isEmpty())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityBlockChange(EntityBlockChangeEvent event) {
        Block from = event.getFrom();
        Block to = event.getTo();
        if (this.flagDeniedAt(from.getLevel(), from.getFloorX(), from.getFloorZ(), "mob-grief") || this.flagDeniedAt(to.getLevel(), to.getFloorX(), to.getFloorZ(), "mob-grief")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityInteract(EntityInteractEvent event) {
        Block block = event.getBlock();
        if (block != null && this.flagDeniedAt(block.getLevel(), block.getFloorX(), block.getFloorZ(), "mob-grief")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFireIgnite(BlockIgniteEvent event) {
        Block block = event.getBlock();
        if (this.flagDeniedAt(block.getLevel(), block.getFloorX(), block.getFloorZ(), "fire")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFireBurn(BlockBurnEvent event) {
        Block block = event.getBlock();
        if (this.flagDeniedAt(block.getLevel(), block.getFloorX(), block.getFloorZ(), "fire")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        Player victim;
        Entity entity;
        block5: {
            block4: {
                entity = event.getEntity();
                if (!(entity instanceof Player)) break block4;
                victim = (Player)entity;
                entity = event.getDamager();
                if (entity instanceof Player) break block5;
            }
            return;
        }
        Player attacker = (Player)entity;
        if (this.flagDeniedAt(victim.getLevel(), victim.getFloorX(), victim.getFloorZ(), "pvp") || this.flagDeniedAt(attacker.getLevel(), attacker.getFloorX(), attacker.getFloorZ(), "pvp")) {
            event.setCancelled(true);
            this.warn(attacker, "\u00a7cPvP \u043e\u0442\u043a\u043b\u044e\u0447\u0435\u043d\u043e \u0444\u043b\u0430\u0433\u043e\u043c \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!this.allowed(event.getPlayer(), block.getLevel(), block.getFloorX(), block.getFloorZ())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlock();
        if (!this.allowed(event.getPlayer(), block.getLevel(), block.getFloorX(), block.getFloorZ())) {
            event.setCancelled(true);
        }
    }

    /*
     * Exception decompiling
     */
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        /*
         * This method has failed to decompile.  When submitting a bug report, please provide this stack trace, and (if you hold appropriate legal rights) the relevant class file.
         * 
         * java.lang.UnsupportedOperationException
         *     at org.benf.cfr.reader.bytecode.analysis.parse.expression.NewAnonymousArray.getDimSize(NewAnonymousArray.java:142)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.isNewArrayLambda(LambdaRewriter.java:455)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteDynamicExpression(LambdaRewriter.java:409)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteDynamicExpression(LambdaRewriter.java:167)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteExpression(LambdaRewriter.java:105)
         *     at org.benf.cfr.reader.bytecode.analysis.parse.rewriters.ExpressionRewriterHelper.applyForwards(ExpressionRewriterHelper.java:12)
         *     at org.benf.cfr.reader.bytecode.analysis.parse.expression.AbstractMemberFunctionInvokation.applyExpressionRewriterToArgs(AbstractMemberFunctionInvokation.java:101)
         *     at org.benf.cfr.reader.bytecode.analysis.parse.expression.AbstractMemberFunctionInvokation.applyExpressionRewriter(AbstractMemberFunctionInvokation.java:88)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteExpression(LambdaRewriter.java:103)
         *     at org.benf.cfr.reader.bytecode.analysis.structured.statement.StructuredAssignment.rewriteExpressions(StructuredAssignment.java:146)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewrite(LambdaRewriter.java:88)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.Op04StructuredStatement.rewriteLambdas(Op04StructuredStatement.java:1137)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysisInner(CodeAnalyser.java:912)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysisOrWrapFail(CodeAnalyser.java:278)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysis(CodeAnalyser.java:201)
         *     at org.benf.cfr.reader.entities.attributes.AttributeCode.analyse(AttributeCode.java:94)
         *     at org.benf.cfr.reader.entities.Method.analyse(Method.java:531)
         *     at org.benf.cfr.reader.entities.ClassFile.analyseMid(ClassFile.java:1055)
         *     at org.benf.cfr.reader.entities.ClassFile.analyseTop(ClassFile.java:942)
         *     at org.benf.cfr.reader.Driver.doJarVersionTypes(Driver.java:257)
         *     at org.benf.cfr.reader.Driver.doJar(Driver.java:139)
         *     at org.benf.cfr.reader.CfrDriverImpl.analyse(CfrDriverImpl.java:76)
         *     at org.benf.cfr.reader.Main.main(Main.java:54)
         */
        throw new IllegalStateException("Decompilation failed");
    }

    /*
     * Exception decompiling
     */
    boolean handle(CommandSender sender, String cmd, String[] args) {
        /*
         * This method has failed to decompile.  When submitting a bug report, please provide this stack trace, and (if you hold appropriate legal rights) the relevant class file.
         * 
         * java.lang.UnsupportedOperationException
         *     at org.benf.cfr.reader.bytecode.analysis.parse.expression.NewAnonymousArray.getDimSize(NewAnonymousArray.java:142)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.isNewArrayLambda(LambdaRewriter.java:455)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteDynamicExpression(LambdaRewriter.java:409)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteDynamicExpression(LambdaRewriter.java:167)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteExpression(LambdaRewriter.java:105)
         *     at org.benf.cfr.reader.bytecode.analysis.parse.rewriters.ExpressionRewriterHelper.applyForwards(ExpressionRewriterHelper.java:12)
         *     at org.benf.cfr.reader.bytecode.analysis.parse.expression.AbstractMemberFunctionInvokation.applyExpressionRewriterToArgs(AbstractMemberFunctionInvokation.java:101)
         *     at org.benf.cfr.reader.bytecode.analysis.parse.expression.AbstractMemberFunctionInvokation.applyExpressionRewriter(AbstractMemberFunctionInvokation.java:88)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewriteExpression(LambdaRewriter.java:103)
         *     at org.benf.cfr.reader.bytecode.analysis.structured.statement.StructuredAssignment.rewriteExpressions(StructuredAssignment.java:146)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.op4rewriters.LambdaRewriter.rewrite(LambdaRewriter.java:88)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.Op04StructuredStatement.rewriteLambdas(Op04StructuredStatement.java:1137)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysisInner(CodeAnalyser.java:912)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysisOrWrapFail(CodeAnalyser.java:278)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysis(CodeAnalyser.java:201)
         *     at org.benf.cfr.reader.entities.attributes.AttributeCode.analyse(AttributeCode.java:94)
         *     at org.benf.cfr.reader.entities.Method.analyse(Method.java:531)
         *     at org.benf.cfr.reader.entities.ClassFile.analyseMid(ClassFile.java:1055)
         *     at org.benf.cfr.reader.entities.ClassFile.analyseTop(ClassFile.java:942)
         *     at org.benf.cfr.reader.Driver.doJarVersionTypes(Driver.java:257)
         *     at org.benf.cfr.reader.Driver.doJar(Driver.java:139)
         *     at org.benf.cfr.reader.CfrDriverImpl.analyse(CfrDriverImpl.java:76)
         *     at org.benf.cfr.reader.Main.main(Main.java:54)
         */
        throw new IllegalStateException("Decompilation failed");
    }

    private void openMenu(Player player) {
        NEXORARegions.choose(player, "\u00a7l\u00a76NEXORA \u2022 \u0420\u0415\u0413\u0418\u041e\u041d\u042b", "\u00a77\u0412\u044b\u0434\u0435\u043b\u0438 \u0442\u0435\u0440\u0440\u0438\u0442\u043e\u0440\u0438\u044e \u0434\u0435\u0440\u0435\u0432\u044f\u043d\u043d\u044b\u043c \u0442\u043e\u043f\u043e\u0440\u043e\u043c: \u041b\u041a\u041c \u2014 \u0442\u043e\u0447\u043a\u0430 1, \u041f\u041a\u041c \u2014 \u0442\u043e\u0447\u043a\u0430 2.", List.of("\u00a7a\u0421\u043e\u0437\u0434\u0430\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u043f\u043e \u0432\u044b\u0434\u0435\u043b\u0435\u043d\u0438\u044e", "\u00a7c\u0421\u043d\u044f\u0442\u044c \u043f\u0440\u0438\u0432\u0430\u0442 \u0437\u0434\u0435\u0441\u044c", "\u00a7b\u0418\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f", "\u00a7e\u041c\u043e\u0438 \u0440\u0435\u0433\u0438\u043e\u043d\u044b", "\u00a7d\u0414\u043e\u0432\u0435\u0440\u0435\u043d\u043d\u044b\u0435 \u0438\u0433\u0440\u043e\u043a\u0438", "\u00a76\u0420\u0430\u0441\u0448\u0438\u0440\u0438\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d", "\u00a7b\u0421\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u044b \u0438 \u043f\u0435\u0440\u0435\u0434\u0430\u0447\u0430", "\u00a77\u0418\u043d\u0441\u0442\u0440\u0443\u043a\u0446\u0438\u044f"), index -> {
            switch (index) {
                case 0: {
                    this.claim(player, new String[0]);
                    break;
                }
                case 1: {
                    this.unclaim(player);
                    break;
                }
                case 2: {
                    this.info(player);
                    break;
                }
                case 3: {
                    this.listClaims(player);
                    break;
                }
                case 4: {
                    this.openTrustMenu(player);
                    break;
                }
                case 5: {
                    player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg expand <north|south|east|west> <\u0431\u043b\u043e\u043a\u0438>");
                    player.sendMessage("\u00a77\u0420\u0430\u0441\u0448\u0438\u0440\u044f\u0435\u0442 \u0440\u0435\u0433\u0438\u043e\u043d \u0432 \u0432\u044b\u0431\u0440\u0430\u043d\u043d\u0443\u044e \u0441\u0442\u043e\u0440\u043e\u043d\u0443 \u0437\u0430 \u043c\u043e\u043d\u0435\u0442\u044b.");
                    player.sendMessage("\u00a77\u0426\u0435\u043d\u0430: \u00a7e" + this.plugin.getConfig().getLong("regions.expand-price-per-block", 0L) + " \u00a77\u043c\u043e\u043d\u0435\u0442 \u0437\u0430 \u043a\u0430\u0436\u0434\u044b\u0439 \u0434\u043e\u0431\u0430\u0432\u043b\u0435\u043d\u043d\u044b\u0439 \u0431\u043b\u043e\u043a.");
                    break;
                }
                case 6: {
                    player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg coowner add <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430 \u0442\u0435\u043a\u0443\u0449\u0435\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
                    player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg coowner remove <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u0443\u0431\u0440\u0430\u0442\u044c \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430.");
                    player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg coowner list \u00a77\u2014 \u0441\u043f\u0438\u0441\u043e\u043a \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0435\u0432.");
                    player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg transfer <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u043f\u0435\u0440\u0435\u0434\u0430\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d.");
                    break;
                }
                case 7: {
                    this.help(player);
                }
            }
        });
    }

    private void openTrustMenu(Player player) {
        NEXORARegions.choose(player, "\u00a7l\u00a7d\u0414\u041e\u0412\u0415\u0420\u0415\u041d\u041d\u042b\u0415 \u0418\u0413\u0420\u041e\u041a\u0418", "\u00a77\u0414\u043e\u0441\u0442\u0443\u043f \u043a\u043e \u0432\u0441\u0435\u043c \u0442\u0432\u043e\u0438\u043c \u0440\u0435\u0433\u0438\u043e\u043d\u0430\u043c.", List.of("\u00a7a\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0438\u0433\u0440\u043e\u043a\u0430 \u043e\u043d\u043b\u0430\u0439\u043d", "\u00a7c\u0417\u0430\u0431\u0440\u0430\u0442\u044c \u0434\u043e\u0441\u0442\u0443\u043f", "\u00a7e\u041d\u0430\u0437\u0430\u0434"), index -> {
            if (index == 0) {
                this.openOnlineTrustMenu(player);
            } else if (index == 1) {
                this.openTrustedPlayersMenu(player);
            } else {
                this.openMenu(player);
            }
        });
    }

    private void openOnlineTrustMenu(Player player) {
        ArrayList<Player> online = new ArrayList<Player>();
        ArrayList<String> labels = new ArrayList<String>();
        for (Player target : this.plugin.getServer().getOnlinePlayers().values()) {
            if (target.getUniqueId().equals(player.getUniqueId())) continue;
            online.add(target);
            labels.add("\u00a7a" + target.getName());
        }
        if (online.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a77\u041d\u0435\u0442 \u0434\u0440\u0443\u0433\u0438\u0445 \u0438\u0433\u0440\u043e\u043a\u043e\u0432 \u043e\u043d\u043b\u0430\u0439\u043d.");
            this.openTrustMenu(player);
            return;
        }
        NEXORARegions.choose(player, "\u00a7l\u00a7a\u0412\u042b\u0411\u041e\u0420 \u0418\u0413\u0420\u041e\u041a\u0410", "\u00a77\u041a\u043e\u043c\u0443 \u0432\u044b\u0434\u0430\u0442\u044c \u0434\u043e\u0441\u0442\u0443\u043f?", labels, index -> {
            this.trustTarget(player, (Player)online.get(index));
            this.openTrustMenu(player);
        });
    }

    private void openTrustedPlayersMenu(Player player) {
        String section = "trust." + String.valueOf(player.getUniqueId());
        ArrayList<String> ids = new ArrayList<>(this.store.cfg.getSection(section).getKeys(false));
        if (ids.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a77\u0421\u043f\u0438\u0441\u043e\u043a \u0434\u043e\u0432\u0435\u0440\u0435\u043d\u043d\u044b\u0445 \u043f\u0443\u0441\u0442.");
            this.openTrustMenu(player);
            return;
        }
        ArrayList<String> labels = new ArrayList<String>();
        for (String id : ids) {
            labels.add("\u00a7c" + this.store.cfg.getString(section + "." + id, id));
        }
        NEXORARegions.choose(player, "\u00a7l\u00a7c\u0421\u041f\u0418\u0421\u041e\u041a \u0414\u041e\u0421\u0422\u0423\u041f\u0410", "\u00a77\u041a\u043e\u0433\u043e \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u0438\u0437 \u0441\u043f\u0438\u0441\u043a\u0430?", labels, index -> {
            this.untrustId(player, (String)ids.get(index));
            this.openTrustedPlayersMenu(player);
        });
    }

    private void help(Player player) {
        player.sendMessage("\u00a76\u00a7l\u2726 NEXORA \u2022 \u0420\u0435\u0433\u0438\u043e\u043d");
        player.sendMessage("\u00a7e/rg wand \u00a78\u2014 \u00a77\u043f\u043e\u043b\u0443\u0447\u0438\u0442\u044c \u0434\u0435\u0440\u0435\u0432\u044f\u043d\u043d\u044b\u0439 \u0442\u043e\u043f\u043e\u0440 \u0432\u044b\u0434\u0435\u043b\u0435\u043d\u0438\u044f");
        player.sendMessage("\u00a7e\u041b\u041a\u041c / \u041f\u041a\u041c \u00a78\u2014 \u00a77\u043e\u0442\u043c\u0435\u0442\u0438\u0442\u044c \u0442\u043e\u0447\u043a\u0438 1 \u0438 2");
        player.sendMessage("\u00a7e/rg pos1 \u0438 /rg pos2 \u00a78\u2014 \u00a77\u043e\u0442\u043c\u0435\u0442\u0438\u0442\u044c \u0442\u043e\u0447\u043a\u0438 \u043f\u043e \u0441\u0432\u043e\u0435\u0439 \u043f\u043e\u0437\u0438\u0446\u0438\u0438");
        player.sendMessage("\u00a7e/rg create [\u0438\u043c\u044f] \u00a78\u2014 \u00a77\u0441\u043e\u0437\u0434\u0430\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u043f\u043e \u0432\u044b\u0434\u0435\u043b\u0435\u043d\u0438\u044e");
        player.sendMessage("\u00a7e/rg unclaim \u00a78\u2014 \u00a77\u043e\u0441\u0432\u043e\u0431\u043e\u0434\u0438\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u043f\u043e\u0434 \u043d\u043e\u0433\u0430\u043c\u0438");
        player.sendMessage("\u00a7e/rg list \u00a78\u2014 \u00a77\u0441\u043f\u0438\u0441\u043e\u043a \u0442\u0432\u043e\u0438\u0445 \u043f\u0440\u0438\u0432\u0430\u0442\u043e\u0432");
        player.sendMessage("\u00a7e/rg trust <\u0438\u0433\u0440\u043e\u043a> \u00a78\u2014 \u00a77\u0434\u0430\u0442\u044c \u0434\u043e\u0441\u0442\u0443\u043f \u043a \u0441\u0442\u0440\u043e\u0438\u0442\u0435\u043b\u044c\u0441\u0442\u0432\u0443");
        player.sendMessage("\u00a7e/rg untrust <\u0438\u0433\u0440\u043e\u043a> \u00a78\u2014 \u00a77\u0437\u0430\u0431\u0440\u0430\u0442\u044c \u0434\u043e\u0441\u0442\u0443\u043f");
        player.sendMessage("\u00a7e/rg info \u00a78\u2014 \u00a77\u0438\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f \u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0435");
        player.sendMessage("\u00a7e/rg flag \u00a78\u2014 \u00a77\u0441\u043f\u0438\u0441\u043e\u043a \u0444\u043b\u0430\u0433\u043e\u0432 \u0438 \u0438\u0445 \u043e\u043f\u0438\u0441\u0430\u043d\u0438\u0435");
        player.sendMessage("\u00a7e/rg flag <\u0444\u043b\u0430\u0433> <allow|deny> \u00a78\u2014 \u00a77\u043d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c \u0444\u043b\u0430\u0433 \u0440\u0435\u0433\u0438\u043e\u043d\u0430");
        player.sendMessage("\u00a7e/rg expand <north|south|east|west> <\u0431\u043b\u043e\u043a\u0438> \u00a78\u2014 \u00a77\u0440\u0430\u0441\u0448\u0438\u0440\u0438\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u0437\u0430 \u043c\u043e\u043d\u0435\u0442\u044b");
        player.sendMessage("\u00a7e/rg transfer <\u0438\u0433\u0440\u043e\u043a> \u00a78\u2014 \u00a77\u043f\u0435\u0440\u0435\u0434\u0430\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u043d\u043e\u0432\u043e\u043c\u0443 \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0443");
        player.sendMessage("\u00a7e/rg coowner add <\u0438\u0433\u0440\u043e\u043a> \u00a78\u2014 \u00a77\u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430 \u0442\u0435\u043a\u0443\u0449\u0435\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430");
        player.sendMessage("\u00a7e/rg coowner remove <\u0438\u0433\u0440\u043e\u043a> \u00a78\u2014 \u00a77\u0443\u0431\u0440\u0430\u0442\u044c \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430");
        player.sendMessage("\u00a7e/rg coowner list \u00a78\u2014 \u00a77\u0441\u043f\u0438\u0441\u043e\u043a \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0435\u0432");
    }

    private void claim(Player player, String[] args) {
        String name;
        Level level = player.getLevel();
        int[] p = this.selections.get(player.getUniqueId());
        if (p == null || p[0] == Integer.MIN_VALUE || p[2] == Integer.MIN_VALUE) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041e\u0442\u043c\u0435\u0442\u044c \u0434\u0432\u0435 \u0442\u043e\u0447\u043a\u0438: \u00a7e/rg wand \u00a7c(\u041b\u041a\u041c/\u041f\u041a\u041c) \u0438\u043b\u0438 \u00a7e/rg pos1 \u00a7c\u0438 \u00a7e/rg pos2.");
            return;
        }
        int minX = Math.min(p[0], p[2]);
        int maxX = Math.max(p[0], p[2]);
        int minZ = Math.min(p[1], p[3]);
        int maxZ = Math.max(p[1], p[3]);
        long area = (long)(maxX - minX + 1) * (long)(maxZ - minZ + 1);
        if (area > 65536L) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041c\u0430\u043a\u0441\u0438\u043c\u0430\u043b\u044c\u043d\u044b\u0439 \u0440\u0430\u0437\u043c\u0435\u0440 \u0440\u0435\u0433\u0438\u043e\u043d\u0430 \u2014 256\u00d7256 \u0431\u043b\u043e\u043a\u043e\u0432.");
            return;
        }
        if (this.overlapsClaim(level, minX, maxX, minZ, maxZ)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0420\u0435\u0433\u0438\u043e\u043d \u043f\u0435\u0440\u0435\u0441\u0435\u043a\u0430\u0435\u0442\u0441\u044f \u0441 \u0443\u0436\u0435 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0438\u043c \u043f\u0440\u0438\u0432\u0430\u0442\u043e\u043c.");
            return;
        }
        if (this.plugin.inSpawnProtection(level, minX, minZ) || this.plugin.inSpawnProtection(level, maxX, maxZ) || this.plugin.inSpawnProtection(level, (minX + maxX) / 2, (minZ + maxZ) / 2)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u043f\u0440\u0438\u0432\u0430\u0442\u0438\u0442\u044c \u0442\u0435\u0440\u0440\u0438\u0442\u043e\u0440\u0438\u044e \u0432\u043e\u0437\u043b\u0435 \u0441\u043f\u0430\u0432\u043d\u0430.");
            return;
        }
        int limit = this.plugin.claimLimit(player);
        if (this.claimCount(player.getUniqueId()) >= limit) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041b\u0438\u043c\u0438\u0442 \u043f\u0440\u0438\u0432\u0430\u0442\u043e\u0432: \u00a7e" + limit + "\u00a7c. \u041e\u0441\u0432\u043e\u0431\u043e\u0434\u0438 \u043d\u0435\u043d\u0443\u0436\u043d\u044b\u0439: \u00a7e/rg unclaim");
            return;
        }
        long price = 0L;
        String string = name = args.length > 0 ? NEXORARegions.clean(String.join((CharSequence)"_", args)) : "region";
        if (name.length() > 24) {
            name = name.substring(0, 24);
        }
        String claimKey = "r_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String base = "claims." + claimKey;
        this.store.cfg.set(base + ".owner", (Object)player.getUniqueId().toString());
        this.store.cfg.set(base + ".ownerName", (Object)player.getName());
        this.store.cfg.set(base + ".world", (Object)level.getName());
        this.store.cfg.set(base + ".name", (Object)name);
        this.store.cfg.set(base + ".minX", (Object)minX);
        this.store.cfg.set(base + ".maxX", (Object)maxX);
        this.store.cfg.set(base + ".minZ", (Object)minZ);
        this.store.cfg.set(base + ".maxZ", (Object)maxZ);
        this.store.touch();
        this.selections.remove(player.getUniqueId());
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0420\u0435\u0433\u0438\u043e\u043d \u00a7f" + name + " \u00a7a\u0441\u043e\u0437\u0434\u0430\u043d: \u00a7f" + minX + "," + minZ + " \u00a77\u2014 \u00a7f" + maxX + "," + maxZ + "\u00a7a. \u0417\u0430\u0449\u0438\u0449\u0435\u043d\u0430 \u0432\u0441\u044f \u0432\u044b\u0441\u043e\u0442\u0430.");
    }

    private void expand(Player player, String[] args) {
        int maxZ;
        int minZ;
        int maxX;
        int minX;
        int blocks;
        if (args.length < 2) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg expand <north|south|east|west> <\u0431\u043b\u043e\u043a\u0438>");
            player.sendMessage("\u00a77\u0421\u0442\u043e\u0440\u043e\u043d\u044b: north \u2014 \u0441\u0435\u0432\u0435\u0440, south \u2014 \u044e\u0433, east \u2014 \u0432\u043e\u0441\u0442\u043e\u043a, west \u2014 \u0437\u0430\u043f\u0430\u0434.");
            player.sendMessage("\u00a77\u0421\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: \u00a7e" + this.plugin.getConfig().getLong("regions.expand-price-per-block", 0L) + " \u00a77\u043c\u043e\u043d\u0435\u0442 \u0437\u0430 \u043a\u0430\u0436\u0434\u044b\u0439 \u0434\u043e\u0431\u0430\u0432\u043b\u0435\u043d\u043d\u044b\u0439 \u0431\u043b\u043e\u043a.");
            return;
        }
        String direction = args[0].toLowerCase(Locale.ROOT);
        if (!List.of("north", "south", "east", "west").contains(direction)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041d\u0430\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435: north, south, east \u0438\u043b\u0438 west.");
            return;
        }
        try {
            blocks = Integer.parseInt(args[1]);
        }
        catch (NumberFormatException ex) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u0431\u043b\u043e\u043a\u043e\u0432 \u0434\u043e\u043b\u0436\u043d\u043e \u0431\u044b\u0442\u044c \u0447\u0438\u0441\u043b\u043e\u043c.");
            return;
        }
        if (blocks < 1 || blocks > 64) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0417\u0430 \u043e\u0434\u043d\u0443 \u043f\u043e\u043a\u0443\u043f\u043a\u0443 \u043c\u043e\u0436\u043d\u043e \u0440\u0430\u0441\u0448\u0438\u0440\u0438\u0442\u044c \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c \u043d\u0430 64 \u0431\u043b\u043e\u043a\u0430.");
            return;
        }
        String id = this.claimKeyAt(player.getLevel(), player.getFloorX(), player.getFloorZ());
        if (id.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0412\u0441\u0442\u0430\u043d\u044c \u0432\u043d\u0443\u0442\u0440\u044c \u0441\u0432\u043e\u0435\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430, \u0447\u0442\u043e\u0431\u044b \u0435\u0433\u043e \u0440\u0430\u0441\u0448\u0438\u0440\u0438\u0442\u044c.");
            return;
        }
        if (!this.isClaimOwnerOrAdmin(player, id)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0420\u0430\u0441\u0448\u0438\u0440\u044f\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0438\u043b\u0438 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440.");
            return;
        }
        String base = "claims." + id;
        if (this.store.cfg.exists(base + ".minX")) {
            minX = this.store.cfg.getInt(base + ".minX");
            maxX = this.store.cfg.getInt(base + ".maxX");
            minZ = this.store.cfg.getInt(base + ".minZ");
            maxZ = this.store.cfg.getInt(base + ".maxZ");
        } else {
            minX = this.store.cfg.getInt(base + ".cx", 0) << 4;
            maxX = minX + 15;
            minZ = this.store.cfg.getInt(base + ".cz", 0) << 4;
            maxZ = minZ + 15;
        }
        switch (direction) {
            case "north": {
                minZ -= blocks;
                break;
            }
            case "south": {
                maxZ += blocks;
                break;
            }
            case "east": {
                maxX += blocks;
                break;
            }
            case "west": {
                minX -= blocks;
            }
        }
        long width = (long)maxX - (long)minX + 1L;
        long depth = (long)maxZ - (long)minZ + 1L;
        long oldArea = (long)(this.store.cfg.exists(base + ".minX") ? this.store.cfg.getInt(base + ".maxX") - this.store.cfg.getInt(base + ".minX") + 1 : 16) * (long)(this.store.cfg.exists(base + ".minZ") ? this.store.cfg.getInt(base + ".maxZ") - this.store.cfg.getInt(base + ".minZ") + 1 : 16);
        long newArea = width * depth;
        if (width > 256L || depth > 256L || newArea > 65536L) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0420\u0430\u0437\u043c\u0435\u0440 \u0440\u0435\u0433\u0438\u043e\u043d\u0430 \u043d\u0435 \u043c\u043e\u0436\u0435\u0442 \u043f\u0440\u0435\u0432\u044b\u0448\u0430\u0442\u044c 256\u00d7256 \u0431\u043b\u043e\u043a\u043e\u0432.");
            return;
        }
        Level level = player.getLevel();
        if (this.overlapsClaim(level, minX, maxX, minZ, maxZ, id)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0420\u0430\u0441\u0448\u0438\u0440\u0435\u043d\u0438\u0435 \u043f\u0435\u0440\u0435\u0441\u0435\u043a\u0430\u0435\u0442\u0441\u044f \u0441 \u0434\u0440\u0443\u0433\u0438\u043c \u0440\u0435\u0433\u0438\u043e\u043d\u043e\u043c.");
            return;
        }
        if (this.plugin.inSpawnProtection(level, minX, minZ) || this.plugin.inSpawnProtection(level, maxX, maxZ) || this.plugin.inSpawnProtection(level, (minX + maxX) / 2, (minZ + maxZ) / 2)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u0440\u0430\u0441\u0448\u0438\u0440\u044f\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u0432 \u0437\u0430\u0449\u0438\u0449\u0451\u043d\u043d\u0443\u044e \u0437\u043e\u043d\u0443 \u0441\u043f\u0430\u0432\u043d\u0430.");
            return;
        }
        long addedBlocks = newArea - oldArea;
        long rate = 0L;
        if (rate > 0L && addedBlocks > Long.MAX_VALUE / rate) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0421\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c \u0440\u0430\u0441\u0448\u0438\u0440\u0435\u043d\u0438\u044f \u0441\u043b\u0438\u0448\u043a\u043e\u043c \u0432\u0435\u043b\u0438\u043a\u0430.");
            return;
        }
        long price = addedBlocks * rate;
        this.store.cfg.set(base + ".minX", (Object)minX);
        this.store.cfg.set(base + ".maxX", (Object)maxX);
        this.store.cfg.set(base + ".minZ", (Object)minZ);
        this.store.cfg.set(base + ".maxZ", (Object)maxZ);
        this.store.cfg.set(base + ".world", (Object)level.getName());
        this.store.touch();
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0420\u0435\u0433\u0438\u043e\u043d \u0440\u0430\u0441\u0448\u0438\u0440\u0435\u043d \u043d\u0430 \u00a7f" + blocks + " \u00a7a\u0431\u043b\u043e\u043a\u043e\u0432 \u0432 \u0441\u0442\u043e\u0440\u043e\u043d\u0443 \u00a7f" + direction.toUpperCase(Locale.ROOT) + "\u00a7a. \u0414\u043e\u0431\u0430\u0432\u043b\u0435\u043d\u043e \u0431\u043b\u043e\u043a\u043e\u0432: \u00a7f" + addedBlocks + "\u00a7a. \u0421\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: " + NEXORARegions.money(0L) + "\u00a7a.");
    }

    private void transfer(Player player, String[] args) {
        if (args.length < 1) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg transfer <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        String id = this.claimKeyAt(player.getLevel(), player.getFloorX(), player.getFloorZ());
        if (id.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0412\u0441\u0442\u0430\u043d\u044c \u0432\u043d\u0443\u0442\u0440\u044c \u0440\u0435\u0433\u0438\u043e\u043d\u0430, \u043a\u043e\u0442\u043e\u0440\u044b\u0439 \u0445\u043e\u0447\u0435\u0448\u044c \u043f\u0435\u0440\u0435\u0434\u0430\u0442\u044c.");
            return;
        }
        if (!this.ownerOf(id).equals(player.getUniqueId().toString()) && !NEXORARegions.isAdmin((CommandSender)player)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041f\u0435\u0440\u0435\u0434\u0430\u0442\u044c \u0440\u0435\u0433\u0438\u043e\u043d \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u0435\u0433\u043e \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0438\u043b\u0438 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440.");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u043e\u043d\u043b\u0430\u0439\u043d, \u0447\u0442\u043e\u0431\u044b \u043f\u0435\u0440\u0435\u0434\u0430\u0442\u044c \u0435\u043c\u0443 \u0440\u0435\u0433\u0438\u043e\u043d.");
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0422\u044b \u0443\u0436\u0435 \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u044d\u0442\u043e\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
            return;
        }
        String base = "claims." + id;
        this.store.cfg.set(base + ".owner", (Object)target.getUniqueId().toString());
        this.store.cfg.set(base + ".ownerName", (Object)target.getName());
        this.store.cfg.remove(base + ".members." + String.valueOf(target.getUniqueId()));
        this.store.touch();
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0420\u0435\u0433\u0438\u043e\u043d \u00a7f" + this.store.cfg.getString(base + ".name", "region") + " \u00a7a\u043f\u0435\u0440\u0435\u0434\u0430\u043d \u0438\u0433\u0440\u043e\u043a\u0443 \u00a7f" + target.getName() + "\u00a7a.");
        target.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0422\u0435\u043f\u0435\u0440\u044c \u0442\u044b \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0440\u0435\u0433\u0438\u043e\u043d\u0430 \u00a7f" + this.store.cfg.getString(base + ".name", "region") + "\u00a7a.");
    }

    private void manageCoOwner(Player player, String[] args) {
        String action;
        String id = this.claimKeyAt(player.getLevel(), player.getFloorX(), player.getFloorZ());
        if (id.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0412\u0441\u0442\u0430\u043d\u044c \u0432\u043d\u0443\u0442\u0440\u044c \u0441\u0432\u043e\u0435\u0433\u043e \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
            return;
        }
        if (!this.ownerOf(id).equals(player.getUniqueId().toString()) && !NEXORARegions.isAdmin((CommandSender)player)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0423\u043f\u0440\u0430\u0432\u043b\u044f\u0442\u044c \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430\u043c\u0438 \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0438\u043b\u0438 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440.");
            return;
        }
        String base = "claims." + id + ".members";
        String string = action = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            ArrayList<String> names = new ArrayList<String>();
            for (String uuid : this.store.cfg.getSection(base).getKeys(false)) {
                names.add(this.store.cfg.getString(base + "." + uuid, uuid));
            }
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7b\u0421\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u044b \u0440\u0435\u0433\u0438\u043e\u043d\u0430: \u00a7f" + (names.isEmpty() ? "\u043d\u0435\u0442" : String.join((CharSequence)"\u00a77, \u00a7f", names)));
            return;
        }
        if (!action.equals("add") && !action.equals("remove")) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg coowner <add|remove|list> [\u0438\u0433\u0440\u043e\u043a]");
            return;
        }
        if (args.length < 2) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg coowner " + action + " <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u043e\u043d\u043b\u0430\u0439\u043d.");
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId()) || target.getUniqueId().toString().equals(this.ownerOf(id))) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430 \u0432 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u044b.");
            return;
        }
        String memberPath = base + "." + String.valueOf(target.getUniqueId());
        if (action.equals("add")) {
            if (this.store.cfg.exists(memberPath)) {
                player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e\u042d\u0442\u043e\u0442 \u0438\u0433\u0440\u043e\u043a \u0443\u0436\u0435 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446.");
                return;
            }
            if (this.store.cfg.getSection(base).getKeys(false).size() >= 10) {
                player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0412 \u043e\u0434\u043d\u043e\u043c \u0440\u0435\u0433\u0438\u043e\u043d\u0435 \u043c\u043e\u0436\u0435\u0442 \u0431\u044b\u0442\u044c \u043d\u0435 \u0431\u043e\u043b\u044c\u0448\u0435 10 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0435\u0432.");
                return;
            }
            this.store.cfg.set(memberPath, (Object)target.getName());
            this.store.touch();
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a" + target.getName() + " \u0434\u043e\u0431\u0430\u0432\u043b\u0435\u043d \u0432 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u044b \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
            target.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0422\u0435\u0431\u044f \u043d\u0430\u0437\u043d\u0430\u0447\u0438\u043b\u0438 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0435\u043c \u0440\u0435\u0433\u0438\u043e\u043d\u0430 \u00a7f" + this.store.cfg.getString("claims." + id + ".name", "region") + "\u00a7a.");
        } else {
            if (!this.store.cfg.exists(memberPath)) {
                player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u042d\u0442\u043e\u0442 \u0438\u0433\u0440\u043e\u043a \u043d\u0435 \u044f\u0432\u043b\u044f\u0435\u0442\u0441\u044f \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0435\u043c.");
                return;
            }
            this.store.cfg.remove(memberPath);
            this.store.touch();
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e" + target.getName() + " \u0431\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u0435\u0446 \u0440\u0435\u0433\u0438\u043e\u043d\u0430.");
            target.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0422\u0432\u043e\u0438 \u043f\u0440\u0430\u0432\u0430 \u0441\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u0430 \u0440\u0435\u0433\u0438\u043e\u043d\u0430 \u043e\u0442\u043e\u0437\u0432\u0430\u043d\u044b.");
        }
    }

    private void unclaim(Player player) {
        String owner;
        Level level = player.getLevel();
        String claimKey = this.claimKeyAt(level, player.getFloorX(), player.getFloorZ());
        String string = owner = claimKey.isEmpty() ? "" : this.ownerOf(claimKey);
        if (owner.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a77\u042d\u0442\u043e\u0442 \u0443\u0447\u0430\u0441\u0442\u043e\u043a \u043d\u0438\u043a\u043e\u043c\u0443 \u043d\u0435 \u043f\u0440\u0438\u043d\u0430\u0434\u043b\u0435\u0436\u0438\u0442.");
            return;
        }
        boolean mine = owner.equals(player.getUniqueId().toString());
        if (!mine && !NEXORARegions.isAdmin((CommandSender)player)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u042d\u0442\u043e \u043d\u0435 \u0442\u0432\u043e\u0439 \u0443\u0447\u0430\u0441\u0442\u043e\u043a.");
            return;
        }
        this.store.cfg.remove("claims." + claimKey);
        this.store.touch();
        long refund = 0L;
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7a\u0423\u0447\u0430\u0441\u0442\u043e\u043a \u043e\u0441\u0432\u043e\u0431\u043e\u0436\u0434\u0451\u043d." + (String)(mine && refund > 0L ? " \u0412\u043e\u0437\u0432\u0440\u0430\u0449\u0435\u043d\u043e: " + NEXORARegions.money(refund) : ""));
    }

    private void listClaims(Player player) {
        ArrayList<String> rows = new ArrayList<>();
        ConfigSection all = this.store.cfg.getSection("claims");
        for (String string : all.getKeys(false)) {
            if (!this.ownerOf(string).equals(player.getUniqueId().toString())) continue;
            String base = "claims." + string;
            if (this.store.cfg.exists(base + ".minX")) {
                rows.add(this.store.cfg.getString(base + ".name", "region") + " \u00a78[\u00a7f" + this.store.cfg.getInt(base + ".minX") + "," + this.store.cfg.getInt(base + ".minZ") + " \u00a77\u2014 \u00a7f" + this.store.cfg.getInt(base + ".maxX") + "," + this.store.cfg.getInt(base + ".maxZ") + "\u00a78]");
                continue;
            }
            rows.add(this.store.cfg.getString(base + ".world", "?") + " \u00a78(\u00a7f" + this.store.cfg.getInt(base + ".cx", 0) + "\u00a78, \u00a7f" + this.store.cfg.getInt(base + ".cz", 0) + "\u00a78)");
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a77\u0422\u0432\u043e\u0438 \u0443\u0447\u0430\u0441\u0442\u043a\u0438 (" + rows.size() + "/" + this.plugin.claimLimit(player) + "):");
        for (String string : rows) {
            player.sendMessage("\u00a78\u2022 \u00a7f" + string);
        }
        if (rows.isEmpty()) {
            player.sendMessage("\u00a77\u041f\u043e\u043a\u0430 \u043d\u0435\u0442. \u0412\u0441\u0442\u0430\u043d\u044c \u043d\u0430 \u043d\u0443\u0436\u043d\u044b\u0439 \u0443\u0447\u0430\u0441\u0442\u043e\u043a \u0438 \u043d\u0430\u043f\u0438\u0448\u0438 \u00a7e/rg claim");
        }
    }

    private void trust(Player player, String[] args) {
        if (args.length < 1) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg trust <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        this.trustTarget(player, target);
    }

    private void trustTarget(Player player, Player target) {
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0441\u0430\u043c\u043e\u0433\u043e \u0441\u0435\u0431\u044f.");
            return;
        }
        String path = "trust." + String.valueOf(player.getUniqueId()) + "." + String.valueOf(target.getUniqueId());
        if (this.store.cfg.exists(path)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e" + target.getName() + " \u00a77\u0443\u0436\u0435 \u0435\u0441\u0442\u044c \u0432 \u0441\u043f\u0438\u0441\u043a\u0435 \u0434\u043e\u0432\u0435\u0440\u0435\u043d\u043d\u044b\u0445.");
            return;
        }
        this.store.cfg.set(path, (Object)target.getName());
        this.store.touch();
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7f" + target.getName() + " \u00a7a\u043c\u043e\u0436\u0435\u0442 \u0441\u0442\u0440\u043e\u0438\u0442\u044c \u043d\u0430 \u0432\u0441\u0435\u0445 \u0442\u0432\u043e\u0438\u0445 \u0443\u0447\u0430\u0441\u0442\u043a\u0430\u0445.");
        target.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7f" + player.getName() + " \u00a7a\u0434\u0430\u043b \u0442\u0435\u0431\u0435 \u043f\u0440\u0430\u0432\u043e \u0441\u0442\u0440\u043e\u0438\u0442\u044c \u043d\u0430 \u0441\u0432\u043e\u0438\u0445 \u0443\u0447\u0430\u0441\u0442\u043a\u0430\u0445.");
    }

    private void untrust(Player player, String[] args) {
        if (args.length < 1) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7e/rg untrust <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        String section = "trust." + String.valueOf(player.getUniqueId());
        for (String id : this.store.cfg.getSection(section).getKeys(false)) {
            String name = this.store.cfg.getString(section + "." + id, "");
            if (!name.equalsIgnoreCase(args[0])) continue;
            this.untrustId(player, id);
            return;
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7c\u0422\u0430\u043a\u043e\u0433\u043e \u0438\u0433\u0440\u043e\u043a\u0430 \u043d\u0435\u0442 \u0432 \u0442\u0432\u043e\u0451\u043c \u0441\u043f\u0438\u0441\u043a\u0435 \u0434\u043e\u0432\u0435\u0440\u0435\u043d\u043d\u044b\u0445.");
    }

    private void untrustId(Player player, String id) {
        String section = "trust." + String.valueOf(player.getUniqueId());
        String name = this.store.cfg.getString(section + "." + id, id);
        if (!this.store.cfg.exists(section + "." + id)) {
            return;
        }
        this.store.cfg.remove(section + "." + id);
        this.store.touch();
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a7f" + name + " \u00a77\u0431\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u043c\u043e\u0436\u0435\u0442 \u0441\u0442\u0440\u043e\u0438\u0442\u044c \u043d\u0430 \u0442\u0432\u043e\u0438\u0445 \u0443\u0447\u0430\u0441\u0442\u043a\u0430\u0445.");
    }

    private void info(Player player) {
        String owner;
        String claimKey = this.claimKeyAt(player.getLevel(), player.getFloorX(), player.getFloorZ());
        String string = owner = claimKey.isEmpty() ? "" : this.ownerOf(claimKey);
        if (owner.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a77\u0423\u0447\u0430\u0441\u0442\u043e\u043a \u0441\u0432\u043e\u0431\u043e\u0434\u0435\u043d. \u0417\u0430\u043d\u044f\u0442\u044c: \u00a7e/rg claim");
            return;
        }
        ArrayList<String> names = new ArrayList<String>();
        for (String id : this.store.cfg.getSection("trust." + owner).getKeys(false)) {
            names.add(this.store.cfg.getString("trust." + owner + "." + id, "?"));
        }
        ArrayList<String> members = new ArrayList<String>();
        for (String uuid : this.store.cfg.getSection("claims." + claimKey + ".members").getKeys(false)) {
            members.add(this.store.cfg.getString("claims." + claimKey + ".members." + uuid, uuid));
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb \u00a77\u0420\u0435\u0433\u0438\u043e\u043d: \u00a7f" + this.store.cfg.getString("claims." + claimKey + ".name", "region"));
        player.sendMessage("\u00a77\u0425\u043e\u0437\u044f\u0438\u043d: \u00a7f" + this.store.cfg.getString("claims." + claimKey + ".ownerName", "?"));
        if (!members.isEmpty()) {
            player.sendMessage("\u00a7b\u0421\u043e\u0432\u043b\u0430\u0434\u0435\u043b\u044c\u0446\u044b: \u00a7f" + String.join((CharSequence)"\u00a77, \u00a7f", members));
        }
        if (!names.isEmpty()) {
            player.sendMessage("\u00a77\u0414\u043e\u0432\u0435\u0440\u0435\u043d\u043d\u044b\u0435: \u00a7f" + String.join((CharSequence)"\u00a77, \u00a7f", names));
        }
    }
}

