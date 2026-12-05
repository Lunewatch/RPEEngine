package net.lunewatch.rpg.api.currency;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.registry.ModAttachments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public final class CurrencyEvents {
    private CurrencyEvents() {}

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            if (event.getEntity().getExistingData(ModAttachments.CURRENCIES).isPresent()) {
                event.getEntity().syncData(ModAttachments.CURRENCIES);
            } else {
                event.getEntity().getData(ModAttachments.CURRENCIES);
            }
        }
    }
}
