package ru.nexora.api.economy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable ledger entry. Amounts are positive and represented with
 * BigDecimal to avoid floating-point currency rounding errors.
 */
public record EconomyTransaction(
        UUID transactionId,
        UUID playerId,
        EconomyTransactionType type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        Instant createdAt,
        UUID counterpartyId,
        String description
) {
    public EconomyTransaction {
        Objects.requireNonNull(transactionId, "transactionId");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(balanceAfter, "balanceAfter");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(description, "description");

        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        if (balanceAfter.signum() < 0) {
            throw new IllegalArgumentException("balanceAfter cannot be negative");
        }
        if ((type == EconomyTransactionType.TRANSFER_IN
                || type == EconomyTransactionType.TRANSFER_OUT)
                && counterpartyId == null) {
            throw new IllegalArgumentException("Transfer transactions require a counterparty");
        }
    }
}
