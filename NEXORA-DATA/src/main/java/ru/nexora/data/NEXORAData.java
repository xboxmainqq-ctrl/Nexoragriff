package ru.nexora.data;

import cn.nukkit.plugin.PluginBase;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;
import ru.nexora.api.player.PlayerProfileService;
import ru.nexora.api.rank.RankService;
import ru.nexora.api.service.ServiceManager;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SQLite persistence provider for NEXORA_API.
 */
public final class NEXORAData extends PluginBase {

    private SQLiteDataStore store;
    private ServiceManager serviceManager;
    private boolean profileRegistered;
    private boolean economyRegistered;
    private boolean rankRegistered;

    @Override
    public void onEnable() {
        NEXORAAPI api = NEXORAAPI.getInstance();
        if (api == null || api.getServiceManager() == null) {
            getLogger().error("NEXORA_API is not initialized. NEXORA_DATA cannot start.");
            return;
        }

        try {
            Path dataDirectory = getDataFolder().toPath().toAbsolutePath().normalize();
            Files.createDirectories(dataDirectory);
            saveDefaultConfig();
            String configuredFile = getConfig().getString("database.file", "data.db");
            Path relativeFile = Path.of(configuredFile).normalize();
            if (relativeFile.isAbsolute() || relativeFile.startsWith("..")) {
                throw new IllegalArgumentException("database.file must stay inside the NEXORA_DATA folder");
            }
            Path databaseFile = dataDirectory.resolve(relativeFile).normalize();
            if (!databaseFile.startsWith(dataDirectory)) {
                throw new IllegalArgumentException("database.file must stay inside the NEXORA_DATA folder");
            }
            Files.createDirectories(databaseFile.getParent());
            store = new SQLiteDataStore("jdbc:sqlite:" + databaseFile.toAbsolutePath());
        } catch (Exception exception) {
            getLogger().error("Could not initialize the NEXORA_DATA SQLite database.", exception);
            return;
        }

        serviceManager = api.getServiceManager();
        profileRegistered = serviceManager.register(PlayerProfileService.class, store);
        economyRegistered = serviceManager.register(EconomyService.class, store);
        rankRegistered = serviceManager.register(RankService.class, store);

        if (!profileRegistered || !economyRegistered || !rankRegistered) {
            unregisterOwnedServices();
            store.close();
            store = null;
            getLogger().error("A NEXORA data service is already registered. "
                    + "NEXORA_DATA stopped to avoid replacing another provider.");
            return;
        }

        getLogger().info("NEXORA_DATA v1.0.0 enabled. SQLite database: "
                + getDataFolder().toPath().resolve("data.db").toAbsolutePath());
        getLogger().info("Registered services: PlayerProfileService, EconomyService, RankService.");
    }

    @Override
    public void onDisable() {
        unregisterOwnedServices();
        if (store != null) {
            store.close();
            store = null;
        }
        getLogger().info("NEXORA_DATA disabled.");
    }

    private void unregisterOwnedServices() {
        if (serviceManager == null || store == null) {
            return;
        }
        if (profileRegistered
                && serviceManager.get(PlayerProfileService.class).orElse(null) == store) {
            serviceManager.unregister(PlayerProfileService.class);
        }
        if (economyRegistered
                && serviceManager.get(EconomyService.class).orElse(null) == store) {
            serviceManager.unregister(EconomyService.class);
        }
        if (rankRegistered
                && serviceManager.get(RankService.class).orElse(null) == store) {
            serviceManager.unregister(RankService.class);
        }
        profileRegistered = false;
        economyRegistered = false;
        rankRegistered = false;
    }
}
