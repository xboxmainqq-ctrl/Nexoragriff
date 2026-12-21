package ru.nexora.api.rank;

import ru.nexora.api.service.NexoraService;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Asynchronous rank and permission contract.
 * Providers are responsible for persistence, expiry processing, parent-rank
 * inheritance and permission wildcard semantics.
 */
public interface RankService extends NexoraService {

    CompletionStage<Optional<Rank>> getRank(String rankName);

    CompletionStage<List<Rank>> getRanks();

    /** Creates or updates a rank definition. */
    CompletionStage<Void> saveRank(Rank rank);

    /** Deletes a rank definition; implementations should reject deletion while assigned or used as a parent. */
    CompletionStage<Boolean> deleteRank(String rankName);

    CompletionStage<Optional<PlayerRank>> getPlayerRank(UUID playerId);

    /**
     * Assigns an existing rank. expiresAt == null means permanent.
     * assignedBy may be null for console/system assignments.
     */
    CompletionStage<PlayerRank> setPlayerRank(
            UUID playerId,
            String rankName,
            UUID assignedBy,
            Instant expiresAt
    );

    CompletionStage<Boolean> removePlayerRank(UUID playerId);

    /** Resolves the player's effective permission, including inherited ranks. */
    CompletionStage<Boolean> hasPermission(UUID playerId, String permission);
}
