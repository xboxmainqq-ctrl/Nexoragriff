package ru.nexora.api.player;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable snapshot of a player's persistent NEXORA profile.
 *
 * This model deliberately contains no Nukkit Player reference, so it can be
 * safely used by database implementations and other plugins.
 */
public record PlayerProfile(
        UUID uniqueId,
        String lastKnownName,
        Instant firstSeenAt,
        Instant lastSeenAt,
        long playTimeMillis
) {
    public PlayerProfile {
        Objects.requireNonNull(uniqueId, "uniqueId");
        Objects.requireNonNull(lastKnownName, "lastKnownName");
        Objects.requireNonNull(firstSeenAt, "firstSeenAt");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");

        if (lastKnownName.isBlank()) {
            throw new IllegalArgumentException("lastKnownName must not be blank");
        }
        if (lastSeenAt.isBefore(firstSeenAt)) {
            throw new IllegalArgumentException("lastSeenAt cannot be before firstSeenAt");
        }
        if (playTimeMillis < 0) {
            throw new IllegalArgumentException("playTimeMillis cannot be negative");
        }
    }

    public PlayerProfile withLastKnownName(String name) {
        return new PlayerProfile(uniqueId, name, firstSeenAt, lastSeenAt, playTimeMillis);
    }

    public PlayerProfile withLastSeenAt(Instant lastSeen) {
        return new PlayerProfile(uniqueId, lastKnownName, firstSeenAt, lastSeen, playTimeMillis);
    }

    public PlayerProfile withPlayTimeMillis(long playTime) {
        return new PlayerProfile(uniqueId, lastKnownName, firstSeenAt, lastSeenAt, playTime);
    }
}
