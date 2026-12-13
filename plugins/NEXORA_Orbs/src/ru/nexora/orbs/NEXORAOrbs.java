package ru.nexora.orbs;

import cn.nukkit.Player;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The spheres of NEXORA_DonShop only work in the left hand. A right click with a sphere in the main hand
 * puts it there, so nobody has to dig through the inventory screen.
 */
public final class NEXORAOrbs extends PluginBase implements Listener {
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private String prefix;
    private boolean equipOnClick;
    private long cooldownMs;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        prefix = getConfig().getString("sphere-prefix", "nexora:o_");
        if (prefix == null || prefix.isBlank()) {
            prefix = "nexora:o_";
            getLogger().warning("Пустой sphere-prefix в config.yml; используется безопасное значение nexora:o_.");
        }
        equipOnClick = getConfig().getBoolean("equip-on-click", true);
        cooldownMs = Math.max(0, getConfig().getInt("click-cooldown-ms", 300));
        getServer().getPluginManager().registerEvents(this, (Plugin) this);
        getLogger().info("NEXORA_Orbs включён: правый клик со сферой кладёт её в левую руку.");
    }

    @Override
    public void onDisable() {
        lastClick.clear();
    }

    private boolean isSphere(Item item) {
        if (item == null || item.isNull()) {
            return false;
        }
        String id = item.getNamespaceId();
        return id != null && id.startsWith(prefix);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!equipOnClick) {
            return;
        }
        PlayerInteractEvent.Action action = event.getAction();
        if (action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR
                && action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        Item inHand = player.getInventory().getItemInHand();
        if (!isSphere(inHand)) {
            return;
        }
        // Handle the custom sphere before vanilla item use or other interaction handlers.
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long last = lastClick.get(player.getUniqueId());
        if (last != null && now - last < cooldownMs) {
            return;
        }
        lastClick.put(player.getUniqueId(), now);

        Item offhand = player.getOffhandInventory().getItem(0);
        int slot = player.getInventory().getHeldItemIndex();
        player.getOffhandInventory().setItem(0, inHand.clone());
        if (offhand == null || offhand.isNull()) {
            player.getInventory().clear(slot);
            player.sendMessage(getConfig().getString("messages.equipped", ""));
        } else {
            player.getInventory().setItem(slot, offhand.clone());
            player.sendMessage(getConfig().getString("messages.swapped", ""));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
    }
}
