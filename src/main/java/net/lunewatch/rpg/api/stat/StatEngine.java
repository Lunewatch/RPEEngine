package net.lunewatch.rpg.api.stat;

import java.util.function.Function;

import net.minecraft.world.entity.player.Player;

/**
 * The public face of the stat engine. Get the instance from Stats.engine().
 * Anything not on this interface is internal and may change without notice.
 */
public interface StatEngine {

    /**
     * Registers a tick handler. Must be called during mod initialisation, on the common side.
     * If no tick handler is registered, the engine will not tick the stat.
     * @param tickFunction the tick function to register
     */
    void registerTickHandler(Function<StatTickContext, Boolean> tickFunction);

    /**
     * Registers a reset handler. Must be called during mod initialisation, on the common side.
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
     * How many ticks between each stat tick. This is the same for all stats.
     * @return the tick interval
     */
    int getTickInterval();
}