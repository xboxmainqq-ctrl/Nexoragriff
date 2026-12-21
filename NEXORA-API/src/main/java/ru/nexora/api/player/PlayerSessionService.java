package ru.nexora.api.player;

import ru.nexora.api.service.NexoraService;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Live-session lookup contract. Implementations should expose immutable
 * snapshots rather than leaking mutable internal session state.
 */
public interface PlayerSessionService extends NexoraService {

    Optional<PlayerSession> findByPlayerId(UUID playerId);

    Optional<PlayerSession> findByName(String playerName);

    Collection<PlayerSession> getOnlineSessions();

    int getOnlineCount();

    boolean isOnline(UUID playerId);
}
