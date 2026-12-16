package ru.nexora.api.economy;

import ru.nexora.api.service.NexoraService;

import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Separate premium-currency wallet contract.
 * This currency is intentionally independent from the standard Survival economy.
 */
public interface PremiumCurrencyService extends NexoraService {

    CompletionStage<Long> getPremiumBalance(UUID playerId);

    /** Creates the wallet with the starting amount only when it does not exist. */
    CompletionStage<Boolean> initializePremiumAccount(UUID playerId, long startingBalance);

    /** Credits a positive amount and returns the resulting balance. */
    CompletionStage<Long> depositPremium(UUID playerId, long amount);

    /** Debits a positive amount; insufficient funds complete exceptionally. */
    CompletionStage<Long> withdrawPremium(UUID playerId, long amount);

    /** Sets the balance to a non-negative amount. */
    CompletionStage<Long> setPremiumBalance(UUID playerId, long amount);
}
