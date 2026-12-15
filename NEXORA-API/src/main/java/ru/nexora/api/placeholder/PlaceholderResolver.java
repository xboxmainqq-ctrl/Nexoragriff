package ru.nexora.api.placeholder;

/** Resolves one named placeholder for a supplied context. */
@FunctionalInterface
public interface PlaceholderResolver {

    /**
     * @return resolved text, or null when this resolver has no value
     */
    String resolve(PlaceholderContext context);
}
