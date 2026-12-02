package net.lunewatch.rpg.gui;

import net.lunewatch.rpg.RPGEngine;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public final class ChestGuiEvents {
    private ChestGuiEvents() {
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.containerMenu instanceof ChestGuiMenu) {
            player.doCloseContainer();
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerRespawnPositionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.containerMenu instanceof ChestGuiMenu) {
            player.doCloseContainer();
        }
    }
}
