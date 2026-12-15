package ru.nexora.api;

import cn.nukkit.plugin.PluginBase;
import ru.nexora.api.event.NEXORAEventBus;
import ru.nexora.api.event.platform.NukkitEventBridge;
import ru.nexora.api.gui.NexoraMenuService;
import ru.nexora.api.item.DefaultNexoraItemRegistry;
import ru.nexora.api.item.NexoraItemRegistry;
import ru.nexora.api.platform.NukkitMenuService;
import ru.nexora.api.module.ModuleManager;
import ru.nexora.api.platform.NexoraPlatform;
import ru.nexora.api.platform.NukkitPlatformService;
import ru.nexora.api.platform.NexoraWorldService;
import ru.nexora.api.platform.NukkitWorldService;
import ru.nexora.api.placeholder.DefaultPlaceholderService;
import ru.nexora.api.placeholder.PlaceholderService;
import ru.nexora.api.service.ServiceManager;

/**
 * Main entry point for the NEXORA API plugin.
 */
public final class NEXORAAPI extends PluginBase {

    public static final String API_VERSION = "2.4.0";

    private static NEXORAAPI instance;
    private ModuleManager moduleManager;
    private ServiceManager serviceManager;
    private NEXORAEventBus eventBus;
    private NukkitEventBridge eventBridge;
    private NukkitMenuService menuService;
    private NexoraItemRegistry itemRegistry;

    @Override
    public void onEnable() {
        instance = this;
        this.serviceManager = new ServiceManager();
        this.moduleManager = new ModuleManager(this);
        this.eventBus = new NEXORAEventBus(getLogger());
        this.eventBridge = new NukkitEventBridge(this, eventBus);
        this.menuService = new NukkitMenuService(this);
        this.itemRegistry = new DefaultNexoraItemRegistry();
        this.serviceManager.register(PlaceholderService.class, new DefaultPlaceholderService());
        this.serviceManager.register(NexoraPlatform.class, new NukkitPlatformService(getServer()));
        this.serviceManager.register(NexoraWorldService.class, new NukkitWorldService(getServer()));
        this.serviceManager.register(NexoraMenuService.class, menuService);
        this.serviceManager.register(NexoraItemRegistry.class, itemRegistry);

        getLogger().info("NEXORA API v" + API_VERSION + " enabled.");
        getLogger().info("Service registry initialized.");
        getLogger().info("Module system initialized.");
        getLogger().info("Event bus initialized.");
        getLogger().info("Nukkit-to-NEXORA event bridge initialized.");
        getLogger().info("Placeholder service initialized.");
        getLogger().info("NEXORA platform facade initialized.");
        getLogger().info("NEXORA world service initialized.");
        getLogger().info("NEXORA virtual menu service initialized.");
        getLogger().info("NEXORA custom item registry initialized.");
    }

    @Override
    public void onDisable() {
        if (menuService != null) {
            menuService.shutdown();
            menuService = null;
        }

        if (moduleManager != null) {
            moduleManager.disableAll();
        }

        if (eventBridge != null) {
            eventBridge.unregister();
            eventBridge = null;
        }

        if (eventBus != null) {
            eventBus.unregisterAll();
        }

        if (serviceManager != null) {
            serviceManager.clear();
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

    public ServiceManager getServiceManager() {
        return serviceManager;
    }

    public NEXORAEventBus getEventBus() {
        return eventBus;
    }

    /** Returns the platform facade; feature plugins should use it instead of Nukkit APIs. */
    public NexoraPlatform getPlatform() {
        return serviceManager.require(NexoraPlatform.class);
    }

    /** Returns the platform-neutral virtual menu service. */
    public NexoraMenuService getMenus() {
        return serviceManager.require(NexoraMenuService.class);
    }

    /** Returns the platform-neutral loaded-world service. */
    public NexoraWorldService getWorlds() {
        return serviceManager.require(NexoraWorldService.class);
    }

    /** Returns the shared registry of NEXORA custom item definitions. */
    public NexoraItemRegistry getItems() {
        return serviceManager.require(NexoraItemRegistry.class);
    }
}
