package net.lunewatch.rpg.event;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.event.StatDamageEvent;
import net.lunewatch.rpg.statengine.StatEngineImpl;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class DamageEvents {
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (StatEngineImpl.INSTANCE.isHealthOverrideEnabled()) {
                StatDamageEvent.onDamage damageEvent = new StatDamageEvent.onDamage(event.getAmount(), event.getSource(), player);
                NeoForge.EVENT_BUS.post(damageEvent);

                if (!damageEvent.isCanceled()) {
                    player.level().broadcastDamageEvent(player, event.getSource());
                }

                event.setCanceled(true);
            }
        }
    }
}
