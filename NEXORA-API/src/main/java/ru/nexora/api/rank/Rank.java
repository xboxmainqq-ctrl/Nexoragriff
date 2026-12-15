package ru.nexora.api.rank;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable rank definition. A parent rank may be used by a provider to
 * inherit permissions and presentation defaults.
 */
public record Rank(
        String name,
        String displayName,
        String prefix,
        String suffix,
        int weight,
        String parentRank,
        Set<String> permissions
) {
    public Rank {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(prefix, "prefix");
        Objects.requireNonNull(suffix, "suffix");
        Objects.requireNonNull(permissions, "permissions");

        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (displayName.isBlank()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
        if (parentRank != null && (parentRank.isBlank()
                || parentRank.equalsIgnoreCase(name))) {
            throw new IllegalArgumentException("parentRank must be a different non-blank rank");
        }
        permissions = Set.copyOf(permissions);
        if (permissions.stream().anyMatch(permission -> permission == null || permission.isBlank())) {
            throw new IllegalArgumentException("permissions must not contain blank values");
        }
    }
}
