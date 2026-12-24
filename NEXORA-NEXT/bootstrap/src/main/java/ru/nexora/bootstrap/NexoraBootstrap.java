package ru.nexora.bootstrap;

import cn.nukkit.plugin.PluginBase;
import ru.nexora.api.NexoraAPI;
import ru.nexora.api.ServiceRegistry;

/**
 * Initial Nukkit-MOT adapter. Keep server-specific code behind this module;
 * public gameplay modules depend on NEXORA API rather than Nukkit internals.
 */
public final class NexoraBootstrap extends PluginBase {
    private NexoraAPI api;

    @Override
    public void onEnable() {
        ServiceRegistry services = new ServiceRegistry();
        this.api = new NexoraAPI(services);

        getLogger().info("NEXORA Core bootstrap enabled; API " + NexoraAPI.API_VERSION);
        getLogger().warning(
            "Development build: storage, module loader and upstream core fork are not integrated yet."
        );
    }

    @Override
    public void onDisable() {
        if (api != null) {
            api.services().clear();
            api = null;
        }
        getLogger().info("NEXORA Core disabled.");
    }

    public NexoraAPI getNexoraAPI() {
        if (api == null) {
            throw new IllegalStateException("NEXORA API is not initialized");
        }
        return api;
    }
}
