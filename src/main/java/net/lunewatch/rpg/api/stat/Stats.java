package net.lunewatch.rpg.api.stat;

import net.lunewatch.rpg.statengine.StatEngineImpl;

/**
 * Access point for the stat engine.
 */
public final class Stats {
    private Stats() {}

    /**
     * Gets the stat engine instance.
     *
     * @return the stat engine instance
     */
    public static StatEngine engine() {
        return StatEngineImpl.INSTANCE;
    }
}