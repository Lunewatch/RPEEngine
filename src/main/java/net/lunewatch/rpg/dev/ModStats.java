package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatRegistry;

public final class ModStats {
    private static final StatRegistry STATS = new StatRegistry(RPGEngine.MODID);
    public static final NumericStat TEST = STATS.register("test/value", 10, -10000, 10000);
    public static final NumericStat SERVER_ONLY = STATS.register("test/server_only", 7, 0, 100,
            NumericStat.Visibility.SERVER_ONLY);

    private ModStats() {}
}
