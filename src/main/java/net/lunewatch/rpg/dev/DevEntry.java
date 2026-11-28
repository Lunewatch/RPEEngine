package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.event.StatChangeEvent;
import net.lunewatch.rpg.api.event.StatDamageEvent;
import net.lunewatch.rpg.api.stat.StatType;
import net.lunewatch.rpg.api.stat.Stats;
import net.lunewatch.rpg.dev.attachments.TestAttachment;
import net.lunewatch.rpg.dev.handlers.TestAttachmentHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Entry point for development of engine, this is not included in a production build, anything that adds test content / non engine features should be called here
 * <p>
 * NOTHING in dev/** can be called outside of dev/**, it WILL break.
 */
@Mod(RPGEngine.MODID)
public class DevEntry {
    public DevEntry(IEventBus modBus) {
        RPGEngine.LOGGER.info("Loaded Development entry point, if you are using this as a library then you have done something wrong!");
        ModStats.STATS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modBus);

        Stats.engine().enableHealthOverride();

        NeoForge.EVENT_BUS.register(this);

        TestAttachmentHandler.INSTANCE.register();
    }

    @SubscribeEvent
    public void onDamage(StatDamageEvent.onDamage event) {
        event.getPlayer().sendSystemMessage(Component.literal("You took damage! " + event.getDamage() + " from " + event.getSource().getMsgId()));
    }

}
