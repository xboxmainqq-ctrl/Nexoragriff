package ru.nexora.data;

import ru.nexora.api.economy.EconomyService;
import ru.nexora.api.economy.EconomyAccount;
import ru.nexora.api.economy.EconomyTransaction;
import ru.nexora.api.economy.EconomyTransactionType;
import ru.nexora.api.economy.PremiumCurrencyService;
import ru.nexora.api.player.PlayerProfile;
import ru.nexora.api.player.PlayerProfileService;
import ru.nexora.api.rank.PlayerRank;
import ru.nexora.api.rank.DonorRankService;
import ru.nexora.api.rank.Rank;
import ru.nexora.api.rank.RankService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * SQLite-backed provider for NEXORA profile, economy and rank services.
 * All JDBC access is serialized on one dedicated worker thread.
 */
final class SQLiteDataStore implements PlayerProfileService, EconomyService, PremiumCurrencyService, RankService, DonorRankService, AutoCloseable {

    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "NEXORA-DATA-SQLite");
        thread.setDaemon(true);
        return thread;
    });

    private final Connection connection;

    SQLiteDataStore(String jdbcUrl) throws SQLException {
        // Nukkit uses an isolated plugin class loader. Explicitly initialize the
        // driver from this plugin's class loader instead of relying on JDBC
        // ServiceLoader discovery, which may not see shaded drivers.
        try {
            Class.forName("org.sqlite.JDBC", true, SQLiteDataStore.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new SQLException(
                    "SQLite JDBC driver is missing from the NEXORA_DATA plugin JAR. "
                            + "Rebuild and reinstall NEXORA_DATA with sqlite-jdbc included.",
                    exception
            );
        }
        this.connection = DriverManager.getConnection(jdbcUrl);
        try {
            initializeSchema();
        } catch (SQLException exception) {
            try {
                connection.close();
            } catch (SQLException closeException) {
                exception.addSuppressed(closeException);
            }
            databaseExecutor.shutdownNow();
            throw exception;
        }
    }

    private void initializeSchema() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA foreign_keys=ON");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS player_profiles (
                        uuid TEXT PRIMARY KEY,
                        last_name TEXT NOT NULL,
                        first_seen INTEGER NOT NULL,
                        last_seen INTEGER NOT NULL,
                        play_time_ms INTEGER NOT NULL CHECK(play_time_ms >= 0)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS economy_accounts (
                        player_uuid TEXT PRIMARY KEY,
                        balance TEXT NOT NULL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS economy_transactions (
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
            // Upgrade existing databases without discarding transaction history.
            boolean hasOperationKey = false;
            try (ResultSet columns = statement.executeQuery("PRAGMA table_info(economy_transactions)")) {
                while (columns.next()) {
                    if ("operation_key".equalsIgnoreCase(columns.getString("name"))) {
                        hasOperationKey = true;
                        break;
                    }
                }
            }
            if (!hasOperationKey) {
                statement.execute("ALTER TABLE economy_transactions ADD COLUMN operation_key TEXT");
            }
            statement.execute("""
                    CREATE UNIQUE INDEX IF NOT EXISTS idx_economy_operation_key
                    ON economy_transactions(operation_key)
                    WHERE operation_key IS NOT NULL
                    """);            statement.execute("""
                    CREATE TABLE IF NOT EXISTS premium_currency_accounts (
                        player_uuid TEXT PRIMARY KEY,
                        balance INTEGER NOT NULL CHECK(balance >= 0)
                    )
                    """);
            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_economy_history
                    ON economy_transactions(player_uuid, created_at DESC)
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS donor_player_ranks (
                        player_uuid TEXT PRIMARY KEY,
                        rank_name TEXT NOT NULL,
                        assigned_at INTEGER NOT NULL,
                        expires_at INTEGER,
                        assigned_by TEXT
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS rank_definitions (
                        name TEXT PRIMARY KEY COLLATE NOCASE,
                        display_name TEXT NOT NULL,
                        prefix TEXT NOT NULL,
                        suffix TEXT NOT NULL,
                        weight INTEGER NOT NULL,
                        parent_rank TEXT,
                        permissions TEXT NOT NULL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS player_ranks (
                        player_uuid TEXT PRIMARY KEY,
                        rank_name TEXT NOT NULL COLLATE NOCASE,
                        assigned_at INTEGER NOT NULL,
                        expires_at INTEGER,
                        assigned_by TEXT,
                        FOREIGN KEY(rank_name) REFERENCES rank_definitions(name)
                    )
                    """);
        }
    }

    private <T> CompletionStage<T> submit(SqlOperation<T> operation) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return operation.execute();
            } catch (Exception exception) {
                throw new CompletionException(exception);
            }
        }, databaseExecutor);
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T execute() throws Exception;
    }

    private BigDecimal readBalance(UUID playerId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT balance FROM economy_accounts WHERE player_uuid = ?")) {
            query.setString(1, playerId.toString());
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? new BigDecimal(result.getString(1)) : BigDecimal.ZERO;
            }
        }
    }

    private void writeBalance(UUID playerId, BigDecimal balance) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                INSERT INTO economy_accounts(player_uuid, balance) VALUES(?, ?)
                ON CONFLICT(player_uuid) DO UPDATE SET balance = excluded.balance
                """)) {
            update.setString(1, playerId.toString());
            update.setString(2, balance.toPlainString());
            update.executeUpdate();
        }
    }

    private EconomyTransaction insertTransaction(
            UUID playerId,
            EconomyTransactionType type,
            BigDecimal amount,
            BigDecimal balanceAfter,
            UUID counterparty,
            String description
    ) throws SQLException {
        return insertTransaction(playerId, type, amount, balanceAfter, counterparty, description, null);
    }

    private EconomyTransaction insertTransaction(
            UUID playerId,
            EconomyTransactionType type,
            BigDecimal amount,
            BigDecimal balanceAfter,
            UUID counterparty,
            String description,
            String operationKey
    ) throws SQLException {
        UUID transactionId = UUID.randomUUID();
        Instant createdAt = Instant.now();
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO economy_transactions(
                    transaction_id, player_uuid, type, amount, balance_after,
                    created_at, counterparty_uuid, description, operation_key
                ) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            insert.setString(1, transactionId.toString());
            insert.setString(2, playerId.toString());
            insert.setString(3, type.name());
            insert.setString(4, amount.toPlainString());
            insert.setString(5, balanceAfter.toPlainString());
            insert.setLong(6, createdAt.toEpochMilli());
            insert.setString(7, counterparty == null ? null : counterparty.toString());
            insert.setString(8, description);
            insert.setString(9, operationKey);
            insert.executeUpdate();
        }
        return new EconomyTransaction(
                transactionId, playerId, type, amount, balanceAfter,
                createdAt, counterparty, description
        );
    }

    private void validateOperationKey(String operationKey) {
        Objects.requireNonNull(operationKey, "operationKey");
        if (operationKey.isBlank() || operationKey.length() > 128) {
            throw new IllegalArgumentException("operationKey must contain 1 to 128 characters");
        }
    }

    private Optional<EconomyTransaction> findTransactionByOperationKey(String operationKey) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT * FROM economy_transactions WHERE operation_key = ?")) {
            query.setString(1, operationKey);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) return Optional.empty();
                String counterparty = result.getString("counterparty_uuid");
                return Optional.of(new EconomyTransaction(
                        UUID.fromString(result.getString("transaction_id")),
                        UUID.fromString(result.getString("player_uuid")),
                        EconomyTransactionType.valueOf(result.getString("type")),
                        new BigDecimal(result.getString("amount")),
                        new BigDecimal(result.getString("balance_after")),
                        Instant.ofEpochMilli(result.getLong("created_at")),
                        counterparty == null ? null : UUID.fromString(counterparty),
                        result.getString("description")
                ));
            }
        }
    }

    private EconomyTransaction requireMatchingOperation(
            EconomyTransaction transaction, UUID playerId,
            EconomyTransactionType type, BigDecimal amount
    ) {
        if (!transaction.playerId().equals(playerId)
                || transaction.type() != type
                || transaction.amount().compareTo(amount) != 0) {
            throw new IllegalStateException("Economy operation key was already used with different arguments");
        }
        return transaction;
    }

    private void validateAmount(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
    }

    private void validateDescription(String description) {
        Objects.requireNonNull(description, "description");
    }

    // Player profiles

    @Override
    public CompletionStage<Optional<PlayerProfile>> findById(UUID uniqueId) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        return submit(() -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM player_profiles WHERE uuid = ?")) {
                query.setString(1, uniqueId.toString());
                try (ResultSet result = query.executeQuery()) {
                    return result.next() ? Optional.of(readProfile(result)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<Optional<PlayerProfile>> findByName(String playerName) {
        Objects.requireNonNull(playerName, "playerName");
        return submit(() -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM player_profiles WHERE last_name = ? COLLATE NOCASE LIMIT 1")) {
                query.setString(1, playerName);
                try (ResultSet result = query.executeQuery()) {
                    return result.next() ? Optional.of(readProfile(result)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<PlayerProfile> loadOrCreate(UUID uniqueId, String currentName) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        Objects.requireNonNull(currentName, "currentName");
        if (currentName.isBlank()) {
            throw new IllegalArgumentException("currentName must not be blank");
        }
        return submit(() -> {
            Instant now = Instant.now();
            Optional<PlayerProfile> existing = findProfile(uniqueId);
            if (existing.isPresent()) {
                PlayerProfile updated = existing.get()
                        .withLastKnownName(currentName)
                        .withLastSeenAt(now);
                saveProfile(updated);
                return updated;
            }
            PlayerProfile created = new PlayerProfile(uniqueId, currentName, now, now, 0L);
            saveProfile(created);
            return created;
        });
    }

    @Override
    public CompletionStage<Void> save(PlayerProfile profile) {
        Objects.requireNonNull(profile, "profile");
        return submit(() -> {
            saveProfile(profile);
            return null;
        });
    }

    @Override
    public CompletionStage<Boolean> delete(UUID uniqueId) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        return submit(() -> {
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM player_profiles WHERE uuid = ?")) {
                delete.setString(1, uniqueId.toString());
                return delete.executeUpdate() > 0;
            }
        });
    }

    private Optional<PlayerProfile> findProfile(UUID uniqueId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT * FROM player_profiles WHERE uuid = ?")) {
            query.setString(1, uniqueId.toString());
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? Optional.of(readProfile(result)) : Optional.empty();
            }
        }
    }

    private PlayerProfile readProfile(ResultSet result) throws SQLException {
        return new PlayerProfile(
                UUID.fromString(result.getString("uuid")),
                result.getString("last_name"),
                Instant.ofEpochMilli(result.getLong("first_seen")),
                Instant.ofEpochMilli(result.getLong("last_seen")),
                result.getLong("play_time_ms")
        );
    }

    private void saveProfile(PlayerProfile profile) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                INSERT INTO player_profiles(uuid, last_name, first_seen, last_seen, play_time_ms)
                VALUES(?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    last_name = excluded.last_name,
                    first_seen = excluded.first_seen,
                    last_seen = excluded.last_seen,
                    play_time_ms = excluded.play_time_ms
                """)) {
            update.setString(1, profile.uniqueId().toString());
            update.setString(2, profile.lastKnownName());
            update.setLong(3, profile.firstSeenAt().toEpochMilli());
            update.setLong(4, profile.lastSeenAt().toEpochMilli());
            update.setLong(5, profile.playTimeMillis());
            update.executeUpdate();
        }
    }

    // Economy

    @Override
    public CompletionStage<BigDecimal> getBalance(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> readBalance(playerId));
    }

    @Override
    public CompletionStage<Boolean> initializeAccount(UUID playerId, BigDecimal startingBalance) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(startingBalance, "startingBalance");
        if (startingBalance.signum() < 0) {
            throw new IllegalArgumentException("startingBalance cannot be negative");
        }
        return submit(() -> {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT OR IGNORE INTO economy_accounts(player_uuid, balance) VALUES(?, ?)")) {
                insert.setString(1, playerId.toString());
                insert.setString(2, startingBalance.toPlainString());
                return insert.executeUpdate() > 0;
            }
        });
    }

    @Override
    public CompletionStage<List<EconomyAccount>> getTopBalances(int limit) {
        if (limit <= 0 || limit > 100) {
            throw new IllegalArgumentException("limit must be between 1 and 100");
        }
        return submit(() -> {
            List<EconomyAccount> accounts = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT a.player_uuid, COALESCE(p.last_name, a.player_uuid) AS last_name, a.balance
                    FROM economy_accounts a
                    LEFT JOIN player_profiles p ON p.uuid = a.player_uuid
                    ORDER BY CAST(a.balance AS NUMERIC) DESC, a.player_uuid ASC
                    LIMIT ?
                    """)) {
                query.setInt(1, limit);
                try (ResultSet result = query.executeQuery()) {
                    while (result.next()) {
                        accounts.add(new EconomyAccount(
                                UUID.fromString(result.getString("player_uuid")),
                                result.getString("last_name"),
                                new BigDecimal(result.getString("balance"))
                        ));
                    }
                }
            }
            return List.copyOf(accounts);
        });
    }

    @Override
    public CompletionStage<EconomyTransaction> deposit(
            UUID playerId, BigDecimal amount, String description
    ) {
        Objects.requireNonNull(playerId, "playerId");
        validateAmount(amount);
        validateDescription(description);
        return submit(() -> {
            connection.setAutoCommit(false);
            try {
                BigDecimal updated = readBalance(playerId).add(amount);
                writeBalance(playerId, updated);
                EconomyTransaction transaction = insertTransaction(
                        playerId, EconomyTransactionType.DEPOSIT, amount,
                        updated, null, description);
                connection.commit();
                return transaction;
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    @Override
    public CompletionStage<EconomyTransaction> withdraw(
            UUID playerId, BigDecimal amount, String description
    ) {
        Objects.requireNonNull(playerId, "playerId");
        validateAmount(amount);
        validateDescription(description);
        return submit(() -> {
            connection.setAutoCommit(false);
            try {
                BigDecimal current = readBalance(playerId);
                if (current.compareTo(amount) < 0) {
                    throw new IllegalStateException("Insufficient funds");
                }
                BigDecimal updated = current.subtract(amount);
                writeBalance(playerId, updated);
                EconomyTransaction transaction = insertTransaction(
                        playerId, EconomyTransactionType.WITHDRAW, amount,
                        updated, null, description);
                connection.commit();
                return transaction;
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    @Override
    public CompletionStage<EconomyTransaction> depositOnce(
            UUID playerId, String operationKey, BigDecimal amount, String description
    ) {
        Objects.requireNonNull(playerId, "playerId");
        validateOperationKey(operationKey);
        validateAmount(amount);
        validateDescription(description);
        return submit(() -> {
            connection.setAutoCommit(false);
            try {
                Optional<EconomyTransaction> existing = findTransactionByOperationKey(operationKey);
                if (existing.isPresent()) {
                    EconomyTransaction transaction = requireMatchingOperation(
                            existing.get(), playerId, EconomyTransactionType.DEPOSIT, amount);
                    connection.commit();
                    return transaction;
                }
                BigDecimal updated = readBalance(playerId).add(amount);
                writeBalance(playerId, updated);
                EconomyTransaction transaction = insertTransaction(
                        playerId, EconomyTransactionType.DEPOSIT, amount,
                        updated, null, description, operationKey);
                connection.commit();
                return transaction;
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    @Override
    public CompletionStage<EconomyTransaction> withdrawOnce(
            UUID playerId, String operationKey, BigDecimal amount, String description
    ) {
        Objects.requireNonNull(playerId, "playerId");
        validateOperationKey(operationKey);
        validateAmount(amount);
        validateDescription(description);
        return submit(() -> {
            connection.setAutoCommit(false);
            try {
                Optional<EconomyTransaction> existing = findTransactionByOperationKey(operationKey);
                if (existing.isPresent()) {
                    EconomyTransaction transaction = requireMatchingOperation(
                            existing.get(), playerId, EconomyTransactionType.WITHDRAW, amount);
                    connection.commit();
                    return transaction;
                }
                BigDecimal current = readBalance(playerId);
                if (current.compareTo(amount) < 0) {
                    throw new IllegalStateException("Insufficient funds");
                }
                BigDecimal updated = current.subtract(amount);
                writeBalance(playerId, updated);
                EconomyTransaction transaction = insertTransaction(
                        playerId, EconomyTransactionType.WITHDRAW, amount,
                        updated, null, description, operationKey);
                connection.commit();
                return transaction;
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    @Override
    public CompletionStage<List<EconomyTransaction>> transfer(
            UUID fromPlayerId, UUID toPlayerId, BigDecimal amount, String description
    ) {
        Objects.requireNonNull(fromPlayerId, "fromPlayerId");
        Objects.requireNonNull(toPlayerId, "toPlayerId");
        validateAmount(amount);
        validateDescription(description);
        if (fromPlayerId.equals(toPlayerId)) {
            throw new IllegalArgumentException("Cannot transfer to the same player");
        }
        return submit(() -> {
            connection.setAutoCommit(false);
            try {
                BigDecimal senderBalance = readBalance(fromPlayerId);
                if (senderBalance.compareTo(amount) < 0) {
                    throw new IllegalStateException("Insufficient funds");
                }
                BigDecimal senderAfter = senderBalance.subtract(amount);
                BigDecimal recipientAfter = readBalance(toPlayerId).add(amount);
                writeBalance(fromPlayerId, senderAfter);
                writeBalance(toPlayerId, recipientAfter);

                EconomyTransaction outgoing = insertTransaction(
                        fromPlayerId, EconomyTransactionType.TRANSFER_OUT, amount,
                        senderAfter, toPlayerId, description);
                EconomyTransaction incoming = insertTransaction(
                        toPlayerId, EconomyTransactionType.TRANSFER_IN, amount,
                        recipientAfter, fromPlayerId, description);
                connection.commit();
                return List.of(outgoing, incoming);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    @Override
    public CompletionStage<List<EconomyTransaction>> getHistory(UUID playerId, int limit) {
        Objects.requireNonNull(playerId, "playerId");
        if (limit <= 0 || limit > 1000) {
            throw new IllegalArgumentException("limit must be between 1 and 1000");
        }
        return submit(() -> {
            List<EconomyTransaction> history = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT * FROM economy_transactions
                    WHERE player_uuid = ?
                    ORDER BY created_at DESC
                    LIMIT ?
                    """)) {
                query.setString(1, playerId.toString());
                query.setInt(2, limit);
                try (ResultSet result = query.executeQuery()) {
                    while (result.next()) {
                        String counterparty = result.getString("counterparty_uuid");
                        history.add(new EconomyTransaction(
                                UUID.fromString(result.getString("transaction_id")),
                                UUID.fromString(result.getString("player_uuid")),
                                EconomyTransactionType.valueOf(result.getString("type")),
                                new BigDecimal(result.getString("amount")),
                                new BigDecimal(result.getString("balance_after")),
                                Instant.ofEpochMilli(result.getLong("created_at")),
                                counterparty == null ? null : UUID.fromString(counterparty),
                                result.getString("description")
                        ));
                    }
                }
            }
            return List.copyOf(history);
        });
    }

    // Premium currency (NEXCoins), deliberately isolated from standard economy_accounts.

    @Override
    public CompletionStage<Long> getPremiumBalance(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> readPremiumBalance(playerId));
    }

    @Override
    public CompletionStage<Boolean> initializePremiumAccount(UUID playerId, long startingBalance) {
        Objects.requireNonNull(playerId, "playerId");
        if (startingBalance < 0L) throw new IllegalArgumentException("startingBalance cannot be negative");
        return submit(() -> {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT OR IGNORE INTO premium_currency_accounts(player_uuid, balance) VALUES(?, ?)")) {
                insert.setString(1, playerId.toString());
                insert.setLong(2, startingBalance);
                return insert.executeUpdate() > 0;
            }
        });
    }

    @Override
    public CompletionStage<Long> depositPremium(UUID playerId, long amount) {
        Objects.requireNonNull(playerId, "playerId");
        validatePremiumAmount(amount);
        return submit(() -> {
            long current = readPremiumBalance(playerId);
            if (amount > Long.MAX_VALUE - current) throw new IllegalArgumentException("Premium currency balance overflow");
            long updated = current + amount;
            writePremiumBalance(playerId, updated);
            return updated;
        });
    }

    @Override
    public CompletionStage<Long> withdrawPremium(UUID playerId, long amount) {
        Objects.requireNonNull(playerId, "playerId");
        validatePremiumAmount(amount);
        return submit(() -> {
            long current = readPremiumBalance(playerId);
            if (current < amount) throw new IllegalStateException("Insufficient NEXCoins balance");
            long updated = current - amount;
            writePremiumBalance(playerId, updated);
            return updated;
        });
    }

    @Override
    public CompletionStage<Long> setPremiumBalance(UUID playerId, long amount) {
        Objects.requireNonNull(playerId, "playerId");
        if (amount < 0L) throw new IllegalArgumentException("amount cannot be negative");
        return submit(() -> {
            writePremiumBalance(playerId, amount);
            return amount;
        });
    }

    private long readPremiumBalance(UUID playerId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT balance FROM premium_currency_accounts WHERE player_uuid = ?")) {
            query.setString(1, playerId.toString());
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? result.getLong(1) : 0L;
            }
        }
    }

    private void writePremiumBalance(UUID playerId, long balance) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(
                "INSERT INTO premium_currency_accounts(player_uuid, balance) VALUES(?, ?) ON CONFLICT(player_uuid) DO UPDATE SET balance = excluded.balance")) {
            update.setString(1, playerId.toString());
            update.setLong(2, balance);
            update.executeUpdate();
        }
    }

    private void validatePremiumAmount(long amount) {
        if (amount <= 0L) throw new IllegalArgumentException("amount must be greater than zero");
    }
    // Ranks and permissions

    @Override
    public CompletionStage<Optional<Rank>> getRank(String rankName) {
        Objects.requireNonNull(rankName, "rankName");
        return submit(() -> findRank(rankName));
    }

    @Override
    public CompletionStage<List<Rank>> getRanks() {
        return submit(() -> {
            List<Rank> ranks = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM rank_definitions ORDER BY weight DESC, name ASC");
                 ResultSet result = query.executeQuery()) {
                while (result.next()) {
                    ranks.add(readRank(result));
                }
            }
            return List.copyOf(ranks);
        });
    }

    @Override
    public CompletionStage<Void> saveRank(Rank rank) {
        Objects.requireNonNull(rank, "rank");
        return submit(() -> {
            String name = normalizeRankName(rank.name());
            if (rank.parentRank() != null) {
                ensureNoInheritanceCycle(name, normalizeRankName(rank.parentRank()));
            }
            try (PreparedStatement update = connection.prepareStatement("""
                    INSERT INTO rank_definitions(
                        name, display_name, prefix, suffix, weight, parent_rank, permissions
                    ) VALUES(?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(name) DO UPDATE SET
                        display_name = excluded.display_name,
                        prefix = excluded.prefix,
                        suffix = excluded.suffix,
                        weight = excluded.weight,
                        parent_rank = excluded.parent_rank,
                        permissions = excluded.permissions
                    """)) {
                update.setString(1, name);
                update.setString(2, rank.displayName());
                update.setString(3, rank.prefix());
                update.setString(4, rank.suffix());
                update.setInt(5, rank.weight());
                update.setString(6, rank.parentRank() == null ? null : normalizeRankName(rank.parentRank()));
                update.setString(7, encodePermissions(rank.permissions()));
                update.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletionStage<Boolean> deleteRank(String rankName) {
        Objects.requireNonNull(rankName, "rankName");
        return submit(() -> {
            String name = normalizeRankName(rankName);
            if (count("SELECT COUNT(*) FROM player_ranks WHERE rank_name = ?", name) > 0
                    || count("SELECT COUNT(*) FROM rank_definitions WHERE parent_rank = ?", name) > 0) {
                return false;
            }
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM rank_definitions WHERE name = ? COLLATE NOCASE")) {
                delete.setString(1, name);
                return delete.executeUpdate() > 0;
            }
        });
    }

    @Override
    public CompletionStage<Optional<PlayerRank>> getDonorRank(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> findDonorRank(playerId));
    }

    @Override
    public CompletionStage<PlayerRank> setDonorRank(UUID playerId, String rankName, UUID assignedBy, Instant expiresAt) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(rankName, "rankName");
        String normalized = normalizeRankName(rankName);
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("expiresAt must be in the future");
        }
        return submit(() -> {
            Instant assignedAt = Instant.now();
            try (PreparedStatement update = connection.prepareStatement("""
                    INSERT INTO donor_player_ranks(player_uuid, rank_name, assigned_at, expires_at, assigned_by)
                    VALUES(?, ?, ?, ?, ?)
                    ON CONFLICT(player_uuid) DO UPDATE SET
                        rank_name = excluded.rank_name,
                        assigned_at = excluded.assigned_at,
                        expires_at = excluded.expires_at,
                        assigned_by = excluded.assigned_by
                    """)) {
                update.setString(1, playerId.toString());
                update.setString(2, normalized);
                update.setLong(3, assignedAt.toEpochMilli());
                if (expiresAt == null) update.setNull(4, java.sql.Types.BIGINT);
                else update.setLong(4, expiresAt.toEpochMilli());
                update.setString(5, assignedBy == null ? null : assignedBy.toString());
                update.executeUpdate();
            }
            return new PlayerRank(playerId, normalized, assignedAt, expiresAt, assignedBy);
        });
    }

    @Override
    public CompletionStage<Boolean> removeDonorRank(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> {
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM donor_player_ranks WHERE player_uuid = ?")) {
                delete.setString(1, playerId.toString());
                return delete.executeUpdate() > 0;
            }
        });
    }

    private Optional<PlayerRank> findDonorRank(UUID playerId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT * FROM donor_player_ranks
                WHERE player_uuid = ?
                  AND (expires_at IS NULL OR expires_at > ?)
                """)) {
            query.setString(1, playerId.toString());
            query.setLong(2, Instant.now().toEpochMilli());
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) return Optional.empty();
                String assignedBy = result.getString("assigned_by");
                long expiresAtMillis = result.getLong("expires_at");
                Instant expiresAt = result.wasNull() ? null : Instant.ofEpochMilli(expiresAtMillis);
                return Optional.of(new PlayerRank(
                        UUID.fromString(result.getString("player_uuid")),
                        result.getString("rank_name"),
                        Instant.ofEpochMilli(result.getLong("assigned_at")),
                        expiresAt,
                        assignedBy == null ? null : UUID.fromString(assignedBy)
                ));
            }
        }
    }

    public CompletionStage<Optional<PlayerRank>> getPlayerRank(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> findPlayerRank(playerId));
    }

    @Override
    public CompletionStage<PlayerRank> setPlayerRank(
            UUID playerId, String rankName, UUID assignedBy, Instant expiresAt
    ) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(rankName, "rankName");
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("expiresAt must be in the future");
        }
        return submit(() -> {
            String normalized = normalizeRankName(rankName);
            if (findRank(normalized).isEmpty()) {
                throw new IllegalArgumentException("Unknown rank: " + rankName);
            }
            Instant assignedAt = Instant.now();
            try (PreparedStatement update = connection.prepareStatement("""
                    INSERT INTO player_ranks(player_uuid, rank_name, assigned_at, expires_at, assigned_by)
                    VALUES(?, ?, ?, ?, ?)
                    ON CONFLICT(player_uuid) DO UPDATE SET
                        rank_name = excluded.rank_name,
                        assigned_at = excluded.assigned_at,
                        expires_at = excluded.expires_at,
                        assigned_by = excluded.assigned_by
                    """)) {
                update.setString(1, playerId.toString());
                update.setString(2, normalized);
                update.setLong(3, assignedAt.toEpochMilli());
                if (expiresAt == null) {
                    update.setNull(4, java.sql.Types.BIGINT);
                } else {
                    update.setLong(4, expiresAt.toEpochMilli());
                }
                update.setString(5, assignedBy == null ? null : assignedBy.toString());
                update.executeUpdate();
            }
            return new PlayerRank(playerId, normalized, assignedAt, expiresAt, assignedBy);
        });
    }

    @Override
    public CompletionStage<Boolean> removePlayerRank(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> {
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM player_ranks WHERE player_uuid = ?")) {
                delete.setString(1, playerId.toString());
                return delete.executeUpdate() > 0;
            }
        });
    }

    @Override
    public CompletionStage<Boolean> hasPermission(UUID playerId, String permission) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(permission, "permission");
        if (permission.isBlank()) {
            throw new IllegalArgumentException("permission must not be blank");
        }
        return submit(() -> {
            Optional<PlayerRank> assignment = findPlayerRank(playerId);
            if (assignment.isEmpty()) {
                return false;
            }
            Set<String> visited = new HashSet<>();
            String current = assignment.get().rankName();
            while (current != null) {
                String key = normalizeRankName(current);
                if (!visited.add(key)) {
                    throw new IllegalStateException("Rank inheritance cycle detected at " + key);
                }
                Optional<Rank> rank = findRank(key);
                if (rank.isEmpty()) {
                    return false;
                }
                if (matchesPermission(rank.get().permissions(), permission)) {
                    return true;
                }
                current = rank.get().parentRank();
            }
            return false;
        });
    }

    private Optional<PlayerRank> findPlayerRank(UUID playerId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT * FROM player_ranks
                WHERE player_uuid = ?
                  AND (expires_at IS NULL OR expires_at > ?)
                """)) {
            query.setString(1, playerId.toString());
            query.setLong(2, Instant.now().toEpochMilli());
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                String assignedBy = result.getString("assigned_by");
                long expiresAtMillis = result.getLong("expires_at");
                Instant expiresAt = result.wasNull() ? null : Instant.ofEpochMilli(expiresAtMillis);
                return Optional.of(new PlayerRank(
                        UUID.fromString(result.getString("player_uuid")),
                        result.getString("rank_name"),
                        Instant.ofEpochMilli(result.getLong("assigned_at")),
                        expiresAt,
                        assignedBy == null ? null : UUID.fromString(assignedBy)
                ));
            }
        }
    }

    private Optional<Rank> findRank(String rankName) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT * FROM rank_definitions WHERE name = ? COLLATE NOCASE")) {
            query.setString(1, normalizeRankName(rankName));
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? Optional.of(readRank(result)) : Optional.empty();
            }
        }
    }

    private Rank readRank(ResultSet result) throws SQLException {
        String parent = result.getString("parent_rank");
        return new Rank(
                result.getString("name"),
                result.getString("display_name"),
                result.getString("prefix"),
                result.getString("suffix"),
                result.getInt("weight"),
                parent,
                decodePermissions(result.getString("permissions"))
        );
    }

    private void ensureNoInheritanceCycle(String rankName, String parentName) throws SQLException {
        if (rankName.equalsIgnoreCase(parentName)) {
            throw new IllegalArgumentException("A rank cannot inherit from itself");
        }
        Set<String> visited = new HashSet<>();
        String current = parentName;
        while (current != null) {
            String normalized = normalizeRankName(current);
            if (normalized.equalsIgnoreCase(rankName)) {
                throw new IllegalArgumentException("Rank inheritance cycle detected");
            }
            if (!visited.add(normalized)) {
                throw new IllegalStateException("Existing rank inheritance cycle detected");
            }
            Optional<Rank> parent = findRank(normalized);
            if (parent.isEmpty()) {
                throw new IllegalArgumentException("Unknown parent rank: " + normalized);
            }
            current = parent.get().parentRank();
        }
    }

    private int count(String sql, String value) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, value);
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    private String normalizeRankName(String name) {
        Objects.requireNonNull(name, "rankName");
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("rankName must not be blank");
        }
        return normalized;
    }

    private boolean matchesPermission(Set<String> permissions, String requested) {
        if (permissions.contains("*") || permissions.contains(requested)) {
            return true;
        }
        String[] parts = requested.split("\\.");
        StringBuilder prefix = new StringBuilder();
        for (int index = 0; index < parts.length - 1; index++) {
            if (index > 0) {
                prefix.append('.');
            }
            prefix.append(parts[index]);
            if (permissions.contains(prefix + ".*")) {
                return true;
            }
        }
        return false;
    }

    private String encodePermissions(Set<String> permissions) {
        return permissions.stream()
                .map(permission -> Base64.getUrlEncoder().withoutPadding()
                        .encodeToString(permission.getBytes(StandardCharsets.UTF_8)))
                .sorted()
                .reduce((left, right) -> left + "." + right)
                .orElse("");
    }

    private Set<String> decodePermissions(String encoded) {
        Set<String> permissions = new HashSet<>();
        if (encoded == null || encoded.isEmpty()) {
            return Set.of();
        }
        for (String token : encoded.split("\\.")) {
            permissions.add(new String(
                    Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8));
        }
        return Set.copyOf(permissions);
    }

    @Override
    public void close() {
        databaseExecutor.shutdown();
        try {
            if (!databaseExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                databaseExecutor.shutdownNow();
                databaseExecutor.awaitTermination(5, TimeUnit.SECONDS);
            }
        } catch (InterruptedException exception) {
            databaseExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // The plugin is already shutting down; there is no recovery path here.
        }
    }
}
