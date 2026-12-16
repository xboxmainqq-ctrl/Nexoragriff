package ru.nexora.pvp;

import cn.nukkit.Player;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.item.Item;
import cn.nukkit.item.enchantment.Enchantment;
import cn.nukkit.level.GameRule;
import cn.nukkit.utils.BossBarColor;
import cn.nukkit.utils.DummyBossBar;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.lang.reflect.Method;

final class CombatModule implements Listener {
    private final long combatMillis;
    private static final String BAR_TITLE = "§l§d⚔ NEXORA §8» §cБОЕВОЙ РЕЖИМ";
    private final NEXORAPvP plugin;
    private final Store store;
    private final Map<UUID, Long> taggedUntil = new HashMap<>();
    private final Map<UUID, UUID> lastDamager = new HashMap<>();
    private final Map<UUID, UUID> combatOpponent = new HashMap<>();
    private final Map<UUID, DummyBossBar> bossBars = new HashMap<>();
    private final Map<UUID, Integer> bossBarTicks = new HashMap<>();

    CombatModule(NEXORAPvP plugin) {
        this.plugin = plugin;
        this.combatMillis = Math.max(1, plugin.getConfig().getInt("combat.duration-seconds", 30)) * 1000L;
        this.store = new Store(new File(plugin.getDataFolder(), "pvp.yml"));
    }

