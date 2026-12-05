package net.lunewatch.rpg.mob;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public final class MobEvents {
    private MobEvents() {}

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity) {
            RpgMobs.configure(entity);
        }
    }
}
