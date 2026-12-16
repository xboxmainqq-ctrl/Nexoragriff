package ru.nexora.pvp;

import cn.nukkit.Player;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.projectile.EntityEnderPearl;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.ProjectileLaunchEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class PearlModule implements Listener {
    private final NEXORAPvP plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    PearlModule(NEXORAPvP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPearlLaunch(ProjectileLaunchEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof EntityEnderPearl)) {
            return;
        }

        Entity shooter = event.getShooter();
        if (!(shooter instanceof Player player)) {
            return;
        }

        // Ender pearls are a direct teleport route and must not bypass combat-tag.
        if (this.plugin.isInCombat(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendTip("§c✖ §fЭндер-жемчуг запрещён во время боя");
            return;
        }

        int cooldownSeconds = Math.max(0, this.plugin.getConfig().getInt("ender-pearl.cooldown-seconds", 15));
        if (cooldownSeconds == 0) {
            return;
        }

        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        long until = this.cooldowns.getOrDefault(id, 0L);
        if (until > now) {
            int remaining = (int) Math.ceil((until - now) / 1000.0);
            event.setCancelled(true);
            player.sendTip("§d✦ §fЭндер-жемчуг перезаряжается: §d" + remaining + "с");
            return;
        }

        this.cooldowns.put(id, now + cooldownSeconds * 1000L);
        player.sendTip("§d✦ §fЭндер-жемчуг использован §8• §7КД §d" + cooldownSeconds + "с");
    }

    public void tick() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : this.cooldowns.entrySet().toArray(new Map.Entry[0])) {
            UUID id = entry.getKey();
            long remaining = entry.getValue() - now;
            Player player = this.plugin.getServer().getPlayer(id).orElse(null);

            if (remaining <= 0L) {
                this.cooldowns.remove(id);
                if (player != null) {
                    player.sendTip("§a✓ Эндер-жемчуг готов к использованию");
                }
            } else if (player != null) {
                int seconds = (int) Math.ceil(remaining / 1000.0);
                player.sendTip("§d✦ §fЭндер-жемчуг §8┃ §d" + seconds + "с");
            }
        }
    }

}
