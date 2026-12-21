package ru.nexora.api.gui;

import ru.nexora.api.platform.NexoraPlayer;
import ru.nexora.api.service.NexoraService;

import java.util.Optional;
import java.util.UUID;

/** Opens and manages virtual chest menus without exposing native inventory classes. */
public interface NexoraMenuService extends NexoraService {
    boolean open(NexoraPlayer player, NexoraMenu menu);
    boolean close(NexoraPlayer player);

    /** Re-renders the currently open menu after its definition has changed. */
    boolean refresh(NexoraPlayer player);

    Optional<NexoraMenu> getOpenMenu(UUID playerId);
}
