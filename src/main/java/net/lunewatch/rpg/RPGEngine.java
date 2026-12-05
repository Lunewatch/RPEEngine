package net.lunewatch.rpg;

import net.lunewatch.rpg.registry.ModDataComponents;
import net.lunewatch.rpg.api.item.ItemStatProvider;
import net.lunewatch.rpg.api.stat.Stats;
import net.lunewatch.rpg.registry.ModAttachments;
import net.lunewatch.rpg.registry.ModMenus;
import net.lunewatch.rpg.mob.MobAttachments;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

@Mod(RPGEngine.MODID)
public class RPGEngine {
    public static final String MODID = "rpgengine";
    public static final Logger LOGGER = LogUtils.getLogger();


    public RPGEngine(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        ModDataComponents.COMPONENTS.register(modEventBus);
        ModAttachments.TYPES.register(modEventBus);
        ModMenus.TYPES.register(modEventBus);
        MobAttachments.TYPES.register(modEventBus);
        Stats.engine().registerProvider(ItemStatProvider.ID, new ItemStatProvider());

        NeoForge.EVENT_BUS.register(this);


    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("HELLO FROM COMMON SETUP");
    }


    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("HELLO from server starting");
    }
}
