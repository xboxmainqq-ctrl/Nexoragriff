package ru.nexora.api.event.platform;

import java.util.UUID;

/** Published when a player leaves the server. */
public record NexoraPlayerQuitEvent(UUID playerId, String playerName) { }
