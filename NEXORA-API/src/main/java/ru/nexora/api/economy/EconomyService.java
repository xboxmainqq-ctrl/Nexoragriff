package ru.nexora.api.economy;

import ru.nexora.api.service.NexoraService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Asynchronous economy contract. Implementations own persistence and must
 * make each operation atomic. Currency precision and formatting are provider
 * configuration; callers must use BigDecimal, never float or double.
 */
public interface EconomyService extends NexoraService {

    CompletionStage<BigDecimal> getBalance(UUID playerId);

    /** Creates an account with the supplied starting balance only when it does not exist. */
    CompletionStage<Boolean> initializeAccount(UUID playerId, BigDecimal startingBalance);

    /** Returns the richest accounts, highest balance first. */
    CompletionStage<List<EconomyAccount>> getTopBalances(int limit);

    /** Credits a positive amount and returns the resulting ledger entry. */
    CompletionStage<EconomyTransaction> deposit(UUID playerId, BigDecimal amount, String description);

    /**
     * Debits a positive amount. If funds are insufficient, the returned stage
     * completes exceptionally; a balance must never become negative.
     */
    CompletionStage<EconomyTransaction> withdraw(UUID playerId, BigDecimal amount, String description);

    /**
     * Credits a positive amount exactly once for the supplied stable operation key.
     * Repeating the same key with the same arguments returns the original ledger
     * entry without changing the balance. Reusing a key for another operation fails.
     */
    CompletionStage<EconomyTransaction> depositOnce(
            UUID playerId, String operationKey, BigDecimal amount, String description
    );

    /**
     * Debits a positive amount exactly once for the supplied stable operation key.
     * Repeating the same key with the same arguments returns the original ledger
     * entry without changing the balance. Reusing a key for another operation fails.
     */
    CompletionStage<EconomyTransaction> withdrawOnce(
            UUID playerId, String operationKey, BigDecimal amount, String description
    );

    /**
     * Atomically transfers funds between players. Implementations must not
     * debit the sender unless the recipient credit can also be committed.
     */
    CompletionStage<List<EconomyTransaction>> transfer(
            UUID fromPlayerId,
            UUID toPlayerId,
            BigDecimal amount,
            String description
    );

    /** Returns newest transactions first. limit must be positive. */
    CompletionStage<List<EconomyTransaction>> getHistory(UUID playerId, int limit);
}
