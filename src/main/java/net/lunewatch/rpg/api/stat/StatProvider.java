package net.lunewatch.rpg.api.stat;

import net.minecraft.world.entity.LivingEntity;

/**
 * Server-side, side-effect-free source of changes derived from current entity state.
 * Do not retain the collector or recursively read or invalidate the same
 * entity's stats. Invalidate the provider when its inputs change.
 */
@FunctionalInterface
public interface StatProvider {
    /**
     * Emits this provider's complete current contribution set for an entity.
     * Previously emitted changes are replaced by this invocation's results.
     * @param entity server-side living entity being calculated
     * @param changes collector valid for this invocation
     */
    void provide(LivingEntity entity, StatChanges changes);
}
