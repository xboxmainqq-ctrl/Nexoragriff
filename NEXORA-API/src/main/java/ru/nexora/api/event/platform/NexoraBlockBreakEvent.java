package ru.nexora.api.event.platform;

import java.util.UUID;
import ru.nexora.api.platform.NexoraLocation;

/** Immutable snapshot of a block-break action. This bridge event is observational. */
public record NexoraBlockBreakEvent(
        UUID playerId, String playerName, NexoraLocation location, int blockId, int blockData
) { }
