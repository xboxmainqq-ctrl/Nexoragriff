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
        int refreshTicks = Math.max(20, getConfig().getInt("refresh-ticks", 20));
        getServer().getScheduler().scheduleRepeatingTask((Plugin) this, hud::refreshAll, refreshTicks);
        if ("rgb".equalsIgnoreCase(getConfig().getString("title-mode", "rgb"))) {
            int rgbTicks = Math.max(5, getConfig().getInt("rgb-ticks", 10));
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
