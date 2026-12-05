package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.currency.Currency;
import net.lunewatch.rpg.api.currency.CurrencyRegistry;
import net.lunewatch.rpg.api.currency.PlayerCurrencyHandler;
import net.lunewatch.rpg.gui.ScoreboardHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Development example of a persistent currency displayed on a per-player sidebar.
 * The sidebar is shown on login and respawn and refreshed every 20 server ticks.
 * Like all development code, this example is excluded from production builds.
 */
@EventBusSubscriber(modid = RPGEngine.MODID)
public final class DevCurrencyExample {
    /** Identifier of the example's nonnegative, decimal gold currency. */
    public static final Identifier GOLD_ID = Identifier.fromNamespaceAndPath("rpgengine_dev", "gold");
    private static final Currency GOLD = new Currency("Gold", "", " gold", 0.0);
    private static ScoreboardHandler board;

    private DevCurrencyExample() {}

    /**
     * Registers gold and creates the sidebar during development mod initialization.
     * Call once on each physical side before players connect.
     */
    public static void initialize() {
        new CurrencyRegistry(GOLD_ID.getNamespace()).register(GOLD_ID.getPath(), GOLD);
        board = ScoreboardHandler.builder()
                .title(Component.literal("RPG Engine").withStyle(ChatFormatting.GOLD))
                .line(player -> Component.literal("Gold: " + GOLD.prefix()
                        + PlayerCurrencyHandler.value(player, GOLD_ID).orElseThrow() + GOLD.suffix()))
                .refreshEvery(20)
                .build();
    }

    /**
     * Sets a player's gold and immediately refreshes their sidebar if it is shown.
     * Must be called on the server thread after initialization.
     *
     * @param player player whose balance is changed
     * @param amount finite, nonnegative balance
     * @throws IllegalArgumentException if the amount is invalid or the currency is unregistered
     */
    public static void setGold(ServerPlayer player, double amount) {
        PlayerCurrencyHandler.setValue(player, GOLD_ID, amount);
        board.update(player);
    }

    /**
     * Shows the example sidebar to a player on login.
     * @param event player login event
     */
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) board.show(player);
    }

    /**
     * Rebuilds the example sidebar for the replacement player after respawn.
     * @param event player respawn event
     */
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) board.show(player);
    }
}
