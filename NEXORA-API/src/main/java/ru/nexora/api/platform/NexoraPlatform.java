package ru.nexora.api.platform;

import ru.nexora.api.service.NexoraService;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Main platform facade exposed to NEXORA feature plugins.
 */
public interface NexoraPlatform extends NexoraService {
    Optional<NexoraPlayer> getPlayer(UUID playerId);
    Optional<NexoraPlayer> getPlayer(String playerName);
    Collection<NexoraPlayer> getOnlinePlayers();
    int getOnlineCount();
    int broadcast(String message);
}
