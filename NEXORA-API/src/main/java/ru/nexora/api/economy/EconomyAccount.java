package ru.nexora.api.economy;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** Public leaderboard entry for a player's economy account. */
public record EconomyAccount(UUID playerId, String lastKnownName, BigDecimal balance) {
    public EconomyAccount {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(lastKnownName, "lastKnownName");
        Objects.requireNonNull(balance, "balance");
        if (balance.signum() < 0) throw new IllegalArgumentException("balance cannot be negative");
    }
}
