package ru.nexora.api.player;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable snapshot of one active player session.
 * A new sessionId is created for every connection, including reconnects.
 */
public record PlayerSession(
        UUID sessionId,
        UUID playerId,
        String playerName,
        Instant joinedAt,
        Instant lastActivityAt
) {
    public PlayerSession {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(joinedAt, "joinedAt");
        Objects.requireNonNull(lastActivityAt, "lastActivityAt");

        if (playerName.isBlank()) {
            throw new IllegalArgumentException("playerName must not be blank");
        }
        if (lastActivityAt.isBefore(joinedAt)) {
            throw new IllegalArgumentException("lastActivityAt cannot be before joinedAt");
        }
    }

    public PlayerSession withLastActivityAt(Instant lastActivity) {
        return new PlayerSession(sessionId, playerId, playerName, joinedAt, lastActivity);
    }

    public long getDurationMillis(Instant now) {
        Objects.requireNonNull(now, "now");
        return Math.max(0L, now.toEpochMilli() - joinedAt.toEpochMilli());
    }
}
