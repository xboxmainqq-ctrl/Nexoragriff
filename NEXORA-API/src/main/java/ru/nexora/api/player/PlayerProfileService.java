package ru.nexora.api.player;

import ru.nexora.api.service.NexoraService;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Asynchronous persistence contract for NEXORA player profiles.
 *
 * Implementations are provided by a storage plugin (for example, a future
 * NEXORA database module). Implementations must not block the server thread.
 * Returned stages and their results must never be null.
 */
public interface PlayerProfileService extends NexoraService {

    /** Finds a profile by the player's stable UUID. */
    CompletionStage<Optional<PlayerProfile>> findById(UUID uniqueId);

    /**
     * Finds a profile by its last known name.
     * Implementations should perform a case-insensitive lookup.
     */
    CompletionStage<Optional<PlayerProfile>> findByName(String playerName);

    /**
     * Loads an existing profile or creates a new one when the UUID is unknown.
     * The supplied name becomes the profile's latest known name.
     */
    CompletionStage<PlayerProfile> loadOrCreate(UUID uniqueId, String currentName);

    /** Persists the supplied profile. */
    CompletionStage<Void> save(PlayerProfile profile);

    /** Deletes a profile by UUID; returns false when no profile existed. */
    CompletionStage<Boolean> delete(UUID uniqueId);
}
