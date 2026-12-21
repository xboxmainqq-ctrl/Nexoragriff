package ru.nexora.api.rank;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable rank assignment for a player.
 * expiresAt and assignedBy may be null when the assignment is permanent
 * or was not associated with an in-game administrator.
 */
public record PlayerRank(
        UUID playerId,
        String rankName,
        Instant assignedAt,
        Instant expiresAt,
        UUID assignedBy
) {
    public PlayerRank {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(rankName, "rankName");
        Objects.requireNonNull(assignedAt, "assignedAt");

        if (rankName.isBlank()) {
            throw new IllegalArgumentException("rankName must not be blank");
        }
        if (expiresAt != null && !expiresAt.isAfter(assignedAt)) {
            throw new IllegalArgumentException("expiresAt must be after assignedAt");
        }
    }

    public boolean isPermanent() {
        return expiresAt == null;
    }

    public boolean isExpired(Instant now) {
        Objects.requireNonNull(now, "now");
        return expiresAt != null && !expiresAt.isAfter(now);
    }
}
