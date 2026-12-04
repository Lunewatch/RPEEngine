package net.lunewatch.rpg.api.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** Base event for damage intercepted by the optional health override. */
public abstract class StatDamageEvent extends Event {
    private final Player player;

    /**
     * Creates an event associated with a player.
     * @param player player associated with the event
     */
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
     * Fired on the server when player damage is intercepted by the health
     * override and no player damage handler is registered. No damage is applied
     * by the engine; canceling suppresses the damage broadcast, but vanilla
     * damage is canceled regardless.
     */
    public static class onDamage extends StatDamageEvent implements ICancellableEvent {
        private final double damage;
        private final DamageSource source;

        /**
         * Creates a new onDamage event.
         * @param damage the amount of damage the player is taking
         * @param source the source of the damage
         * @param player the player taking the damage
         */
        public onDamage(double damage, DamageSource source, Player player) {
            super(player);
            this.damage = damage;
            this.source = source;
        }

        /** Creates an event with a vanilla float damage value. */
        public onDamage(float damage, DamageSource source, Player player) {
            this((double) damage, source, player);
        }

        /**
         * Gets the amount of damage as a float, for compatibility.
         * @return the amount of damage, possibly infinite if it exceeds the float range
         */
        public float getDamage() {
            return (float) damage;
        }

        /** Returns the full-precision damage, including values larger than a float. */
        public double getExactDamage() {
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
