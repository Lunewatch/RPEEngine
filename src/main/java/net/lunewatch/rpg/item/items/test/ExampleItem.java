package net.lunewatch.rpg.item.items.test;

import net.lunewatch.rpg.item.RPGBaseItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.NonNull;

public class ExampleItem extends RPGBaseItem {
    public ExampleItem(Properties properties) {
        super(properties);
    }


    @Override
    public @NonNull InteractionResult useOn(UseOnContext ctx) {
        assert ctx.getPlayer() != null;
        ctx.getPlayer().sendSystemMessage(Component.nullToEmpty("Hello, " + ctx.getPlayer().getName()));
        return super.useOn(ctx);
    }
}
