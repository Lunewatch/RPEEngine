package net.lunewatch.rpg.api.stat;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import net.lunewatch.rpg.api.item.StatMod;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The public face of the stat engine. Get the instance from Stats.engine().
 * Anything not on this interface is internal and may change without notice.
 */
public interface StatEngine {

    /**
     * Registers a tick handler. Must be called during mod initialization, on the common side.
     * If no tick handler is registered, the engine will not tick the stat.
     * @param tickFunction the tick function to register
     */
    void registerTickHandler(Function<StatTickContext, Boolean> tickFunction);

    /**
     * Registers a reset handler. Must be called during mod initialization, on the common side.
     * If no reset handler is registered, the engine cannot reset the stat.
     * @param resetFunction the reset function to register
     */
    void registerResetHandler(Function<Player, Boolean> resetFunction);

    /**
     * Resets the stat for the given player. This will call all registered reset handlers.
     * @param player the player to reset the stat for
     */
    void reset(Player player);

    /**
     * How many ticks between each stat tick.
     * @return the tick interval
     */
    int getTickInterval();

    /**
     * Enable health override, this will override the vanilla health system to use a custom health system. If a custom health system is not implemented the player will be invulnerable
     */
    void enableHealthOverride();

    /**
     * Checks if health override is enabled.
     * @return true if health override is enabled, false otherwise
     */
    boolean isHealthOverrideEnabled();

    /**
     * Update override health for the given player. Only works if health override is enabled.
     * @param player the player to update the health for
     * @param health the new health value
     */
    void updateOverrideHealth(Player player, float health);

    /**
     * Registers a stat provider. Must be called during mod initialization, on the common side.
     * @param id
     * @param priority
     * @param provider
     */
    void registerStatProvider(Identifier id, int priority, StatProvider provider);

    default void registerStatProvider(Identifier id, StatProvider provider) {
        registerStatProvider(id, 0, provider);
    }

    List<StatMod> collectMods(LivingEntity entity);
    List<StatMod> collectMods(LivingEntity entity, Identifier stat);

    /** Tells the engine how to read and write one numeric stat inside a stat container. */
    <T> void bindStat(StatType<T> container, Identifier stat, StatSetter<T> setter);

    /**
     * The one function that applies stats: reads the container's base value, collects mods from
     * every provider, combines them, and returns the effective value. The base is never changed.
     */
    <T> T apply(LivingEntity entity, StatType<T> container);

    /** Applies every bound container for the entity. */
    void refresh(LivingEntity entity);
}