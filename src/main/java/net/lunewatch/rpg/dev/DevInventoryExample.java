package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.api.data.RPGData;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.inventory.DeathPolicy;
import net.lunewatch.rpg.api.inventory.MenuButton;
import net.lunewatch.rpg.api.inventory.RPGInventory;
import net.lunewatch.rpg.api.inventory.RPGInventoryDef;
import net.lunewatch.rpg.api.inventory.RPGInventoryMenu;
import net.lunewatch.rpg.api.inventory.Row;
import net.lunewatch.rpg.api.inventory.ScreenKind;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Development-only, three-page inventory for exercising the inventory API. */
public final class DevInventoryExample {
    private static final DeferredRegister<AttachmentType<?>> DATA = RPGData.registry(RPGEngine.MODID);

    public static final RPGInventoryDef BANK = RPGInventoryDef.builder(DATA, "dev_bank")
            .slots(120)
            .screen(ScreenKind.CHEST)
            .rows(6)
            .title(Component.literal("Development Bank"))
            .buttonRow(Row.BOTTOM)
            .pageButtons()
            .closeButton()
            .button(3, MenuButton.of(() -> {
                ItemStack icon = new ItemStack(Items.IRON_BARS);
                icon.set(DataComponents.CUSTOM_NAME, Component.literal("Toggle 10 / all unlocked slots"));
                return icon;
            }, (player, click) -> {
                if (player.containerMenu instanceof RPGInventoryMenu menu) {
                    RPGInventory inventory = menu.definition().get(menu.owner());
                    int count = inventory.unlockedSlots() == inventory.getContainerSize()
                            ? 10 : inventory.getContainerSize();
                    inventory.setUnlockedSlots(count);
                    player.sendSystemMessage(Component.literal("Bank unlocked slots: " + count));
                }
            }))
            .button(4, MenuButton.of(() -> new ItemStack(Items.COMPASS),
                    (player, click) -> player.sendSystemMessage(Component.literal("Bank button: " + click))))
            .onDeath(DeathPolicy.KEEP)
            .respectKeepInventory()
            .build();

    private DevInventoryExample() {}

    public static void register(IEventBus modBus) {
        DATA.register(modBus);
    }

    /** Fill only empty slots so existing development inventory contents are preserved. */
    public static int fillEmpty(LivingEntity owner) {
        RPGInventory inventory = BANK.get(owner);
        int filled = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!inventory.getItem(slot).isEmpty()) continue;
            ItemStack stack = new ItemStack(Items.STONE);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Bank slot " + (slot + 1)));
            inventory.setItem(slot, stack);
            filled++;
        }
        return filled;
    }
}
