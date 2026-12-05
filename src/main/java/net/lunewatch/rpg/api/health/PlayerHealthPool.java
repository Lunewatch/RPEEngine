package net.lunewatch.rpg.api.health;

import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/**
 * Reusable in-memory player health pool. It owns current health, scales the
 * vanilla heart bar to it, and plugs into {@link HealthOverride} damage and
 * vanilla healing. Values are not persisted: a pool starts at the player's
 * current vanilla health percentage of the maximum.
 */
public final class PlayerHealthPool {
    private final ToDoubleFunction<Player> maxHealth;
    private final Map<Player, Double> pools = new WeakHashMap<>();
    private boolean notify;

    /**
     * Creates a pool.
     * @param maxHealth function returning a player's finite, positive maximum health
     */
    public PlayerHealthPool(ToDoubleFunction<Player> maxHealth) {
        this.maxHealth = Objects.requireNonNull(maxHealth, "maxHealth");
    }

    /**
     * Registers this pool as the {@link HealthOverride} damage handler,
     * redirects vanilla healing into it, and enables the override.
     * @param notifyPlayer whether to chat the new health after each hit
     * @return this pool
     */
    public PlayerHealthPool install(boolean notifyPlayer) {
        notify = notifyPlayer;
        HealthOverride.registerDamageHandler(this::damage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingHealEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && HealthOverride.isEnabled()) {
                heal(player, event.getAmount());
                event.setAmount(0);
            }
        });
        HealthOverride.enable();
        return this;
    }

    /**
     * Gets the maximum health.
     * @param player player to query
     * @return maximum health
     */
    public double max(Player player) {
        return maxHealth.applyAsDouble(player);
    }

    /**
     * Gets current health.
     * @param player player to query
     * @return current health, clamped to the maximum
     */
    public double health(Player player) {
        double maximum = max(player);
        double current = pools.computeIfAbsent(player, p -> maximum * (p.getHealth() / p.getMaxHealth()));
        current = Math.min(current, maximum);
        pools.put(player, current);
        return current;
    }

    /**
     * Heals a living player up to the maximum and updates the heart bar.
     * @param player player to heal
     * @param amount nonnegative amount
     */
    public void heal(Player player, double amount) {
        if (!player.isAlive()) return;
        double maximum = max(player);
        double healed = health(player) + Math.min(amount, maximum - health(player));
        pools.put(player, healed);
        HealthOverride.syncHealthBar(player, healed, maximum);
    }

    /**
     * Deals damage, records combat, updates the heart bar, and kills at zero.
     * Matches {@link PlayerDamageHandler}.
     * @param player damaged player
     * @param source damage source
     * @param damage finite, nonnegative damage
     */
    public void damage(ServerPlayer player, DamageSource source, double damage) {
        if (!Double.isFinite(damage) || damage < 0) throw new IllegalArgumentException("Invalid player damage: " + damage);
        double maximum = max(player);
        double remaining = Math.max(0, health(player) - damage);
        pools.put(player, remaining);
        if (damage > 0) {
            player.getCombatTracker().recordDamage(source, (float) Math.min(damage, Float.MAX_VALUE));
            if (source.getEntity() instanceof LivingEntity attacker) player.setLastHurtByMob(attacker);
        }
        HealthOverride.syncHealthBar(player, remaining, maximum);
        if (remaining == 0) player.die(source);
        if (notify) player.sendSystemMessage(Component.literal("RPG health: " + remaining + " / " + maximum));
    }
}
