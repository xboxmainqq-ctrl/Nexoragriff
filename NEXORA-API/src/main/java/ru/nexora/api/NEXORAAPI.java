package ru.nexora.api;

import cn.nukkit.plugin.PluginBase;
import ru.nexora.api.module.ModuleManager;

/**
 * Main entry point for the NEXORA API plugin.
 */
public final class NEXORAAPI extends PluginBase {

    private static NEXORAAPI instance;
    private ModuleManager moduleManager;

    @Override
    public void onEnable() {
        instance = this;
        this.moduleManager = new ModuleManager(this);

        getLogger().info("NEXORA API v" + getDescription().getVersion() + " enabled.");
        getLogger().info("Module system initialized.");
    }

    @Override
    public void onDisable() {
        if (moduleManager != null) {
            moduleManager.disableAll();
        }

        getLogger().info("NEXORA API disabled.");
        instance = null;
    }

    public static NEXORAAPI getInstance() {
        return instance;
    }

    public ModuleManager getModuleManager() {
        return moduleManager;
    }
}
