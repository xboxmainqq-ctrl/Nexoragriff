package ru.nexora.survival;

import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Synchronous compatibility facade for the legacy Survival shop.
 * All persistence and transaction safety remain in NEXORA_DATA.
 */
final class EconomyBridge {
    private final NEXORASurvival plugin;
    private final EconomyService service;

    EconomyBridge(NEXORASurvival plugin) {
        this.plugin = plugin;
        NEXORAAPI api = NEXORAAPI.getInstance();
        if (api == null) {
            throw new IllegalStateException("NEXORA_API is not initialized");
        }
        this.service = api.getServiceManager().get(EconomyService.class)
                .orElseThrow(() -> new IllegalStateException("EconomyService is not registered; enable NEXORA_DATA first"));
    }

    long balance(UUID playerId) {
        try {
            return service.getBalance(playerId).toCompletableFuture().get(5, TimeUnit.SECONDS)
                    .longValueExact();
        } catch (Exception exception) {
            plugin.getLogger().error("Could not read economy balance for " + playerId, exception);
            return 0L;
        }
    }

    void deposit(UUID playerId, long amount) {
        if (amount <= 0L) return;
        try {
            service.deposit(playerId, BigDecimal.valueOf(amount), "Survival integration")
                    .toCompletableFuture().get(5, TimeUnit.SECONDS);
        } catch (Exception exception) {
            plugin.getLogger().error("Could not deposit economy funds for " + playerId, exception);
        }
    }

    boolean withdraw(UUID playerId, long amount) {
        if (amount <= 0L) return false;
        try {
            service.withdraw(playerId, BigDecimal.valueOf(amount), "Покупка в магазине Survival")
                    .toCompletableFuture().get(5, TimeUnit.SECONDS);
            return true;
        } catch (Exception exception) {
            return false;
        }
    }
}
