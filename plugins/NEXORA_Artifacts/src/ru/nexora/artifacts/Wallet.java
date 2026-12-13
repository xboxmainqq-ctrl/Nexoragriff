package ru.nexora.artifacts;

import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.lang.reflect.Method;
import java.util.UUID;

/** NexCoins live in NEXORA_Donate. They are reached by reflection, the same way the old shop did. */
final class Wallet {
    private final PluginBase owner;

    Wallet(PluginBase owner) {
        this.owner = owner;
    }

    private Plugin donate() {
        Plugin plugin = owner.getServer().getPluginManager().getPlugin("NEXORA_Donate");
        return plugin != null && plugin.isEnabled() ? plugin : null;
    }

    boolean available() {
        Plugin donate = donate();
        if (donate == null) {
            return false;
        }
        try {
            donate.getClass().getMethod("getNexCoins", UUID.class);
            donate.getClass().getMethod("takeNexCoins", UUID.class, long.class);
            donate.getClass().getMethod("addNexCoins", UUID.class, long.class);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** balance, or -1 when the wallet cannot be read */
    long balance(UUID id) {
        Plugin donate = donate();
        if (donate == null) {
            return -1;
        }
        try {
            Method m = donate.getClass().getMethod("getNexCoins", UUID.class);
            return ((Number) m.invoke(donate, id)).longValue();
        } catch (ReflectiveOperationException | ClassCastException | NullPointerException e) {
            return -1;
        }
    }

    boolean take(UUID id, long amount) {
        return call("takeNexCoins", id, amount);
    }

    boolean add(UUID id, long amount) {
        return call("addNexCoins", id, amount);
    }

    private boolean call(String method, UUID id, long amount) {
        Plugin donate = donate();
        if (donate == null) {
            return false;
        }
        try {
            Method m = donate.getClass().getMethod(method, UUID.class, long.class);
            return Boolean.TRUE.equals(m.invoke(donate, id, amount));
        } catch (ReflectiveOperationException e) {
            owner.getLogger().warning("NexCoin " + method + ": " + e);
            return false;
        }
    }
}
