package net.lunewatch.rpg;

import net.lunewatch.rpg.statengine.StatEngine;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

@Mod(RPGEngine.MODID)
public class RPGEngine {
    public static final String MODID = "rpgengine";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static StatEngine statEngine;


    public RPGEngine(IEventBus modEventBus, ModContainer modContainer) {
        RPGEngine.statEngine = new StatEngine();
        modEventBus.addListener(this::commonSetup);

        NeoForge.EVENT_BUS.register(this);


        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("HELLO FROM COMMON SETUP");
    }


    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("HELLO from server starting");
    }
}
