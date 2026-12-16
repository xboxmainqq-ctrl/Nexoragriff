package ru.nexora.data;

import org.junit.jupiter.api.Test;
import ru.nexora.api.economy.EconomyTransaction;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

final class SQLiteDataStoreTest {

    @Test
    void idempotentDebitAndCreditDoNotApplyTwice() throws Exception {
        try (SQLiteDataStore store = new SQLiteDataStore("jdbc:sqlite::memory:")) {
            UUID player = UUID.randomUUID();
            store.initializeAccount(player, new BigDecimal("100")).toCompletableFuture().get();

            EconomyTransaction firstDebit = store.withdrawOnce(
                    player, "market:test:purchase", new BigDecimal("40"), "market purchase"
            ).toCompletableFuture().get();
            EconomyTransaction repeatedDebit = store.withdrawOnce(
                    player, "market:test:purchase", new BigDecimal("40"), "market purchase retry"
            ).toCompletableFuture().get();

            assertEquals(firstDebit.transactionId(), repeatedDebit.transactionId());
            assertEquals(new BigDecimal("60"), store.getBalance(player).toCompletableFuture().get());

            EconomyTransaction firstCredit = store.depositOnce(
                    player, "market:test:payout", new BigDecimal("25"), "market payout"
            ).toCompletableFuture().get();
            EconomyTransaction repeatedCredit = store.depositOnce(
                    player, "market:test:payout", new BigDecimal("25"), "market payout retry"
            ).toCompletableFuture().get();

            assertEquals(firstCredit.transactionId(), repeatedCredit.transactionId());
            assertEquals(new BigDecimal("85"), store.getBalance(player).toCompletableFuture().get());
        }
    }

    @Test
    void operationKeyCannotBeReusedWithDifferentArguments() throws Exception {
        try (SQLiteDataStore store = new SQLiteDataStore("jdbc:sqlite::memory:")) {
            UUID player = UUID.randomUUID();
            store.initializeAccount(player, new BigDecimal("100")).toCompletableFuture().get();
            store.depositOnce(player, "same-key", new BigDecimal("10"), "first")
                    .toCompletableFuture().get();

            ExecutionException error = assertThrows(ExecutionException.class, () ->
                    store.depositOnce(player, "same-key", new BigDecimal("11"), "different amount")
                            .toCompletableFuture().get());

            assertTrue(error.getCause().getMessage().contains("different arguments"));
            assertEquals(new BigDecimal("110"), store.getBalance(player).toCompletableFuture().get());
        }
    }

    @Test
    void existingEconomyDatabaseGetsOperationKeyColumn() throws Exception {
        Path database = Files.createTempFile("nexora-data-migration", ".db");
        String url = "jdbc:sqlite:" + database.toAbsolutePath();
        try {
            try (Connection connection = DriverManager.getConnection(url);
                 Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE economy_transactions (
                            transaction_id TEXT PRIMARY KEY,
                            player_uuid TEXT NOT NULL,
                            type TEXT NOT NULL,
                            amount TEXT NOT NULL,
                            balance_after TEXT NOT NULL,
                            created_at INTEGER NOT NULL,
                            counterparty_uuid TEXT,
                            description TEXT NOT NULL
                        )
                        """);
            }

            try (SQLiteDataStore store = new SQLiteDataStore(url)) {
                UUID player = UUID.randomUUID();
                store.initializeAccount(player, new BigDecimal("5")).toCompletableFuture().get();
                assertEquals(new BigDecimal("5"), store.getBalance(player).toCompletableFuture().get());
                store.depositOnce(player, "migration-check", BigDecimal.ONE, "migration")
                        .toCompletableFuture().get();
                assertEquals(new BigDecimal("6"), store.getBalance(player).toCompletableFuture().get());
            }
        } finally {
            Files.deleteIfExists(database);
            Files.deleteIfExists(Path.of(database + "-wal"));
            Files.deleteIfExists(Path.of(database + "-shm"));
        }
    }
}
