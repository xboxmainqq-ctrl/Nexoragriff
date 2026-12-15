package ru.nexora.api.event.platform;

import java.util.UUID;
import ru.nexora.api.platform.NexoraLocation;

/** Immutable snapshot of a block-place action. This bridge event is observational. */
public record NexoraBlockPlaceEvent(
        UUID playerId, String playerName, NexoraLocation location, int blockId, int blockData
) { }
