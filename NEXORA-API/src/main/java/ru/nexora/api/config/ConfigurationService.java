package ru.nexora.api.config;

import ru.nexora.api.service.NexoraService;

import java.util.List;
import java.util.Optional;

/**
 * Typed configuration access contract for feature plugins.
 * Implementations own file format, defaults, reload and persistence behavior.
 */
public interface ConfigurationService extends NexoraService {

    Optional<String> getString(String path);
    String getString(String path, String defaultValue);

    Optional<Integer> getInt(String path);
    int getInt(String path, int defaultValue);

    Optional<Boolean> getBoolean(String path);
    boolean getBoolean(String path, boolean defaultValue);

    Optional<Double> getDouble(String path);
    double getDouble(String path, double defaultValue);

    List<String> getStringList(String path);

    void set(String path, Object value);
    boolean contains(String path);
    boolean remove(String path);

    /** Reloads values from the backing store. */
    void reload();

    /** Persists current values to the backing store. */
    void save();
}
