package net.lunewatch.rpg.statengine;

import net.lunewatch.rpg.RPGEngine;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class StatEngineEvents {
    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        RPGEngine.statEngine.tick(event.getServer());
    }

    @SubscribeEvent
    public static void attach(PlayerEvent.PlayerLoggedInEvent event) {
        RPGEngine.statEngine.attach(event.getEntity());
    }

    @SubscribeEvent
    public static void detach(PlayerEvent.PlayerLoggedOutEvent event) {
        RPGEngine.statEngine.detach(event.getEntity());
    }
}
