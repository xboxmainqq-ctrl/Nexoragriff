package ru.nexora.menus;

import cn.nukkit.Player;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Talks to NEXORA_PvP (kits) and NEXORA_Survival (homes, warps, balance) by reflection, so the two plugins do not need
 * each other to compile. Every call returns null when Survival is missing or too old to have the method.
 */
final class Survival {
    private final NexoraMenus plugin;
    private boolean warned;

    Survival(NexoraMenus plugin) {
        this.plugin = plugin;
    }

    boolean available() {
        return target() != null;
    }

    private Plugin target() {
        Plugin survival = plugin.getServer().getPluginManager().getPlugin("NEXORA_Survival");
        return survival != null && survival.isEnabled() ? survival : null;
    }

    private Plugin pvpTarget() {
        Plugin pvp = plugin.getServer().getPluginManager().getPlugin("NEXORA_PvP");
        return pvp != null && pvp.isEnabled() ? pvp : null;
    }

    private Object callPvp(String method, Class<?>[] types, Object... args) {
        Plugin pvp = pvpTarget();
        if (pvp == null) return null;
        try {
            return pvp.getClass().getMethod(method, types).invoke(pvp, args);
        } catch (ReflectiveOperationException | RuntimeException error) {
            plugin.getLogger().warning("Не удалось вызвать NEXORA_PvP." + method + ": " + error);
            return null;
        }
    }

    private Object call(String method, Class<?>[] types, Object... args) {
        Plugin survival = target();
        if (survival == null) {
            return null;
        }
        try {
            Method m = survival.getClass().getMethod(method, types);
            return m.invoke(survival, args);
        } catch (NoSuchMethodException missing) {
            if (!warned) {
                warned = true;
                plugin.getLogger().warning("NEXORA_Survival слишком старый: нет метода " + method
                        + ". Обнови NEXORA_Survival до версии с поддержкой меню.");
            }
            return null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            plugin.getLogger().warning("Не удалось вызвать NEXORA_Survival." + method + ": " + error);
            return null;
        }
    }

    /** Kits with their state for this player (see KitModule.menuRows in NEXORA_PvP). */
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> kits(Player player) {
        Object result = callPvp("menuKits", new Class<?>[]{Player.class}, player);
        return result instanceof List<?> ? (List<Map<String, Object>>) result : null;
    }

    @SuppressWarnings("unchecked")
    List<Item> kitItems(String id) {
        Object result = callPvp("menuKitItems", new Class<?>[]{String.class}, id);
        return result instanceof List<?> ? (List<Item>) result : null;
    }

    boolean claimKit(Player player, String id) {
        return Boolean.TRUE.equals(callPvp("menuClaimKit", new Class<?>[]{Player.class, String.class}, player, id));
    }

    @SuppressWarnings("unchecked")
    List<String> homes(Player player) {
        Object result = call("menuHomes", new Class<?>[]{Player.class}, player);
        return result instanceof List<?> ? (List<String>) result : null;
    }

    int homesLimit(Player player) {
        Object result = call("menuHomesLimit", new Class<?>[]{Player.class}, player);
        return result instanceof Number number ? number.intValue() : 0;
    }

    @SuppressWarnings("unchecked")
    List<String> warps() {
        Object result = call("menuWarps", new Class<?>[]{});
        return result instanceof List<?> ? (List<String>) result : null;
    }

    /** Coins of the player, or -1 if unknown. */
    long balance(UUID id) {
        Object result = call("getBalance", new Class<?>[]{UUID.class}, id);
        return result instanceof Number number ? number.longValue() : -1L;
    }
}
