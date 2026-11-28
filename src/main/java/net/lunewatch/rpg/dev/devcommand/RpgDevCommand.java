package net.lunewatch.rpg.dev.devcommand;

import com.mojang.brigadier.CommandDispatcher;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.Stats;
import net.lunewatch.rpg.dev.ModStats;
import net.lunewatch.rpg.dev.attachments.TestAttachment;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class RpgDevCommand {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("rpgdev")
            .then(Commands.literal("viewstats")
                .executes(context -> {
                    Player player = context.getSource().getPlayerOrException();
                    TestAttachment testAttachment = ModStats.TEST.get(player);
                    player.sendSystemMessage(Component.literal(" Your test stat value is: " + testAttachment.value()));
                    return 0;
                })
            )
        );
    }
}
