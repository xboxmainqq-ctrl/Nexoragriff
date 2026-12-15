package ru.nexora.api.event.platform;

import java.util.UUID;

/** Published when a player joins the server. */
public record NexoraPlayerJoinEvent(UUID playerId, String playerName) { }
