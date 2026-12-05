package net.lunewatch.rpg;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.lunewatch.rpg.api.inventory.client.RPGScreens;
import net.lunewatch.rpg.registry.ModMenus;

@Mod(value = RPGEngine.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = RPGEngine.MODID, value = Dist.CLIENT)
public class RPGEngineClient {
    public RPGEngineClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        RPGEngine.LOGGER.info("HELLO FROM CLIENT SETUP");
        RPGEngine.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.INVENTORY.get(), RPGScreens::create);
    }
}
