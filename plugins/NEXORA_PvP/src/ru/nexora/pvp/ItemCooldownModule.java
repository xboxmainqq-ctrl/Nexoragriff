package ru.nexora.pvp;

import cn.nukkit.Player;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerItemConsumeEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.item.Item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Consumption cooldowns that apply only while the player is combat-tagged. */
final class ItemCooldownModule implements Listener {
    private static final int GOLDEN_APPLE_ID = 322;
    private static final int CHORUS_FRUIT_ID = 432;
    private static final int ENCHANTED_GOLDEN_APPLE_ID = 466;

    private final NEXORAPvP plugin;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    ItemCooldownModule(NEXORAPvP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        if (event.isCancelled()) return;

        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (!plugin.isInCombat(playerId)) return;

        Item item = event.getItem();
        int itemId = item.getId();
        int meta = item.getDamage();

        String key;
        String displayName;
        int seconds;
        if (itemId == ENCHANTED_GOLDEN_APPLE_ID || (itemId == GOLDEN_APPLE_ID && meta == 1)) {
            key = "enchanted_golden_apple";
            displayName = "Зачарованное золотое яблоко";
            seconds = Math.max(0, plugin.getConfig().getInt("pvp-item-cooldowns.enchanted-golden-apple-seconds", 60));
        } else if (itemId == GOLDEN_APPLE_ID) {
            key = "golden_apple";
            displayName = "Золотое яблоко";
            seconds = Math.max(0, plugin.getConfig().getInt("pvp-item-cooldowns.golden-apple-seconds", 15));
        } else if (itemId == CHORUS_FRUIT_ID) {
            // Chorus fruit teleports the player and therefore cannot be consumed in combat.
            event.setCancelled(true);
            player.sendTip("§c✖ §fПлод хоруса запрещён во время боя");
            return;
        } else {
            return;
        }

        if (seconds == 0) return;

        long now = System.currentTimeMillis();
        Map<String, Long> playerCooldowns = cooldowns.computeIfAbsent(playerId, ignored -> new HashMap<>());
        long until = playerCooldowns.getOrDefault(key, 0L);
        if (until > now) {
            int remaining = (int) Math.ceil((until - now) / 1000.0);
            event.setCancelled(true);
            player.sendTip("§c✖ §f" + displayName + " будет доступно через §e" + remaining + "с");
            return;
        }

        playerCooldowns.put(key, now + seconds * 1000L);
        player.sendTip("§a✓ §f" + displayName + " использовано §8• §7КД §e" + seconds + "с");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cooldowns.remove(event.getPlayer().getUniqueId());
    }
}
