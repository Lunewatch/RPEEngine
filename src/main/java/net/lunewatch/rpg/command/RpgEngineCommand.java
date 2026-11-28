package net.lunewatch.rpg.command;

import com.mojang.brigadier.CommandDispatcher;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.Stats;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class RpgEngineCommand {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("rpgengine")
            .then(Commands.literal("resetstats")
                .executes(context -> {
                    Player player = context.getSource().getPlayerOrException();
                    Stats.engine().reset(player);
                    player.sendSystemMessage(Component.literal(" Your stats have been reset."));
                    return 0;
                })
            )
        );
    }
}
