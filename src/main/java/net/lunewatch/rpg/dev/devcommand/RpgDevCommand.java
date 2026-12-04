package net.lunewatch.rpg.dev.devcommand;

import com.mojang.brigadier.CommandDispatcher;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.Stats;
import net.lunewatch.rpg.dev.ModStats;
import net.lunewatch.rpg.dev.DevMobExample;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.minecraft.server.level.ServerPlayer;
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
                    double value = Stats.engine().get(player, ModStats.TEST);
                    player.sendSystemMessage(Component.literal("Your test stat value is: " + value));
                    return 0;
                })
            )
            .then(Commands.literal("hunter")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    var spawned = RpgMobs.spawn(player.level(), player.blockPosition().offset(3, 0, 0), DevMobExample.HUNTER);
                    if (spawned.isEmpty()) {
                        context.getSource().sendFailure(Component.literal("Could not spawn the RPG hunter."));
                        return 0;
                    }
                    var mob = spawned.orElseThrow();
                    player.sendSystemMessage(Component.literal("Spawned an RPG hunter (health "
                            + RpgMobs.health(mob) + ", attack " + RpgMobs.stat(mob, DevMobExample.MOB_ATTACK)
                            + "). Switch to survival to fight it."));
                    return 1;
                })
            )
            .then(Commands.literal("health")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    player.sendSystemMessage(Component.literal("RPG health: " + DevMobExample.PLAYER_POOL.health(player)
                            + " / " + DevMobExample.PLAYER_POOL.max(player)));
                    return 1;
                })
            )
            .then(Commands.literal("heal")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    DevMobExample.PLAYER_POOL.heal(player, DevMobExample.PLAYER_POOL.max(player));
                    player.sendSystemMessage(Component.literal("RPG health: " + DevMobExample.PLAYER_POOL.health(player)
                            + " / " + DevMobExample.PLAYER_POOL.max(player)));
                    return 1;
                })
            )
        );
    }
}
