package ru.nexora.api.placeholder;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thread-safe built-in placeholder registry.
 *
 * Unknown placeholders are preserved verbatim. Resolver names are
 * case-insensitive and stored in lowercase.
 */
public final class DefaultPlaceholderService implements PlaceholderService {

    private static final Pattern TOKEN_PATTERN =
            Pattern.compile("%([a-zA-Z0-9_.-]+)%");

    private final Map<String, PlaceholderResolver> resolvers = new ConcurrentHashMap<>();

    @Override
    public boolean register(String name, PlaceholderResolver resolver) {
        String key = normalize(name);
        Objects.requireNonNull(resolver, "resolver");
        return resolvers.putIfAbsent(key, resolver) == null;
    }

    @Override
    public boolean unregister(String name) {
        return resolvers.remove(normalize(name)) != null;
    }

    @Override
    public Optional<String> resolve(String name, PlaceholderContext context) {
        Objects.requireNonNull(context, "context");
        PlaceholderResolver resolver = resolvers.get(normalize(name));
        if (resolver == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(resolver.resolve(context));
    }

    @Override
    public String apply(String text, PlaceholderContext context) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(context, "context");

        Matcher matcher = TOKEN_PATTERN.matcher(text);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String token = matcher.group();
            String key = matcher.group(1);
            String replacement = resolve(key, context).orElse(token);
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }

        matcher.appendTail(result);
        return result.toString();
    }

    @Override
    public Set<String> getRegisteredNames() {
        return Set.copyOf(resolvers.keySet());
    }

    private static String normalize(String name) {
        Objects.requireNonNull(name, "name");
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || !normalized.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid placeholder name: " + name);
        }
        return normalized;
    }
}
