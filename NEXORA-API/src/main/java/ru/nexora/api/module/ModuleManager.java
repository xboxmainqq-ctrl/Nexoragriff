package ru.nexora.api.module;

import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.Logger;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registers and controls API modules in deterministic registration order.
 */
public final class ModuleManager {

    private final Logger logger;
    private final Map<String, NEXORAModule> modules = new LinkedHashMap<>();

    public ModuleManager(Plugin plugin) {
        this.logger = plugin.getLogger();
    }

    public boolean register(NEXORAModule module) {
        if (module == null || module.getName() == null || module.getName().isBlank()) {
            throw new IllegalArgumentException("Module and module name must not be null or blank");
        }

        String key = normalize(module.getName());
        if (modules.containsKey(key)) {
            logger.warning("Module already registered: " + module.getName());
            return false;
        }

        modules.put(key, module);
        logger.info("Registered module: " + module.getName());
        return true;
    }

    public boolean enable(String name) {
        NEXORAModule module = modules.get(normalize(name));
        if (module == null) {
            return false;
        }

        try {
            module.onEnable();
            logger.info("Enabled module: " + module.getName());
            return true;
        } catch (Exception exception) {
            logger.error("Could not enable module " + module.getName(), exception);
            return false;
        }
    }

    public void disableAll() {
        for (NEXORAModule module : modules.values()) {
            try {
                module.onDisable();
                logger.info("Disabled module: " + module.getName());
            } catch (Exception exception) {
                logger.error("Could not disable module " + module.getName(), exception);
            }
        }
    }

    public NEXORAModule get(String name) {
        return modules.get(normalize(name));
    }

    public Collection<NEXORAModule> getModules() {
        return Collections.unmodifiableCollection(modules.values());
    }

    private String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Module name must not be null or blank");
        }
        return name.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
