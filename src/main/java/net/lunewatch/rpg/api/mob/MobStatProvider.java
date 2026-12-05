package net.lunewatch.rpg.api.mob;

import java.util.function.Consumer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Supplies dynamic mob-only modifiers on each stat read. Providers must be
 * side-effect-free, must not retain the collector, and must not recursively
 * read the same entity's mob stats.
 */
@FunctionalInterface
public interface MobStatProvider {
    /**
     * Emits the current modifiers; each must target a stat declared on the mob type.
     * @param entity server-side RPG mob
     * @param changes collector valid for this invocation
     */
    void provide(LivingEntity entity, Consumer<MobStatChange> changes);
}
