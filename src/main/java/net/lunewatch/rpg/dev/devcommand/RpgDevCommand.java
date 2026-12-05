package net.lunewatch.rpg.dev.devcommand;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.Stats;
import net.lunewatch.rpg.dev.DevCurrencyExample;
import net.lunewatch.rpg.dev.ModStats;
import net.lunewatch.rpg.dev.DevMobExample;
import net.lunewatch.rpg.dev.DevInventoryExample;
import net.lunewatch.rpg.api.inventory.DeathPolicy;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Registers the development-only commands under {@code /rpgdev}. */
@EventBusSubscriber(modid = RPGEngine.MODID)
public class RpgDevCommand {
    /**
     * Registers the commands when the server builds its command dispatcher.
     * @param event command registration event
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("rpgdev")
            .then(setGoldCommand())
            .then(inventoryCommand())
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

    /**
     * Builds {@code setgold <amt>}, which sets the executing player's gold to a
     * finite, nonnegative decimal amount.
     * @return the command branch
     */
    static LiteralArgumentBuilder<CommandSourceStack> setGoldCommand() {
        return LiteralArgumentBuilder.<CommandSourceStack>literal("setgold")
                .then(RequiredArgumentBuilder.<CommandSourceStack, Double>argument(
                                "amt", DoubleArgumentType.doubleArg(0, Double.MAX_VALUE))
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            double amount = DoubleArgumentType.getDouble(context, "amt");
                            DevCurrencyExample.setGold(player, amount);
                            player.sendSystemMessage(Component.literal("Set gold to " + amount));
                            return 1;
                        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> inventoryCommand() {
        var command = Commands.literal("inventory")
                .executes(context -> {
                    DevInventoryExample.BANK.open(context.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("fill")
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            int count = DevInventoryExample.fillEmpty(player);
                            player.sendSystemMessage(Component.literal("Filled " + count + " empty bank slots."));
                            return count;
                        }))
                .then(Commands.literal("unlocked")
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, DevInventoryExample.BANK.slots()))
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    int count = IntegerArgumentType.getInteger(context, "count");
                                    DevInventoryExample.BANK.get(player).setUnlockedSlots(count);
                                    player.sendSystemMessage(Component.literal("Bank unlocked slots: " + count));
                                    return 1;
                                })))
                .then(Commands.literal("entity")
                        .then(Commands.argument("owner", EntityArgument.entity())
                                .executes(context -> {
                                    ServerPlayer viewer = context.getSource().getPlayerOrException();
                                    var target = EntityArgument.getEntity(context, "owner");
                                    if (!(target instanceof LivingEntity owner)) {
                                        context.getSource().sendFailure(Component.literal("The inventory owner must be a living entity."));
                                        return 0;
                                    }
                                    if (!owner.isAlive() || owner.level() != viewer.level()
                                            || (owner != viewer && owner.distanceToSqr(viewer) >= 64)) {
                                        context.getSource().sendFailure(Component.literal("The owner must be alive and within eight blocks."));
                                        return 0;
                                    }
                                    DevInventoryExample.BANK.open(viewer, owner);
                                    return 1;
                                })));
        var policy = Commands.literal("policy");
        for (DeathPolicy value : DeathPolicy.values()) {
            policy.then(Commands.literal(value.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        DevInventoryExample.BANK.setDeathPolicy(player, value);
                        player.sendSystemMessage(Component.literal("Bank death policy override: " + value));
                        return 1;
                    }));
        }
        policy.then(Commands.literal("default").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            DevInventoryExample.BANK.setDeathPolicy(player, null);
            player.sendSystemMessage(Component.literal("Bank death policy restored to KEEP."));
            return 1;
        }));
        return command.then(policy);
    }
}
