package net.lunewatch.rpg.api.stat;

import java.util.function.Consumer;

import net.lunewatch.rpg.api.item.StatMod;
import net.minecraft.world.entity.LivingEntity;

/**
 * A source of stat mods: levels, upgrades, equipment, buffs, anything. Register one with
 * Stats.engine().registerStatProvider(...) during mod initialisation.
 *
 * <pre>
 * Stats.engine().registerStatProvider(LEVELS, (entity, out) -> {
 *     if (entity instanceof Player player) {
 *         int level = ModStats.LEVEL.get(player).level();
 *         out.accept(StatMod.of(STRENGTH, Component.literal("Strength"), level * 2));
 *     }
 * });
 * </pre>
 *
 * Rules for implementations:
 * - Derive mods from the entity's current state each call. Do not keep your own list; that is
 *   what keeps bonuses from getting stuck after death, logout or removal.
 * - Be cheap and side-effect free: this can run often, and on both client and server. Read only
 *   state that is synced to the client if the result is shown in a HUD.
 * - Mods without a source are stamped with the id you registered under.
 */
@FunctionalInterface
public interface StatProvider {
    void provide(LivingEntity entity, Consumer<StatMod> out);
}