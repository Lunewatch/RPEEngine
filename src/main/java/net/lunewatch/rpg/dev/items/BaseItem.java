package net.lunewatch.rpg.dev.items;

import net.lunewatch.rpg.api.item.ItemStatMods;
import net.minecraft.network.chat.Component;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class BaseItem extends Item {
    public final ItemStatMods statMods;

    public BaseItem(Properties properties, ItemStatMods statMods) {
        super(properties);
        this.statMods = statMods;
    }


    @Override
    public void appendHoverText(ItemStack itemStack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag tooltipFlag) {
        super.appendHoverText(itemStack, context, display, builder, tooltipFlag);
        for (Component line : ItemStatMods.get(itemStack).lore()) {
            builder.accept(line);
        }
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        ItemStatMods.set(stack, statMods);
        return stack;
    }
}
