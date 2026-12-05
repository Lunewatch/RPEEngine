package net.lunewatch.rpg.api.currency;

import java.util.Objects;
import java.util.Optional;
import net.lunewatch.rpg.registry.ModAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Server-authoritative access to player balances. Balances are persisted,
 * retained on death, and synchronized only to the owning player. Client reads
 * use the latest snapshot; call entity operations on the appropriate game thread.
 */
public final class PlayerCurrencyHandler {
    private PlayerCurrencyHandler() {}

    /**
     * Returns empty for an unregistered currency or on the client before synchronization.
     * A registered currency without a stored balance starts at its definition's value.
     *
     * @param player player whose balance is read
     * @param id registered currency identifier
     * @return the current balance, or empty if unavailable
     * @throws NullPointerException if the player or identifier is null
     */
    public static Optional<Double> value(Player player, Identifier id) {
        Objects.requireNonNull(player, "player");
        Optional<Currency> definition = CurrencyRegistry.find(id);
        if (definition.isEmpty()) return Optional.empty();
        if (player.level().isClientSide()) {
            return player.getExistingData(ModAttachments.CURRENCIES)
                    .map(data -> data.value(id, definition.get()));
        }
        return Optional.of(player.getData(ModAttachments.CURRENCIES).value(id, definition.get()));
    }

    /**
     * Sets and synchronizes a player's balance on the logical server.
     * @param player player whose balance is changed
     * @param id registered currency identifier
     * @param value new balance
     * @throws IllegalArgumentException if called on the client, the currency is
     *         unknown, or the value violates its rules
     * @throws NullPointerException if the player or identifier is null
     */
    public static void setValue(Player player, Identifier id, double value) {
        requireServer(player);
        Currency definition = CurrencyRegistry.find(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown currency " + id));
        definition.validateValue(value);
        CurrencyAttachment attachment = player.getData(ModAttachments.CURRENCIES);
        player.setData(ModAttachments.CURRENCIES, attachment.withValue(id, definition, value));
    }

    /**
     * Adds an amount to a player's balance on the logical server.
     * @param player player whose balance is changed
     * @param id registered currency identifier
     * @param amount finite, nonnegative amount; must be whole for a whole-only currency
     * @return the resulting balance
     * @throws IllegalArgumentException if called on the client, the currency is
     *         unknown, or the amount or resulting balance violates its rules
     * @throws NullPointerException if the player or identifier is null
     */
    public static double add(Player player, Identifier id, double amount) {
        return change(player, id, amount, false);
    }

    /**
     * Subtracts an amount from a player's balance on the logical server.
     * @param player player whose balance is changed
     * @param id registered currency identifier
     * @param amount finite, nonnegative amount; must be whole for a whole-only currency
     * @return the resulting balance
     * @throws IllegalArgumentException if called on the client, the currency is
     *         unknown, or the amount or resulting balance violates its rules
     * @throws NullPointerException if the player or identifier is null
     */
    public static double subtract(Player player, Identifier id, double amount) {
        return change(player, id, amount, true);
    }

    private static double change(Player player, Identifier id, double amount, boolean subtract) {
        requireServer(player);
        Currency definition = CurrencyRegistry.find(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown currency " + id));
        CurrencyAttachment updated = player.getData(ModAttachments.CURRENCIES).change(id, definition, amount, subtract);
        player.setData(ModAttachments.CURRENCIES, updated);
        return updated.value(id).orElseThrow();
    }

    private static void requireServer(Player player) {
        Objects.requireNonNull(player, "player");
        if (player.level().isClientSide()) throw new IllegalArgumentException("Currency mutation requires a server player");
    }
}
