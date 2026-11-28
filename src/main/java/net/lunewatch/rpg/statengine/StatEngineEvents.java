package net.lunewatch.rpg.statengine;

import net.lunewatch.rpg.RPGEngine;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class StatEngineEvents {
    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        StatEngineImpl.INSTANCE.tick(event.getServer());
    }

    @SubscribeEvent
    public static void attach(PlayerEvent.PlayerLoggedInEvent event) {
        StatEngineImpl.INSTANCE.attach(event.getEntity());
    }

    @SubscribeEvent
    public static void detach(PlayerEvent.PlayerLoggedOutEvent event) {
        StatEngineImpl.INSTANCE.detach(event.getEntity());
    }

    @SubscribeEvent
    public static void load(ServerStartedEvent event) {
        StatEngineImpl.INSTANCE.loadAfterStart();
    }

}
