package ru.nexora.data;

import cn.nukkit.plugin.PluginBase;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;
import ru.nexora.api.economy.PremiumCurrencyService;
import ru.nexora.api.player.PlayerProfileService;
import ru.nexora.api.rank.RankService;
import ru.nexora.api.rank.DonorRankService;
import ru.nexora.api.service.ServiceManager;
import ru.nexora.api.service.ServiceRegistration;

import java.nio.file.Files;
import java.nio.file.Path;

/** SQLite persistence provider for NEXORA_API. */
public final class NEXORAData extends PluginBase {
    private SQLiteDataStore store;
    private ServiceManager serviceManager;
    private ServiceRegistration<PlayerProfileService> profileRegistration;
    private ServiceRegistration<EconomyService> economyRegistration;
    private ServiceRegistration<PremiumCurrencyService> premiumCurrencyRegistration;
    private ServiceRegistration<RankService> rankRegistration;
    private ServiceRegistration<DonorRankService> donorRankRegistration;

    @Override
    public void onEnable() {
        NEXORAAPI api = NEXORAAPI.getInstance();
        if (api == null || api.getServiceManager() == null) {
            getLogger().error("NEXORA_API is not initialized. NEXORA_DATA cannot start.");
            getServer().getPluginManager().disablePlugin(this);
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
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        serviceManager = api.getServiceManager();
        profileRegistration = serviceManager.registerScoped(PlayerProfileService.class, store).orElse(null);
        economyRegistration = serviceManager.registerScoped(EconomyService.class, store).orElse(null);
        premiumCurrencyRegistration = serviceManager.registerScoped(PremiumCurrencyService.class, store).orElse(null);
        rankRegistration = serviceManager.registerScoped(RankService.class, store).orElse(null);
        donorRankRegistration = serviceManager.registerScoped(DonorRankService.class, store).orElse(null);

        if (profileRegistration == null || economyRegistration == null || premiumCurrencyRegistration == null || rankRegistration == null || donorRankRegistration == null) {
            unregisterOwnedServices();
            store.close();
            store = null;
            getLogger().error("A NEXORA data service is already registered. "
                    + "NEXORA_DATA stopped to avoid replacing another provider.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getLogger().info("NEXORA_DATA v1.0.0 enabled. SQLite database: "
                + getDataFolder().toPath().resolve("data.db").toAbsolutePath());
        getLogger().info("Registered services: PlayerProfileService, EconomyService, PremiumCurrencyService, RankService, DonorRankService.");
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
        if (profileRegistration != null) {
            profileRegistration.close();
            profileRegistration = null;
        }
        if (economyRegistration != null) {
            economyRegistration.close();
            economyRegistration = null;
        }
        if (premiumCurrencyRegistration != null) {
            premiumCurrencyRegistration.close();
            premiumCurrencyRegistration = null;
        }
        if (rankRegistration != null) {
            rankRegistration.close();
            rankRegistration = null;
        }
        if (donorRankRegistration != null) {
            donorRankRegistration.close();
            donorRankRegistration = null;
        }
    }
}
