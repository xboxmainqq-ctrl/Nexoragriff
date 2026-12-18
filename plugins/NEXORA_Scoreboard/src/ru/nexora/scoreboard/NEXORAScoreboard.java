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
        for (Player player : getServer().getOnlinePlayers().values()) {
            hud.show(player);
        }
        getLogger().info("NEXORA_Scoreboard включён: только боковой скорборд.");
    }

    @Override
    public void onDisable() {
        if (hud != null) {
            hud.close();
        }
    }
}
