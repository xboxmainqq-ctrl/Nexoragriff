package ru.nexora.artifacts;

import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Which skins each player owns. Stored in plugins/NEXORA_Artifacts/skins.yml, one list per player UUID. */
final class Wardrobe {
    private final Config config;

    Wardrobe(PluginBase plugin) {
        plugin.getDataFolder().mkdirs();
        this.config = new Config(new File(plugin.getDataFolder(), "skins.yml"), Config.YAML);
    }

    private static String key(UUID player) {
        return "players." + player;
    }

    synchronized boolean owns(UUID player, String skinId) {
        return config.getStringList(key(player)).contains(skinId);
    }

    /** false when the player already has the skin */
    synchronized boolean add(UUID player, String skinId) {
        List<String> owned = new ArrayList<>(config.getStringList(key(player)));
        if (owned.contains(skinId)) {
            return false;
        }
        owned.add(skinId);
        config.set(key(player), owned);
        config.save();
        return true;
    }

    /** false when the player did not have the skin */
    synchronized boolean remove(UUID player, String skinId) {
        List<String> owned = new ArrayList<>(config.getStringList(key(player)));
        if (!owned.remove(skinId)) {
            return false;
        }
        config.set(key(player), owned);
        config.save();
        return true;
    }

    synchronized List<String> list(UUID player) {
        return new ArrayList<>(config.getStringList(key(player)));
    }
}
