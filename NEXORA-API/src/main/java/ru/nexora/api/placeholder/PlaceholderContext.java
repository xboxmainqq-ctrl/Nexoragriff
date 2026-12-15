package ru.nexora.api.placeholder;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Context passed to placeholder resolvers.
 * It contains only stable data and does not expose a live Nukkit Player.
 */
public record PlaceholderContext(
        UUID playerId,
        String playerName,
        Map<String, Object> values
) {
    public PlaceholderContext {
        Objects.requireNonNull(values, "values");
        values = Map.copyOf(values);
        if (playerName != null && playerName.isBlank()) {
            throw new IllegalArgumentException("playerName must not be blank when provided");
        }
    }

    public Optional<Object> getValue(String key) {
        return Optional.ofNullable(values.get(key));
    }
}
