package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.StatOperation;
import net.lunewatch.rpg.api.stat.Stats;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Entry point for development of engine, this is not included in a production build, anything that adds test content / non engine features should be called here
 * <p>
 * NOTHING in dev/** can be called outside of dev/**, it WILL break.
 */
@Mod(RPGEngine.MODID)
public class DevEntry {
    public DevEntry(IEventBus modBus) {
        RPGEngine.LOGGER.info("Loaded Development entry point, if you are using this as a library then you have done something wrong!");
        var testStat = ModStats.TEST;
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modBus);
        DevInventoryExample.register(modBus);
        DevCurrencyExample.initialize();
        DevMobExample.initialize();

        Stats.engine().registerProvider(Identifier.fromNamespaceAndPath(RPGEngine.MODID, "player_bonus"),
                (entity, changes) -> {
                    if (entity instanceof Player) {
                        changes.add(testStat, StatOperation.ADD, 2);
                    }
                });
    }

}
