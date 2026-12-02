package net.lunewatch.rpg.api.health;

import net.minecraft.world.entity.player.Player;

/**
 * Optional, global player damage interception. Consumers must listen for
 * {@link net.lunewatch.rpg.api.event.StatDamageEvent.onDamage} and implement
 * custom damage handling, or players will be invulnerable.
 */
public final class HealthOverride {
    private static boolean enabled;

    private HealthOverride() {}

    /** Enables player damage interception for this process. */
    public static void enable() {
        enabled = true;
    }

    /** @return whether damage interception has been enabled */
    public static boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets vanilla player health when interception is enabled; does nothing otherwise.
     * @param player player whose vanilla health should be updated
     * @param health new health value, subject to Minecraft's health handling
     */
    public static void updateHealth(Player player, float health) {
        if (enabled) player.setHealth(health);
    }
}
