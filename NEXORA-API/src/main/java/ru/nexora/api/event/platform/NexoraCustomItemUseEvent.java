package ru.nexora.api.event.platform;

import java.util.UUID;
import ru.nexora.api.platform.NexoraItem;
import ru.nexora.api.platform.NexoraLocation;

/**
 * Published when a player right-clicks while holding a registered NEXORA custom item.
 * This is observational: cancelling this event does not cancel the native interaction.
 */
public record NexoraCustomItemUseEvent(
        UUID playerId,
        String playerName,
        String customItemId,
        NexoraItem item,
        String action,
        NexoraLocation targetLocation
) { }
