package ru.nexora.scoreboard;

import cn.nukkit.Player;
import cn.nukkit.event.Listener;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

public final class NEXORAScoreboard extends PluginBase {
    private HudModule hud;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        hud = new HudModule(this);
        getServer().getPluginManager().registerEvents((Listener) hud, (Plugin) this);
        // Rebuilding a Bedrock sidebar sends a burst of scoreboard packets. Keep refreshes at least 2 seconds apart.
        int refreshTicks = Math.max(40, getConfig().getInt("refresh-ticks", 40));
        getServer().getScheduler().scheduleRepeatingTask((Plugin) this, hud::refreshAll, refreshTicks);
        // RGB animation recreates the entire scoreboard objective. It is opt-in and deliberately slow
        // to avoid repeatedly bursting packets to Bedrock clients on the main server thread.
        if (getConfig().getBoolean("title-animation.enabled", false)
                && "rgb".equalsIgnoreCase(getConfig().getString("title-mode", "rgb"))) {
            int rgbTicks = Math.max(100, getConfig().getInt("rgb-ticks", 100));
            getServer().getScheduler().scheduleRepeatingTask((Plugin) this, hud::animateTitles, rgbTicks);
        }
        for (Player player : getServer().getOnlinePlayers().values()) {
            hud.show(player);
        }
        getLogger().info("NEXORA_Scoreboard включён: обычный HUD и отдельный PvP-режим.");
    }

    @Override
    public void onDisable() {
        if (hud != null) {
            hud.close();
        }
    }
}
