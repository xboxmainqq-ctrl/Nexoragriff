package ru.nexora.api.platform;

import cn.nukkit.Server;
import cn.nukkit.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;

/** Nukkit-MOT implementation of the NEXORA world service. */
public final class NukkitWorldService implements NexoraWorldService {
    private final Server server;

    public NukkitWorldService(Server server) {
        this.server = server;
    }

    @Override
    public Optional<NexoraWorld> getWorld(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        String expected = name.toLowerCase(Locale.ROOT);
        return server.getLevels().values().stream()
                .filter(level -> level.getName().toLowerCase(Locale.ROOT).equals(expected)
                        || level.getFolderName().toLowerCase(Locale.ROOT).equals(expected))
                .findFirst()
                .map(NukkitWorldAdapter::new);
    }

    @Override
    public Collection<NexoraWorld> getLoadedWorlds() {
        Collection<NexoraWorld> worlds = new ArrayList<>();
        for (Level level : server.getLevels().values()) {
            worlds.add(new NukkitWorldAdapter(level));
        }
        return java.util.List.copyOf(worlds);
    }
}
