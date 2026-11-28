package net.lunewatch.rpg.api.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * StatEngine events.
 */
public abstract class StatDamageEvent extends Event {
    private final Player player;

    protected StatDamageEvent(Player player) {
        this.player = player;
    }

    /**
     * Gets the player associated with this event.
     * @return the player
     */
    public Player getPlayer() {
        return player;
    }

    /**
     * Fired when a player takes damage and health override is enabled.
     * No damage is applied by the StatEngine.
     */
    public static class onDamage extends StatDamageEvent implements ICancellableEvent {
        private final float damage;
        private final DamageSource source;

        /**
         * Creates a new onDamage event.
         * @param damage the amount of damage the player is taking
         * @param source the source of the damage
         * @param player the player taking the damage
         */
        public onDamage(float damage, DamageSource source, Player player) {
            super(player);
            this.damage = damage;
            this.source = source;
        }

        /**
         * Gets the amount of damage the player is taking.
         * @return the amount of damage
         */
        public float getDamage() {
            return damage;
        }

        /**
         * Gets the source of the damage.
         * @return the damage source
         */
        public DamageSource getSource() {
            return source;
        }
    }
}
