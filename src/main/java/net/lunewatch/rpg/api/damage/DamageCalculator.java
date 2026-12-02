package net.lunewatch.rpg.api.damage;

import net.minecraft.world.entity.Entity;
import org.apache.commons.lang3.function.TriFunction;

public final class DamageCalculator {
    public static TriFunction<Entity, Entity, Double, Double> damageProvider = (attacker, target, baseDamage) -> 0.0;

    private DamageCalculator() {}


    /**
     * Registers a damage provider function that calculates the final damage based on the attacker, target, and base damage.
     * @param provider the function that calculates the final damage
     */
    public static void registerProvider(TriFunction<Entity, Entity, Double, Double> provider) {
        damageProvider = provider;
    }


    /**
     * Calculates the final damage based on the attacker, target, and base damage.
     * @param attacker the entity dealing the damage
     * @param target the entity receiving the damage
     * @param baseDamage the initial damage value before any modifications
     * @return the final calculated damage
     */
    public static double calculateDamage(Entity attacker, Entity target, double baseDamage) {
        return damageProvider.apply(attacker, target, baseDamage);
    }
}