    void flush() {
        this.store.flush();
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || event.isCancelled()) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        long until = System.currentTimeMillis() + this.combatMillis;
        this.taggedUntil.put(attacker.getUniqueId(), until);
        this.taggedUntil.put(victim.getUniqueId(), until);
        this.lastDamager.put(victim.getUniqueId(), attacker.getUniqueId());
        this.linkCombatOpponents(attacker.getUniqueId(), victim.getUniqueId());
        this.updateCombatBar(attacker, until);
        this.updateCombatBar(victim, until);
    }

    /**
     * Keep the combat-opponent relation symmetric when either player changes targets.
     * Without unlinking previous partners, a stale opponent could receive a false
     * combat-logout kill when the other player leaves.
     */
    private void linkCombatOpponents(UUID first, UUID second) {
        this.unlinkCombatOpponent(first);
        this.unlinkCombatOpponent(second);
        this.combatOpponent.put(first, second);
        this.combatOpponent.put(second, first);
    }

    private void unlinkCombatOpponent(UUID id) {
        UUID previous = this.combatOpponent.remove(id);
        if (previous != null && id.equals(this.combatOpponent.get(previous))) {
            this.combatOpponent.remove(previous);
        }
    }

    /** Remove stale kill-credit references when an attacker dies, quits, or leaves combat. */
    private void clearLastDamagerReferences(UUID attackerId) {
        for (Map.Entry<UUID, UUID> entry : this.lastDamager.entrySet().toArray(new Map.Entry[0])) {
            if (attackerId.equals(entry.getValue())) {
                this.lastDamager.remove(entry.getKey());
            }
        }
    }

    /**
     * Resolve direct melee hits and projectile hits to the player who caused them.
     * Reflection keeps compatibility with Nukkit-MOT projectile subclasses that expose
     * either getShooter() or getOwner().
     */
    private Player resolveAttacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        for (String methodName : new String[]{"getShooter", "getOwner"}) {
            try {
                Method method = damager.getClass().getMethod(methodName);
                Object owner = method.invoke(damager);
                if (owner instanceof Player player) {
                    return player;
                }
            } catch (ReflectiveOperationException ignored) {
                // Try the next supported projectile owner accessor.
            }
        }
        return null;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        UUID victimId = victim.getUniqueId();
        UUID attackerId = this.lastDamager.remove(victimId);
        this.increment(victimId, "deaths");
        this.clearLastDamagerReferences(victimId);
        if (attackerId != null && !attackerId.equals(victimId)) {
            this.increment(attackerId, "kills");
            Player attacker = this.plugin.getServer().getPlayer(attackerId).orElse(null);
            if (attacker != null) {
                attacker.sendMessage(NEXORAPvP.PREFIX + "§aУбийство засчитано. §7Всего: §f" + this.stat(attackerId, "kills"));
            }
        }
        UUID opponentId = this.combatOpponent.remove(victimId);
        if (opponentId != null && victimId.equals(this.combatOpponent.get(opponentId))) {
            this.combatOpponent.remove(opponentId);
        }
        this.taggedUntil.remove(victimId);
        this.lastDamager.remove(victimId);
        this.hideCombatBar(victimId);
        this.store.touch();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (this.isTagged(id)) {
            this.applyCombatLogoutPenalty(player);
            this.increment(id, "deaths");
            UUID opponentId = this.combatOpponent.get(id);
            if (opponentId != null && !opponentId.equals(id)) {
                this.increment(opponentId, "kills");
                Player opponent = this.plugin.getServer().getPlayer(opponentId).orElse(null);
                if (opponent != null) {
                    opponent.sendMessage(NEXORAPvP.PREFIX + "§a" + player.getName() + " §7вышел во время боя. Убийство засчитано.");
                }
            }
            this.plugin.getServer().broadcastMessage(NEXORAPvP.PREFIX + "§c" + player.getName() + " §7вышел во время боя и получил смерть.");
            this.store.touch();
        }
        UUID opponentId = this.combatOpponent.remove(id);
        if (opponentId != null && id.equals(this.combatOpponent.get(opponentId))) {
            this.combatOpponent.remove(opponentId);
        }
        this.taggedUntil.remove(id);
        this.lastDamager.remove(id);
        this.clearLastDamagerReferences(id);
        this.hideCombatBar(id);
    }

    /**
     * Apply the inventory part of a normal death while the quitting player is
     * still attached to the world. PlayerQuitEvent is too late to run the
     * server's normal death pipeline, so mirror its keep-inventory and
     * entity-drops game rules here.
     */
    private void applyCombatLogoutPenalty(Player player) {
        if (player.getLevel() == null
                || player.getLevel().getGameRules().getBoolean(GameRule.KEEP_INVENTORY)) {
            return;
        }

        // doEntityDrops controls whether items appear in the world, not whether
        // the player loses them on death. Always clear inventory when keepInventory is off.
        if (player.getLevel().getGameRules().getBoolean(GameRule.DO_ENTITY_DROPS)) {
            for (Item item : player.getDrops()) {
                if (item != null && !item.isNull()
                        && !item.hasEnchantment(Enchantment.ID_VANISHING_CURSE)) {
                    player.getLevel().dropItem(player, item.clone(), null, true, 40);
                }
            }
        }

        if (player.getInventory() != null) {
            player.getInventory().clearAll();
        }
        if (player.getUIInventory() != null) {
            player.getUIInventory().clearAll();
        }
    }

    void tick() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : this.taggedUntil.entrySet().toArray(new Map.Entry[0])) {
            UUID id = entry.getKey();
            long remaining = entry.getValue() - now;
            Player player = this.plugin.getServer().getPlayer(id).orElse(null);
            if (remaining <= 0L) {
                this.taggedUntil.remove(id);
                this.lastDamager.remove(id);
                this.clearLastDamagerReferences(id);
                UUID opponentId = this.combatOpponent.remove(id);
                if (opponentId != null && id.equals(this.combatOpponent.get(opponentId))) {
                    this.combatOpponent.remove(opponentId);
                }
                this.hideCombatBar(id);
                if (player != null) {
                    player.sendTip("§a✓ Боевой режим завершён");
                }
            } else if (player != null) {
                this.updateCombatBar(player, entry.getValue());
                int barTicks = this.bossBarTicks.getOrDefault(id, 0) + 1;
                if (barTicks >= 5) {
                    DummyBossBar bar = this.bossBars.get(id);
                    if (bar != null) {
                        bar.updateBossEntityPosition();
                    }
                    barTicks = 0;
                }
                this.bossBarTicks.put(id, barTicks);
            }
        }
    }

    private void updateCombatBar(Player player, long until) {
        UUID id = player.getUniqueId();
        long remaining = Math.max(0L, until - System.currentTimeMillis());
        int seconds = (int) ((remaining + 999L) / 1000L);
        float progress = Math.max(0.0f, Math.min(100.0f, remaining * 100.0f / this.combatMillis));
        String title = BAR_TITLE + " §8┃ §f" + seconds + " сек.";
        DummyBossBar bar = this.bossBars.get(id);
        if (bar == null) {
            bar = new DummyBossBar.Builder(player)
                    .text(title)
                    .length(progress)
                    .color(BossBarColor.PURPLE)
                    .build();
            this.bossBars.put(id, bar);
            this.bossBarTicks.put(id, 0);
            bar.create();
        } else {
            bar.setText(title);
            bar.setLength(progress);
        }
    }

    private void hideCombatBar(UUID id) {
        DummyBossBar bar = this.bossBars.remove(id);
        this.bossBarTicks.remove(id);
        if (bar != null) {
            bar.destroy();
        }
    }

    boolean isTagged(UUID id) {
        return this.taggedUntil.getOrDefault(id, 0L) > System.currentTimeMillis();
    }

    private void increment(UUID id, String key) {
        String path = "players." + id + "." + key;
        this.store.cfg.set(path, this.store.cfg.getInt(path, 0) + 1);
        this.store.touch();
    }

    int kills(UUID id) {
        return this.stat(id, "kills");
    }

    int deaths(UUID id) {
        return this.stat(id, "deaths");
    }

    int combatSeconds(UUID id) {
        long remaining = this.taggedUntil.getOrDefault(id, 0L) - System.currentTimeMillis();
        return remaining <= 0L ? 0 : (int) ((remaining + 999L) / 1000L);
    }

    void close() {
        for (UUID id : this.bossBars.keySet().toArray(new UUID[0])) {
            this.hideCombatBar(id);
        }
    }

    private int stat(UUID id, String key) {
        return this.store.cfg.getInt("players." + id + "." + key, 0);
    }
}
