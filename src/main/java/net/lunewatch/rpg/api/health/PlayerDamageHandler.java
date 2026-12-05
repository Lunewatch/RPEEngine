package net.lunewatch.rpg.api.health;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Applies already-calculated damage to a consumer-owned player health pool.
 * Invoked on the logical server thread. Implementations own health persistence,
 * death, healing, and any desired cooldowns.
 */
@FunctionalInterface
public interface PlayerDamageHandler {
    /**
     * Applies damage to the player's custom pool.
     * @param player target player
     * @param source original damage source
     * @param damage finite, positive damage after RPG calculation or source filtering
     */
    void damage(ServerPlayer player, DamageSource source, double damage);
}
