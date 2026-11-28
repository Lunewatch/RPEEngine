package net.lunewatch.rpg.dev;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static net.lunewatch.rpg.RPGEngine.MODID;

public class ModCreativeTabs {
    private ModCreativeTabs() {}

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);


    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("itemGroup." + MODID + ".example_tab"))
            .icon(Items.DIAMOND::getDefaultInstance)
            .displayItems((parameters, output) -> {
                output.accept(ModItems.EXAMPLE_ITEM.get().getDefaultInstance());
            })
            .build());

    /** Core helper. */
    public static DeferredHolder<CreativeModeTab, CreativeModeTab> creativeModeTab(String name) {
        return CREATIVE_MODE_TABS.register(name, () -> CreativeModeTab.builder().title(net.minecraft.network.chat.Component.translatable("itemGroup." + MODID + "." + name)).build());
    }
}

