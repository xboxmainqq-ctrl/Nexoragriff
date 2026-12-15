package ru.nexora.api.platform;

import ru.nexora.api.service.NexoraService;

import java.util.Collection;
import java.util.Optional;

/** Access to worlds currently loaded by the server. */
public interface NexoraWorldService extends NexoraService {
    Optional<NexoraWorld> getWorld(String name);
    Collection<NexoraWorld> getLoadedWorlds();
}
