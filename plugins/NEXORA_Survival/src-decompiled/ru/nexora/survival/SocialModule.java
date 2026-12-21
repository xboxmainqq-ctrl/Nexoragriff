/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.player.PlayerChatEvent
 *  cn.nukkit.event.player.PlayerJoinEvent
 *  cn.nukkit.event.player.PlayerQuitEvent
 *  cn.nukkit.item.Item
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerChatEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.plugin.Plugin;
import java.util.UUID;
import ru.nexora.survival.NEXORASurvival;

final class SocialModule
implements Listener {
    private final NEXORASurvival plugin;

    SocialModule(NEXORASurvival plugin) {
        this.plugin = plugin;
    }

    String rankId(UUID id) {
        return this.plugin.rankBridge().rankId(id);
    }

    String prefix(Player player) {
        return this.plugin.rankBridge().prefix(player.getUniqueId());
    }

    int homesLimit(Player player) {
        if (NEXORASurvival.isAdmin((CommandSender)player)) {
            return 100;
        }
        return this.plugin.rankBridge().homesLimit(player.getUniqueId());
    }

    private void applyDisplay(Player player) {
        player.setDisplayName(player.getName());
        String clanTag = this.plugin.clans().tag(player);
        String display = null;
        Plugin cosmetics = this.plugin.getServer().getPluginManager().getPlugin("NEXORA_Cosmetics");
        if (cosmetics != null && cosmetics.isEnabled()) {
            try {
                Object value = cosmetics.getClass()
                    .getMethod("formatDisplayName", Player.class, String.class)
                    .invoke(cosmetics, player, clanTag);
                if (value instanceof String formatted && !formatted.isBlank()) display = formatted;
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        if (display == null) {
            String rankTag = "\u00a78[\u00a7r" + this.prefix(player) + "\u00a78]";
            display = rankTag + (clanTag.isEmpty() ? "" : " " + clanTag) + " \u00a7f" + player.getName();
        }
        player.setNameTag(display);
    }

    void refreshDisplay(Player player) {
        this.applyDisplay(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.applyDisplay(player);
        event.setJoinMessage("\u00a78[\u00a7a+\u00a78] " + this.prefix(player) + " \u00a7f" + player.getName());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        event.setQuitMessage("\u00a78[\u00a7c-\u00a78] " + this.prefix(player) + " \u00a7f" + player.getName());
    }

    @EventHandler(ignoreCancelled=true)
    public void onChat(PlayerChatEvent event) {
        if (!this.plugin.getConfig().getBoolean("chat.enabled", true)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        String message = NEXORASurvival.clean(event.getMessage());
        if (message.isEmpty()) {
            return;
        }
        String clanTag = this.plugin.clans().tag(player);
        String line = null;
        Plugin cosmetics = this.plugin.getServer().getPluginManager().getPlugin("NEXORA_Cosmetics");
        if (cosmetics != null && cosmetics.isEnabled()) {
            try {
                Object value = cosmetics.getClass()
                    .getMethod("formatChat", Player.class, String.class, String.class)
                    .invoke(cosmetics, player, clanTag, message);
                if (value instanceof String formatted && !formatted.isBlank()) line = formatted;
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        if (line == null) {
            String rankTag = "\u00a78[\u00a7r" + this.prefix(player) + "\u00a78]";
            line = rankTag + (clanTag.isEmpty() ? "" : " " + clanTag) + " \u00a7f" + player.getName() + "\u00a77: \u00a7f" + message;
        }
        this.plugin.getServer().broadcastMessage(line);
    }

}
