package ru.nexora.api.module;

import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Registers and controls API modules in deterministic registration order.
 */
public final class ModuleManager {

    private final Logger logger;
    private final Map<String, NEXORAModule> modules = new LinkedHashMap<>();
    private final Set<String> enabledModules = new LinkedHashSet<>();

    public ModuleManager(Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin must not be null");
        }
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
        String key = normalize(name);
        NEXORAModule module = modules.get(key);
        if (module == null) {
            return false;
        }
        if (enabledModules.contains(key)) {
            return true;
        }

        try {
            module.onEnable();
            enabledModules.add(key);
            logger.info("Enabled module: " + module.getName());
            return true;
        } catch (Exception exception) {
            logger.error("Could not enable module " + module.getName(), exception);
            return false;
        }
    }

    public boolean disable(String name) {
        String key = normalize(name);
        NEXORAModule module = modules.get(key);
        if (module == null || !enabledModules.contains(key)) {
            return false;
        }

        try {
            module.onDisable();
            enabledModules.remove(key);
            logger.info("Disabled module: " + module.getName());
            return true;
        } catch (Exception exception) {
            logger.error("Could not disable module " + module.getName(), exception);
            return false;
        }
    }

    /** Disables enabled modules in reverse registration order. */
    public void disableAll() {
        List<String> keys = new ArrayList<>(enabledModules);
        Collections.reverse(keys);
        for (String key : keys) {
            disable(key);
        }
    }

    /** Removes a module. An enabled module must be disabled successfully first. */
    public boolean unregister(String name) {
        String key = normalize(name);
        if (enabledModules.contains(key) && !disable(key)) {
            return false;
        }
        return modules.remove(key) != null;
    }

    public NEXORAModule get(String name) {
        return modules.get(normalize(name));
    }

    public boolean isRegistered(String name) {
        return modules.containsKey(normalize(name));
    }

    public boolean isEnabled(String name) {
        return enabledModules.contains(normalize(name));
    }

    public Collection<NEXORAModule> getModules() {
        return Collections.unmodifiableList(new ArrayList<>(modules.values()));
    }

    public int size() {
        return modules.size();
    }

    private String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Module name must not be null or blank");
        }
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
