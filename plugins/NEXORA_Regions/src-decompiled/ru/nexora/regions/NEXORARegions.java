/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.Listener
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.Position
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 */
package ru.nexora.regions;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.Listener;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import ru.nexora.regions.RegionsModule;

public final class NEXORARegions
extends PluginBase implements Listener {
    static final String PREFIX = "\u00a76\u2726 NEXORA \u0420\u0435\u0433\u0438\u043e\u043d\u044b \u00a78\u00bb ";
    private RegionsModule regions;

    public void onEnable() {
        this.saveDefaultConfig();
        this.regions = new RegionsModule(this);
        this.getServer().getPluginManager().registerEvents((Listener)this.regions, (Plugin)this);
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getLogger().info("NEXORA_Regions \u0432\u043a\u043b\u044e\u0447\u0451\u043d.");
    }

    public void onDisable() {
        if (this.regions != null) {
            this.regions.flush();
        }
    }

    private static boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof cn.nukkit.Player player) {
            cn.nukkit.plugin.Plugin donate = cn.nukkit.Server.getInstance().getPluginManager().getPlugin("NEXORA_Donate");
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

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return this.regions.handle(sender, command.getName().toLowerCase(Locale.ROOT), args);
    }

    boolean inSpawnProtection(Level level, int x, int z) {
        int radius = Math.max(0, this.getConfig().getInt("spawn-protection.radius", 16));
        if (radius == 0 || level == null) return false;
        Position spawn = level.getSpawnLocation();
        return Math.abs(x - spawn.getFloorX()) <= radius && Math.abs(z - spawn.getFloorZ()) <= radius;
    }

    boolean intersectsSpawnProtection(Level level, int minX, int maxX, int minZ, int maxZ) {
        int radius = Math.max(0, this.getConfig().getInt("spawn-protection.radius", 16));
        if (radius == 0 || level == null) return false;
        Position spawn = level.getSpawnLocation();
        int spawnMinX = spawn.getFloorX() - radius;
        int spawnMaxX = spawn.getFloorX() + radius;
        int spawnMinZ = spawn.getFloorZ() - radius;
        int spawnMaxZ = spawn.getFloorZ() + radius;
        return minX <= spawnMaxX && maxX >= spawnMinX
                && minZ <= spawnMaxZ && maxZ >= spawnMinZ;
    }

    int claimLimit(Player player) {
        return NEXORARegions.isAdmin((CommandSender)player) ? 100 : Math.max(1, this.getConfig().getInt("regions.claim-limit", 3));
    }

    static boolean isAdmin(CommandSender sender) {
        return hasUnifiedPermission(sender, "nexora.regions.admin");
    }

    static String clean(String value) {
        return value == null ? "" : value.replace("\u00a7", "").replaceAll("\\p{Cntrl}", "").trim();
    }

    static String money(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    static void choose(Player player, String title, String body, List<String> labels, IntConsumer onPick) {
        FormWindowSimple form = new FormWindowSimple(title, body);
        for (String label : labels) {
            form.addButton(new ElementButton(label));
        }
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int index = form.getResponse().getClickedButtonId();
            if (index >= 0 && index < labels.size()) {
                onPick.accept(index);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }
}

