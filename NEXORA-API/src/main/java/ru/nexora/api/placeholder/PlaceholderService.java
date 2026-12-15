package ru.nexora.api.placeholder;

import ru.nexora.api.service.NexoraService;

import java.util.Optional;
import java.util.Set;

/**
 * Shared placeholder registry contract for TAB, HUD, menus and messages.
 * Names are expected without surrounding percent signs, e.g. "player_name".
 */
public interface PlaceholderService extends NexoraService {

    boolean register(String name, PlaceholderResolver resolver);

    boolean unregister(String name);

    Optional<String> resolve(String name, PlaceholderContext context);

    /** Replaces all registered placeholders in a text template. */
    String apply(String text, PlaceholderContext context);

    Set<String> getRegisteredNames();
}
