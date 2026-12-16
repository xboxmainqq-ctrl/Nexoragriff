/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.Listener
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.Location
 *  cn.nukkit.level.Position
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.Listener;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.level.Level;
import cn.nukkit.level.Location;
import cn.nukkit.level.Position;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import ru.nexora.survival.NEXORASurvival;
import ru.nexora.survival.Store;

final class TeleportModule
implements Listener {
    private final NEXORASurvival plugin;
    private final Store homes;
    private final Store warps;
    private final Map<UUID, Request> requests = new HashMap<UUID, Request>();
    private final Set<UUID> pending = new HashSet<UUID>();
    private final Map<UUID, Long> lastTeleport = new HashMap<UUID, Long>();
    private boolean warnedCombatBridge;

    TeleportModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.homes = new Store(new File(plugin.getDataFolder(), "homes.yml"));
        this.warps = new Store(new File(plugin.getDataFolder(), "warps.yml"));
    }

    void flush() {
        this.homes.flush();
        this.warps.flush();
    }

    private void savePos(Store store, String path, Player player) {
        store.cfg.set(path + ".world", (Object)player.getLevel().getName());
        store.cfg.set(path + ".x", (Object)player.getX());
        store.cfg.set(path + ".y", (Object)player.getY());
        store.cfg.set(path + ".z", (Object)player.getZ());
        store.cfg.set(path + ".yaw", (Object)player.getYaw());
        store.cfg.set(path + ".pitch", (Object)player.getPitch());
        store.touch();
    }

    private Location readPos(Store store, String path) {
        Level level;
        if (!store.cfg.exists(path + ".world")) {
            return null;
        }
        String world = store.cfg.getString(path + ".world");
        if (!this.plugin.getServer().isLevelLoaded(world)) {
            this.plugin.getServer().loadLevel(world);
        }
        if ((level = this.plugin.getServer().getLevelByName(world)) == null) {
            return null;
        }
        return new Location(store.cfg.getDouble(path + ".x"), store.cfg.getDouble(path + ".y"), store.cfg.getDouble(path + ".z"), store.cfg.getDouble(path + ".yaw"), store.cfg.getDouble(path + ".pitch"), level);
    }

    private Location spawnLocation() {
        Location saved = this.readPos(this.warps, "spawn");
        if (saved != null) {
            return saved;
        }
        Level level = this.plugin.getServer().getDefaultLevel();
        if (level == null) {
            return null;
        }
        Position safe = level.getSafeSpawn();
        return new Location(safe.x, safe.y, safe.z, 0.0, 0.0, level);
    }

    boolean inSpawnProtection(Level level, int x, int z) {
        double dz;
        if (level == null) {
            return false;
        }
        int radius = this.plugin.getConfig().getInt("teleport.spawn-protect-radius", 16);
        if (radius <= 0) {
            return false;
        }
        Location spawn = this.spawnLocation();
        if (spawn == null || spawn.getLevel() == null) {
            return false;
        }
        if (!spawn.getLevel().getName().equals(level.getName())) {
            return false;
        }
        double dx = (double)x + 0.5 - spawn.getX();
        return dx * dx + (dz = (double)z + 0.5 - spawn.getZ()) * dz <= (double)radius * (double)radius;
    }

    void sendToSpawn(Player player) {
        if (this.isInCombat(player)) {
            player.sendMessage("§6✦ NEXORA §8» §cНельзя телепортироваться на спавн во время боя.");
            return;
        }
        Location spawn = this.spawnLocation();
        if (spawn != null) {
            player.teleport(spawn);
        }
    }

    private static String key(String raw) {
        String name = raw.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}_-]", "");
        if (name.length() > 16) {
            name = name.substring(0, 16);
        }
        return name;
    }

    private List<String> keys(Store store, String path) {
        ConfigSection section = store.cfg.getSection(path);
        return new ArrayList<String>(section.getKeys(false));
    }

    /**
     * Ask NEXORA_PvP whether this player is already combat-tagged. Reflection keeps
     * Survival optional when the PvP plugin is not installed. If the bridge exists
     * but fails, fail closed so a broken integration cannot become a combat escape.
     */
    private boolean isInCombat(Player player) {
        Plugin pvp = this.plugin.getServer().getPluginManager().getPlugin("NEXORA_PvP");
        if (pvp == null || !pvp.isEnabled()) {
            return false;
        }
        try {
            Object result = pvp.getClass()
                    .getMethod("isInCombat", UUID.class)
                    .invoke(pvp, player.getUniqueId());
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            if (!this.warnedCombatBridge) {
                this.plugin.getLogger().warning("Не удалось проверить боевой режим через NEXORA_PvP; телепортация будет запрещена до исправления интеграции: " + ex.getMessage());
                this.warnedCombatBridge = true;
            }
            return true;
        }
    }

    private void teleport(Player player, Location destination, String label) {
        if (this.isInCombat(player)) {
            player.sendMessage("§6✦ NEXORA §8» §cТелепортация запрещена во время боя. Подожди окончания боевого режима.");
            return;
        }
        int warmup;
        UUID id = player.getUniqueId();
        boolean admin = NEXORASurvival.isAdmin((CommandSender)player);
        if (this.pending.contains(id)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u0430\u0446\u0438\u044f \u0443\u0436\u0435 \u0438\u0434\u0451\u0442.");
            return;
        }
        long cooldownMs = (long)this.plugin.getConfig().getInt("teleport.cooldown-seconds", 10) * 1000L;
        long left = this.lastTeleport.getOrDefault(id, 0L) + cooldownMs - System.currentTimeMillis();
        if (!admin && left > 0L) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041f\u043e\u0434\u043e\u0436\u0434\u0438 \u0435\u0449\u0451 \u00a7e" + (left / 1000L + 1L) + " \u00a7c\u0441\u0435\u043a.");
            return;
        }
        int n = warmup = admin ? 0 : this.plugin.getConfig().getInt("teleport.warmup-seconds", 3);
        if (warmup <= 0) {
            player.teleport(destination);
            this.lastTeleport.put(id, System.currentTimeMillis());
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442: \u00a7f" + label);
            return;
        }
        double sx = player.getX();
        double sy = player.getY();
        double sz = player.getZ();
        this.pending.add(id);
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442 \u0447\u0435\u0440\u0435\u0437 \u00a7e" + warmup + " \u00a77\u0441\u0435\u043a. \u041d\u0435 \u0434\u0432\u0438\u0433\u0430\u0439\u0441\u044f.");
        this.plugin.getServer().getScheduler().scheduleDelayedTask((Plugin)this.plugin, () -> {
            if (!this.pending.remove(id) || !player.isOnline()) {
                return;
            }
            // The player may have started combat by attacking someone during the warmup.
            // Recheck at execution time; damage-only cancellation covers defenders, not attackers.
            if (this.isInCombat(player)) {
                player.sendMessage("§6✦ NEXORA §8» §cТелепорт отменён: ты вступил в бой.");
                return;
            }
            double moved = Math.abs(player.getX() - sx) + Math.abs(player.getY() - sy) + Math.abs(player.getZ() - sz);
            if (moved > 1.5) {
                player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442 \u043e\u0442\u043c\u0435\u043d\u0451\u043d: \u0442\u044b \u0441\u0434\u0432\u0438\u043d\u0443\u043b\u0441\u044f \u0441 \u043c\u0435\u0441\u0442\u0430.");
                return;
            }
            player.teleport(destination);
            this.lastTeleport.put(id, System.currentTimeMillis());
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0422\u0435\u043b\u0435\u043f\u043e\u0440\u0442: \u00a7f" + label);
        }, warmup * 20);
    }

    /** Damage cancels a pending warmup so players cannot teleport safely through combat. */
    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (this.pending.remove(player.getUniqueId())) {
            player.sendMessage("§6✦ NEXORA §8» §cТелепорт отменён: ты получил урон.");
        }
    }

    boolean handle(CommandSender sender, String cmd, String[] args) {
        switch (cmd) {
            case "sethome": 
            case "home": 
            case "delhome": 
            case "homes": 
            case "spawn": 
            case "warp": 
            case "tpa": 
            case "tpaccept": 
            case "tpdeny": {
                if (!(sender instanceof Player)) {
                    sender.sendMessage("\u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
                    return true;
                }
                Player player = (Player)sender;
                this.playerCommand(player, cmd, args);
                return true;
            }
            case "setspawn": 
            case "setwarp": 
            case "delwarp": {
                this.adminCommand(sender, cmd, args);
                return true;
            }
        }
        return false;
    }

    private void playerCommand(Player player, String cmd, String[] args) {
        switch (cmd) {
            case "sethome": {
                this.setHome(player, args);
                break;
            }
            case "home": {
                this.home(player, args);
                break;
            }
            case "delhome": {
                this.delHome(player, args);
                break;
            }
            case "homes": {
                this.listHomes(player);
                break;
            }
            case "spawn": {
                Location spawn = this.spawnLocation();
                if (spawn == null) {
                    player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0421\u043f\u0430\u0432\u043d \u0435\u0449\u0451 \u043d\u0435 \u0437\u0430\u0434\u0430\u043d.");
                    break;
                }
                this.teleport(player, spawn, "\u0441\u043f\u0430\u0432\u043d");
                break;
            }
            case "warp": {
                this.warp(player, args);
                break;
            }
            case "tpa": {
                this.tpa(player, args);
                break;
            }
            case "tpaccept": {
                this.tpAccept(player);
                break;
            }
            default: {
                this.tpDeny(player);
            }
        }
    }

    private String homeBase(Player player) {
        return "homes." + String.valueOf(player.getUniqueId());
    }

    private void setHome(Player player, String[] args) {
        String name = TeleportModule.key(args.length > 0 ? args[0] : "home");
        if (name.isEmpty()) {
            name = "home";
        }
        String path = this.homeBase(player) + "." + name;
        List<String> existing = this.keys(this.homes, this.homeBase(player));
        if (!existing.contains(name) && existing.size() >= this.plugin.social().homesLimit(player)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041b\u0438\u043c\u0438\u0442 \u0434\u043e\u043c\u043e\u0432: \u00a7e" + this.plugin.social().homesLimit(player) + "\u00a7c. \u0423\u0434\u0430\u043b\u0438 \u043b\u0438\u0448\u043d\u0438\u0439: \u00a7e/delhome <\u0438\u043c\u044f>");
            return;
        }
        this.savePos(this.homes, path, player);
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0414\u043e\u043c \u00a7f" + name + " \u00a7a\u0441\u043e\u0445\u0440\u0430\u043d\u0451\u043d.");
    }

    private void home(Player player, String[] args) {
        List<String> names = this.keys(this.homes, this.homeBase(player));
        if (names.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0423 \u0442\u0435\u0431\u044f \u043d\u0435\u0442 \u0434\u043e\u043c\u043e\u0432. \u0421\u043e\u0437\u0434\u0430\u0439: \u00a7e/sethome");
            return;
        }
        if (args.length > 0) {
            this.goHome(player, TeleportModule.key(args[0]));
        } else if (names.size() == 1) {
            this.goHome(player, names.get(0));
        } else {
            ArrayList<String> labels = new ArrayList<String>();
            for (String n : names) {
                labels.add("\u00a7l" + n);
            }
            NEXORASurvival.choose(player, "\u00a7l\u00a70\u041c\u041e\u0418 \u0414\u041e\u041c\u0410", "\u00a77\u041a\u0443\u0434\u0430 \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u0438\u0440\u043e\u0432\u0430\u0442\u044c\u0441\u044f?", labels, index -> this.goHome(player, (String)names.get(index)));
        }
    }

    private void goHome(Player player, String name) {
        Location location = this.readPos(this.homes, this.homeBase(player) + "." + name);
        if (location == null) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0414\u043e\u043c \u00a7f" + name + " \u00a7c\u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d. \u0421\u043f\u0438\u0441\u043e\u043a: \u00a7e/homes");
            return;
        }
        this.teleport(player, location, "\u0434\u043e\u043c " + name);
    }

    private void delHome(Player player, String[] args) {
        if (args.length < 1) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/delhome <\u0438\u043c\u044f>");
            return;
        }
        String name = TeleportModule.key(args[0]);
        String path = this.homeBase(player) + "." + name;
        if (!this.homes.cfg.exists(path + ".world")) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0414\u043e\u043c \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d.");
            return;
        }
        this.homes.cfg.remove(path);
        this.homes.touch();
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0414\u043e\u043c \u00a7f" + name + " \u00a7a\u0443\u0434\u0430\u043b\u0451\u043d.");
    }

    private void listHomes(Player player) {
        List<String> names = this.keys(this.homes, this.homeBase(player));
        if (names.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0414\u043e\u043c\u043e\u0432 \u043f\u043e\u043a\u0430 \u043d\u0435\u0442. \u0421\u043e\u0437\u0434\u0430\u0439: \u00a7e/sethome");
            return;
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0414\u043e\u043c\u0430 (" + names.size() + "/" + this.plugin.social().homesLimit(player) + "): \u00a7f" + String.join((CharSequence)"\u00a77, \u00a7f", names));
    }

    private void warp(Player player, String[] args) {
        List<String> names = this.keys(this.warps, "warps");
        if (names.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0412\u0430\u0440\u043f\u043e\u0432 \u043f\u043e\u043a\u0430 \u043d\u0435\u0442.");
            return;
        }
        if (args.length > 0) {
            this.goWarp(player, TeleportModule.key(args[0]));
            return;
        }
        ArrayList<String> labels = new ArrayList<String>();
        for (String n : names) {
            labels.add("\u00a7l" + n);
        }
        NEXORASurvival.choose(player, "\u00a7l\u00a70\u0412\u0410\u0420\u041f\u042b", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u043c\u0435\u0441\u0442\u043e:", labels, index -> this.goWarp(player, (String)names.get(index)));
    }

    private void goWarp(Player player, String name) {
        Location location = this.readPos(this.warps, "warps." + name);
        if (location == null) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0412\u0430\u0440\u043f \u00a7f" + name + " \u00a7c\u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d. \u0421\u043f\u0438\u0441\u043e\u043a: \u00a7e/warp");
            return;
        }
        this.teleport(player, location, "\u0432\u0430\u0440\u043f " + name);
    }

    private void adminCommand(CommandSender sender, String cmd, String[] args) {
        if (!NEXORASurvival.isAdmin(sender)) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return;
        }
        switch (cmd) {
            case "setspawn": {
                if (!(sender instanceof Player)) {
                    sender.sendMessage("\u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
                    return;
                }
                Player player = (Player)sender;
                this.savePos(this.warps, "spawn", player);
                this.warps.flush();
                player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0421\u043f\u0430\u0432\u043d \u0441\u043e\u0445\u0440\u0430\u043d\u0451\u043d.");
                break;
            }
            case "setwarp": {
                String name;
                if (!(sender instanceof Player)) {
                    sender.sendMessage("\u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
                    return;
                }
                Player player = (Player)sender;
                String string = name = args.length > 0 ? TeleportModule.key(args[0]) : "";
                if (name.isEmpty()) {
                    player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/setwarp <\u0438\u043c\u044f>");
                    return;
                }
                this.savePos(this.warps, "warps." + name, player);
                this.warps.flush();
                player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0412\u0430\u0440\u043f \u00a7f" + name + " \u00a7a\u0441\u043e\u0437\u0434\u0430\u043d.");
                break;
            }
            default: {
                String name;
                String string = name = args.length > 0 ? TeleportModule.key(args[0]) : "";
                if (name.isEmpty() || !this.warps.cfg.exists("warps." + name + ".world")) {
                    sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0412\u0430\u0440\u043f \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: \u00a7e/delwarp <\u0438\u043c\u044f>");
                    return;
                }
                this.warps.cfg.remove("warps." + name);
                this.warps.touch();
                this.warps.flush();
                sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0412\u0430\u0440\u043f \u00a7f" + name + " \u00a7a\u0443\u0434\u0430\u043b\u0451\u043d.");
            }
        }
    }

    private void tpa(Player player, String[] args) {
        if (args.length < 1) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/tpa <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[0]);
        if (target == null || !target.isOnline()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041a \u0441\u0435\u0431\u0435 \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u0438\u0440\u043e\u0432\u0430\u0442\u044c\u0441\u044f \u043d\u0435 \u043d\u0443\u0436\u043d\u043e.");
            return;
        }
        int seconds = this.plugin.getConfig().getInt("teleport.tpa-timeout-seconds", 60);
        this.requests.put(target.getUniqueId(), new Request(player.getUniqueId(), System.currentTimeMillis() + (long)seconds * 1000L));
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0417\u0430\u043f\u0440\u043e\u0441 \u043e\u0442\u043f\u0440\u0430\u0432\u043b\u0435\u043d \u0438\u0433\u0440\u043e\u043a\u0443 \u00a7f" + target.getName() + "\u00a7a.");
        target.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7f" + player.getName() + " \u00a77\u0445\u043e\u0447\u0435\u0442 \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u0438\u0440\u043e\u0432\u0430\u0442\u044c\u0441\u044f \u043a \u0442\u0435\u0431\u0435. \u00a7a/tpaccept \u00a77\u0438\u043b\u0438 \u00a7c/tpdeny \u00a78(" + seconds + " \u0441\u0435\u043a.)");
    }

    private void tpAccept(Player me) {
        Request request = this.requests.remove(me.getUniqueId());
        if (request == null || request.expires() < System.currentTimeMillis()) {
            me.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0410\u043a\u0442\u0438\u0432\u043d\u044b\u0445 \u0437\u0430\u043f\u0440\u043e\u0441\u043e\u0432 \u043d\u0435\u0442.");
            return;
        }
        Player from = (Player)this.plugin.getServer().getOnlinePlayers().get(request.from());
        if (from == null || !from.isOnline()) {
            me.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u0443\u0436\u0435 \u0432\u044b\u0448\u0435\u043b \u0438\u0437 \u0438\u0433\u0440\u044b.");
            return;
        }
        me.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0417\u0430\u043f\u0440\u043e\u0441 \u043f\u0440\u0438\u043d\u044f\u0442.");
        Location here = new Location(me.getX(), me.getY(), me.getZ(), me.getYaw(), me.getPitch(), me.getLevel());
        this.teleport(from, here, "\u043a \u0438\u0433\u0440\u043e\u043a\u0443 " + me.getName());
    }

    private void tpDeny(Player me) {
        Request request = this.requests.remove(me.getUniqueId());
        if (request == null || request.expires() < System.currentTimeMillis()) {
            me.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0410\u043a\u0442\u0438\u0432\u043d\u044b\u0445 \u0437\u0430\u043f\u0440\u043e\u0441\u043e\u0432 \u043d\u0435\u0442.");
            return;
        }
        me.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0417\u0430\u043f\u0440\u043e\u0441 \u043e\u0442\u043a\u043b\u043e\u043d\u0451\u043d.");
        Player from = (Player)this.plugin.getServer().getOnlinePlayers().get(request.from());
        if (from != null) {
            from.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c" + me.getName() + " \u043e\u0442\u043a\u043b\u043e\u043d\u0438\u043b \u0442\u0432\u043e\u0439 \u0437\u0430\u043f\u0440\u043e\u0441.");
        }
    }

    private record Request(UUID from, long expires) {
    }
}

