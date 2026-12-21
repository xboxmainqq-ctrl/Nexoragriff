package ru.nexora.survival;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Non-blocking bridge to NEXORA_DATA. */
final class EconomyBridge {
    private static final long CACHE_TTL_MS = 3000L;
    private final NEXORASurvival plugin;
    private final EconomyService service;
    private final ConcurrentHashMap<UUID, Long> balances = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Long> loadedAt = new ConcurrentHashMap<>();
    private final java.util.Set<UUID> loading = ConcurrentHashMap.newKeySet();

    EconomyBridge(NEXORASurvival plugin) {
        this.plugin = plugin;
        NEXORAAPI api = NEXORAAPI.getInstance();
        if (api == null) throw new IllegalStateException("NEXORA_API is not initialized");
        this.service = api.getServiceManager().get(EconomyService.class)
                .orElseThrow(() -> new IllegalStateException("EconomyService is not registered; enable NEXORA_DATA first"));
    }

    /** Compatibility accessor: returns cached funds and refreshes them asynchronously. */
    long balance(UUID playerId) {
        return balance(playerId, null);
    }

    /** Returns cached funds immediately and refreshes the cache asynchronously. */
    long balance(UUID playerId, Runnable onUpdated) {
        long now = System.currentTimeMillis();
        Long last = loadedAt.get(playerId);
        if ((last == null || now - last >= CACHE_TTL_MS) && loading.add(playerId)) {
            service.getBalance(playerId).whenComplete((value, error) -> {
                if (error == null && value != null) {
                    try {
                        balances.put(playerId, value.longValueExact());
                        loadedAt.put(playerId, System.currentTimeMillis());
                    } catch (ArithmeticException exception) {
                        plugin.getLogger().error("Invalid economy balance for " + playerId, exception);
                    }
                } else if (error != null) plugin.getLogger().error("Could not read economy balance for " + playerId, error);
                loading.remove(playerId);
                if (onUpdated != null) runMain(onUpdated);
            });
        }
        return balances.getOrDefault(playerId, 0L);
    }

    void withdraw(UUID playerId, long amount, Consumer<Boolean> callback) {
        if (amount <= 0L) {
            runMain(() -> callback.accept(false));
            return;
        }
        service.withdraw(playerId, BigDecimal.valueOf(amount), "Покупка в магазине Survival")
                .whenComplete((transaction, error) -> runMain(() -> {
                    if (error == null && transaction != null) {
                        try {
                            balances.put(playerId, transaction.balanceAfter().longValueExact());
                            loadedAt.put(playerId, System.currentTimeMillis());
                            callback.accept(true);
                        } catch (ArithmeticException exception) {
                            loadedAt.remove(playerId);
                            plugin.getLogger().error("Invalid balance after withdrawal for " + playerId, exception);
                            callback.accept(true);
                        }
                    } else {
                        loadedAt.remove(playerId);
                        if (error != null) plugin.getLogger().warning("Economy withdrawal failed for " + playerId + ": " + error.getMessage());
                        callback.accept(false);
                    }
                }));
    }

    void deposit(UUID playerId, long amount) {
        if (amount <= 0L) return;
        service.deposit(playerId, BigDecimal.valueOf(amount), "Survival integration")
                .whenComplete((transaction, error) -> {
                    if (error == null && transaction != null) {
                        try {
                            balances.put(playerId, transaction.balanceAfter().longValueExact());
                            loadedAt.put(playerId, System.currentTimeMillis());
                        } catch (ArithmeticException exception) {
                            loadedAt.remove(playerId);
                        }
                    } else {
                        loadedAt.remove(playerId);
                        if (error != null) plugin.getLogger().error("Could not deposit economy funds for " + playerId, error);
                    }
                });
    }

    private void runMain(Runnable task) {
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, task, 1);
    }
}
