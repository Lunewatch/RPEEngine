package net.lunewatch.rpg.statengine;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.item.ItemStatProvider;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class StatEngineEvents {
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity) {
            StatEngineImpl.INSTANCE.attach(entity);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity) {
            StatEngineImpl.INSTANCE.detach(entity);
        }
    }

    @SubscribeEvent
    public static void equipmentChanged(LivingEquipmentChangeEvent event) {
        StatEngineImpl.INSTANCE.invalidateProvider(event.getEntity(), ItemStatProvider.ID);
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        StatEngineImpl.INSTANCE.flush(event.getServer());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        StatEngineImpl.INSTANCE.stop();
    }
}
