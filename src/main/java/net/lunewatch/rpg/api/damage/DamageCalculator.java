package net.lunewatch.rpg.api.damage;

import net.minecraft.world.entity.Entity;
import org.apache.commons.lang3.function.TriFunction;
import java.util.Objects;

/**
 * Global RPG attack damage calculation. Register a provider during initialization;
 * it receives the attacking entity, target, and effective attack stat.
 */
public final class DamageCalculator {
    /** The default provider multiplies base damage by four. Prefer {@link #registerProvider}. */
    public static TriFunction<Entity, Entity, Double, Double> damageProvider = (attacker, target, baseDamage) -> baseDamage;

    private DamageCalculator() {}


    /**
     * Replaces the process-wide provider. Both base damage and its result must
     * be finite and nonnegative; the result must not be null.
     * @param provider function calculating damage from attacker, target, and base damage
     */
    public static void registerProvider(TriFunction<Entity, Entity, Double, Double> provider) {
        damageProvider = Objects.requireNonNull(provider, "provider");
    }


    /**
     * Calculates the final damage based on the attacker, target, and base damage.
     * @param attacker the entity dealing the damage
     * @param target the entity receiving the damage
     * @param baseDamage the initial damage value before any modifications
     * @return the final calculated damage
     * @throws IllegalArgumentException if the base or result is negative or non-finite
     * @throws NullPointerException if the provider or its result is null
     */
    public static double calculateDamage(Entity attacker, Entity target, double baseDamage) {
        if (!Double.isFinite(baseDamage) || baseDamage < 0) {
            throw new IllegalArgumentException("Invalid base damage: " + baseDamage);
        }
        double result = Objects.requireNonNull(Objects.requireNonNull(damageProvider, "damageProvider")
                .apply(attacker, target, baseDamage), "provider result");
        if (!Double.isFinite(result) || result < 0) {
            throw new IllegalArgumentException("Invalid damage provider result: " + result);
        }
        return result;
    }
}
