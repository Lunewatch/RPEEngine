package net.lunewatch.rpg.api.health;

import java.util.Objects;
import java.util.function.BiPredicate;
import net.lunewatch.rpg.api.event.StatDamageEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Optional, process-wide player damage interception. Consumers must register
 * a damage handler or listen for {@link StatDamageEvent.onDamage} and implement
 * custom damage handling, or intercepted damage will not reduce player health.
 * By default only damage attributed to RPG mobs reaches the handler.
 * Operations involving entities run on the logical server thread.
 */
public final class HealthOverride {
    private static boolean enabled;
    private static PlayerDamageHandler damageHandler;
    private static BiPredicate<LivingEntity, DamageSource> additionalSources = (target, source) -> false;

    private HealthOverride() {}

    /** Enables player damage interception for this process; there is no disable method. */
    public static void enable() {
        enabled = true;
    }

    /**
     * Checks whether player damage is intercepted.
     * @return whether interception is enabled
     */
    public static boolean isEnabled() {
        return enabled;
    }

    /**
     * Registers the consumer that owns player health, replacing any previous handler.
     * Register during initialization. When a handler is present the legacy
     * {@link StatDamageEvent.onDamage} event is not posted.
     * @param handler callback that applies damage to the consumer's pool
     */
    public static void registerDamageHandler(PlayerDamageHandler handler) {
        damageHandler = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Allows additional incoming damage sources to damage custom player and mob
     * pools. RPG mob attacks are always allowed independently of this filter.
     * Register during initialization; the predicate runs on the server thread.
     * This replaces any previous filter, and also applies to mob pools when
     * player health interception is disabled. Allowed non-RPG damage retains
     * the incoming vanilla amount; it does not use the RPG damage provider.
     * @param filter returns true for non-RPG sources allowed to damage the target
     */
    public static void registerAdditionalDamageSources(BiPredicate<LivingEntity, DamageSource> filter) {
        additionalSources = Objects.requireNonNull(filter, "filter");
    }

    /**
     * Evaluates the additional-source filter.
     * @param target potential target
     * @param source incoming source
     * @return whether the source is explicitly allowed
     */
    public static boolean allowsAdditionalDamage(LivingEntity target, DamageSource source) {
        return additionalSources.test(target, source);
    }

    /**
     * Delivers already-calculated custom damage to the registered player pool.
     * If no handler is registered, posts the legacy damage event instead.
     * Does not call the damage provider. The caller is responsible for target
     * immunity, source policy checks, cooldowns, and attack validation.
     * @param player server player whose pool is damaged
     * @param source source passed to the handler or event
     * @param damage finite, nonnegative, already-calculated amount
     * @return false for zero damage or a canceled legacy event; true otherwise,
     *         including when no legacy listener is registered
     * @throws IllegalStateException if the player health override is disabled
     * @throws IllegalArgumentException if damage is invalid
     */
    public static boolean applyDamage(ServerPlayer player, DamageSource source, double damage) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        if (!enabled) throw new IllegalStateException("Player health override is not enabled");
        if (!Double.isFinite(damage) || damage < 0) throw new IllegalArgumentException("Invalid damage: " + damage);
        if (damage == 0) return false;
        if (damageHandler != null) {
            damageHandler.damage(player, source, damage);
        } else {
            StatDamageEvent.onDamage event = new StatDamageEvent.onDamage(damage, source, player);
            NeoForge.EVENT_BUS.post(event);
            if (event.isCanceled()) return false;
        }
        player.level().broadcastDamageEvent(player, source);
        return true;
    }

    /**
     * Sets vanilla player health when interception is enabled; does nothing otherwise.
     * @param player player whose vanilla health should be updated
     * @param health new health value, subject to Minecraft's health handling
     */
    public static void updateHealth(Player player, float health) {
        if (enabled) player.setHealth(health);
    }

    /**
     * Maps a custom health pool onto the player's vanilla health bar.
     * This updates the displayed health only; the consumer owns the pool and
     * must handle death when it reaches zero.
     *
     * @param player server-side player to update
     * @param current finite, nonnegative current custom health
     * @param maximum finite, positive maximum custom health
     */
    public static void syncHealthBar(Player player, double current, double maximum) {
        if (player.level().isClientSide()) throw new IllegalArgumentException("Health bar requires a server player");
        if (!Double.isFinite(current) || current < 0 || !Double.isFinite(maximum) || maximum <= 0) {
            throw new IllegalArgumentException("Invalid custom health pool");
        }
        float displayed = (float) (Math.min(current / maximum, 1.0) * player.getMaxHealth());
        if (current > 0 && displayed == 0) displayed = Float.MIN_VALUE;
        player.setHealth(displayed);
    }
}
