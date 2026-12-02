package net.lunewatch.rpg.api.stat;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A shared numeric definition; no per-entity base value is stored.
 * Register definitions through {@link StatRegistry} before using them.
 * @param id namespaced stat identifier
 * @param defaultValue finite shared starting value within the initial bounds
 * @param min finite shared starting minimum
 * @param max finite shared starting maximum
 * @param visibility whether effective state is synchronized to clients
 */
public record NumericStat(Identifier id, double defaultValue, double min, double max, Visibility visibility) {
    /** Controls whether the effective stat state is sent to tracking clients. */
    public enum Visibility {
        /** Server-authoritative value is synchronized to clients. */
        BOTH,
        /** Value and bounds remain on the server. */
        SERVER_ONLY
    }

    /**
     * Validates a numeric definition.
     * @param id namespaced stat identifier
     * @param defaultValue finite shared starting value within the initial bounds
     * @param min finite shared starting minimum
     * @param max finite shared starting maximum
     * @param visibility whether effective state is synchronized to clients
     * @throws IllegalArgumentException if the values are non-finite, the bounds
     *         are reversed, or the default is outside the bounds
     * @throws NullPointerException if the identifier or visibility is null
     */
    public NumericStat {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(visibility, "visibility");
        if (!Double.isFinite(defaultValue) || !Double.isFinite(min) || !Double.isFinite(max)
                || min > max || defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("Invalid default or bounds for stat " + id);
        }
    }
}
