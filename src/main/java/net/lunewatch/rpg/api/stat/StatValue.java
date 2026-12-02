package net.lunewatch.rpg.api.stat;

/**
 * Effective numeric value and its resolved per-entity bounds.
 * @param value finite effective value within the resolved bounds
 * @param min finite resolved minimum
 * @param max finite resolved maximum
 */
public record StatValue(double value, double min, double max) {
    /**
     * Validates an effective value and its bounds.
     * @param value finite effective value within the resolved bounds
     * @param min finite resolved minimum
     * @param max finite resolved maximum
     * @throws IllegalArgumentException if a number is non-finite, the bounds are
     *         reversed, or the value lies outside them
     */
    public StatValue {
        if (!Double.isFinite(value) || !Double.isFinite(min) || !Double.isFinite(max)
                || min > max || value < min || value > max) {
            throw new IllegalArgumentException("Invalid effective stat value or bounds");
        }
    }
}
