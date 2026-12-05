package net.lunewatch.rpg.api.currency;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

/**
 * Registry facade for a namespace. Register the same definitions on both
 * physical sides during mod initialization.
 */
public final class CurrencyRegistry {
    private static final Map<Identifier, Currency> DEFINITIONS = new ConcurrentHashMap<>();
    /** Live, read-only view of all registered definitions. */
    public static final Map<Identifier, Currency> CURRENCIES = Collections.unmodifiableMap(DEFINITIONS);
    private final String namespace;

    /**
     * Creates a facade for the given namespace.
     * @param namespace namespace used when registering currency paths
     * @throws NullPointerException if the namespace is null
     */
    public CurrencyRegistry(String namespace) {
        this.namespace = Objects.requireNonNull(namespace, "namespace");
    }

    /**
     * Registers a definition with a namespaced identifier.
     * @param name currency path within this facade's namespace
     * @param currency display information, starting value, and rules
     * @return the registered definition
     * @throws IllegalArgumentException if the identifier is invalid or already registered
     * @throws NullPointerException if the currency is null
     */
    public Currency register(String name, Currency currency) {
        Identifier id = Identifier.fromNamespaceAndPath(namespace, name);
        Objects.requireNonNull(currency, "currency");
        if (DEFINITIONS.putIfAbsent(id, currency) != null) {
            throw new IllegalArgumentException("Duplicate currency " + id);
        }
        return currency;
    }

    /**
     * Finds a registered definition.
     * @param id namespaced currency identifier
     * @return the definition, or empty if it is not registered
     * @throws NullPointerException if the identifier is null
     */
    public static Optional<Currency> find(Identifier id) {
        return Optional.ofNullable(DEFINITIONS.get(Objects.requireNonNull(id, "id")));
    }
}
