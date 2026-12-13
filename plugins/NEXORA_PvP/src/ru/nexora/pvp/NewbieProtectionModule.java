package ru.nexora.pvp;

import cn.nukkit.Player;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class NewbieProtectionModule implements Listener {
    private static final long PROTECTION_MILLIS = 15L * 60L * 1000L;
    private final NEXORAPvP plugin;
    private final Store store;
    private final Map<UUID, Long> protectedUntil = new HashMap<>();

    NewbieProtectionModule(NEXORAPvP plugin) {
        this.plugin = plugin;
        this.store = new Store(new File(plugin.getDataFolder(), "newbies.yml"));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        String path = "players." + id + ".protected-until";
        long until = this.store.cfg.getLong(path, 0L);
        if (until <= 0L && !player.hasPlayedBefore()) {
            until = System.currentTimeMillis() + PROTECTION_MILLIS;
            this.store.cfg.set(path, until);
            this.store.touch();
            this.store.flush();
            player.sendMessage(NEXORAPvP.PREFIX + "§aЗащита новичка активирована на 15 минут. §7Ты не можешь атаковать игроков и получать от них урон.");
        } else if (until <= 0L) {
            this.store.cfg.set(path, 0L);
            this.store.touch();
            this.store.flush();
        } else if (until > System.currentTimeMillis()) {
            player.sendMessage(NEXORAPvP.PREFIX + "§aЗащита новичка: §f" + seconds(until - System.currentTimeMillis()) + " сек.");
        }
        if (until > System.currentTimeMillis()) {
            this.protectedUntil.put(id, until);
        } else {
            this.protectedUntil.remove(id);
        }
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean attackerProtected = this.isProtected(attacker.getUniqueId(), now);
        boolean victimProtected = this.isProtected(victim.getUniqueId(), now);
        if (attackerProtected || victimProtected) {
            event.setCancelled(true);
            if (attackerProtected) {
                attacker.sendTip("§eЗащита новичка: атаковать игроков нельзя");
            }
            if (victimProtected) {
                victim.sendTip("§aЗащита новичка: урон от игроков заблокирован");
            }
        }
    }

    private boolean isProtected(UUID id, long now) {
        Long until = this.protectedUntil.get(id);
        if (until == null || until <= now) {
            this.protectedUntil.remove(id);
            return false;
        }
        return true;
    }

    private Player resolveAttacker(cn.nukkit.entity.Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        for (String methodName : new String[]{"getShooter", "getOwner"}) {
            try {
                Object owner = damager.getClass().getMethod(methodName).invoke(damager);
                if (owner instanceof Player player) {
                    return player;
                }
            } catch (ReflectiveOperationException ignored) {
                // Try another projectile owner accessor.
            }
        }
        return null;
    }

    private static long seconds(long millis) {
        return (millis + 999L) / 1000L;
    }

    void flush() {
        this.store.flush();
    }
}
