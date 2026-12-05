package net.lunewatch.rpg.registry;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.inventory.RPGInventoryMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(Registries.MENU, RPGEngine.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<RPGInventoryMenu>> INVENTORY =
            TYPES.register("rpg_inventory", () -> IMenuTypeExtension.create(RPGInventoryMenu::fromNetwork));

    private ModMenus() {}
}
