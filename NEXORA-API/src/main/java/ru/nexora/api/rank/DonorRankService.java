package ru.nexora.api.rank;

import ru.nexora.api.service.NexoraService;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Persistent donor privilege assignments, kept separate from staff/admin ranks.
 * Rank definitions and donor-specific permissions remain owned by the donor plugin.
 */
public interface DonorRankService extends NexoraService {
    CompletionStage<Optional<PlayerRank>> getDonorRank(UUID playerId);

    CompletionStage<PlayerRank> setDonorRank(UUID playerId, String rankName, UUID assignedBy, Instant expiresAt);

    CompletionStage<Boolean> removeDonorRank(UUID playerId);
}
