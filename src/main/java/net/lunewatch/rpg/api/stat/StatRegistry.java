package net.lunewatch.rpg.api.stat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

/** Register numeric definitions during common mod initialization. */
public final class StatRegistry {
    private static final Map<Identifier, NumericStat> STATS = new ConcurrentHashMap<>();
    private static volatile List<NumericStat> definitions = List.of();
    private final String namespace;

    /**
     * Creates a registry facade for definitions in a mod's namespace.
     * @param namespace namespace used when registering stat names
     */
    public StatRegistry(String namespace) {
        this.namespace = namespace;
    }

    /**
     * Registers a stat visible to both server and tracking clients.
     * @param name stat path within this registry's namespace
     * @param defaultValue shared starting value
     * @param min shared starting minimum
     * @param max shared starting maximum
     * @return registered definition
     * @throws IllegalArgumentException if the identifier is invalid or duplicated,
     *         the numbers are not finite, or the default is outside the bounds
     */
    public NumericStat register(String name, double defaultValue, double min, double max) {
        return register(name, defaultValue, min, max, NumericStat.Visibility.BOTH);
    }

    /**
     * Registers a stat with explicit client visibility.
     * @param name stat path within this registry's namespace
     * @param defaultValue shared starting value
     * @param min shared starting minimum
     * @param max shared starting maximum
     * @param visibility whether the effective state is synchronized to clients
     * @return registered definition
     * @throws IllegalArgumentException if the identifier is invalid or duplicated,
     *         the numbers are not finite, or the default is outside the bounds
     */
    public NumericStat register(String name, double defaultValue, double min, double max,
                                NumericStat.Visibility visibility) {
        NumericStat stat = new NumericStat(Identifier.fromNamespaceAndPath(namespace, name),
                defaultValue, min, max, visibility);
        synchronized (STATS) {
            if (STATS.putIfAbsent(stat.id(), stat) != null) {
                throw new IllegalArgumentException("Duplicate stat " + stat.id());
            }
            definitions = STATS.values().stream()
                    .sorted((a, b) -> a.id().toString().compareTo(b.id().toString())).toList();
        }
        return stat;
    }

    /**
     * Finds a registered definition.
     * @param id namespaced stat identifier
     * @return the definition, or an empty optional if not registered
     */
    public static Optional<NumericStat> find(Identifier id) {
        return Optional.ofNullable(STATS.get(id));
    }

    /**
     * Returns an immutable snapshot of definitions sorted by identifier.
     * @return registered numeric definitions
     */
    public static List<NumericStat> all() {
        return definitions;
    }
}
