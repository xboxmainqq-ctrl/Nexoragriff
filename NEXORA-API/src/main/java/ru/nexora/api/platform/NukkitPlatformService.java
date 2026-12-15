package ru.nexora.api.platform;

import cn.nukkit.Player;
import cn.nukkit.Server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Nukkit-MOT implementation of the public NEXORA platform facade.
 */
public final class NukkitPlatformService implements NexoraPlatform {
    private final Server server;

    public NukkitPlatformService(Server server) {
        this.server = server;
    }

    @Override
    public Optional<NexoraPlayer> getPlayer(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        return server.getOnlinePlayers().values().stream()
                .filter(Player::isOnline)
                .filter(player -> playerId.equals(player.getUniqueId()))
                .findFirst()
                .map(NukkitPlayerAdapter::new);
    }

    @Override
    public Optional<NexoraPlayer> getPlayer(String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return Optional.empty();
        }
        String expected = playerName.toLowerCase(Locale.ROOT);
        return server.getOnlinePlayers().values().stream()
                .filter(Player::isOnline)
                .filter(player -> player.getName().toLowerCase(Locale.ROOT).equals(expected))
                .findFirst()
                .map(NukkitPlayerAdapter::new);
    }

    @Override
    public Collection<NexoraPlayer> getOnlinePlayers() {
        Collection<NexoraPlayer> players = new ArrayList<>();
        for (Player player : server.getOnlinePlayers().values()) {
            if (player.isOnline()) {
                players.add(new NukkitPlayerAdapter(player));
            }
        }
        return java.util.List.copyOf(players);
    }

    @Override
    public int getOnlineCount() {
        return getOnlinePlayers().size();
    }

    @Override
    public int broadcast(String message) {
        int sent = 0;
        for (NexoraPlayer player : getOnlinePlayers()) {
            player.sendMessage(message);
            sent++;
        }
        return sent;
    }
}
