package ru.nexora.api.event.platform;

import java.util.UUID;
import ru.nexora.api.platform.NexoraLocation;

/** Immutable snapshot of a player interaction with a block. */
public record NexoraPlayerInteractEvent(
        UUID playerId, String playerName, NexoraLocation location, String action
) { }
