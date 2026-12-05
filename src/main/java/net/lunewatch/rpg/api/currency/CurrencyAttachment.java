package net.lunewatch.rpg.api.currency;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Immutable, persisted player balances. Missing entries use registered starting
 * balances when read through {@link PlayerCurrencyHandler}.
 *
 * @param currencies explicitly stored currencies and their balances
 */
public record CurrencyAttachment(Map<Identifier, Currency> currencies) {
    private static final int MAX_CURRENCIES = 16384;
    /** Map codec used to persist the attachment. */
    public static final MapCodec<CurrencyAttachment> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, Currency.CODEC).fieldOf("currencies")
                    .forGetter(CurrencyAttachment::currencies)
    ).apply(instance, CurrencyAttachment::new));
    /** Codec form of {@link #MAP_CODEC}. */
    public static final Codec<CurrencyAttachment> CODEC = MAP_CODEC.codec();

    /** Network codec for the owning player's attachment. */
    public static final StreamCodec<RegistryFriendlyByteBuf, CurrencyAttachment> STREAM_CODEC = StreamCodec.of(
            (buf, attachment) -> {
                if (attachment.currencies.size() > MAX_CURRENCIES) {
                    throw new IllegalArgumentException("Too many currencies to sync");
                }
                buf.writeVarInt(attachment.currencies.size());
                attachment.currencies.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                    Identifier.STREAM_CODEC.encode(buf, entry.getKey());
                    Currency.STREAM_CODEC.encode(buf, entry.getValue());
                });
            },
            buf -> {
                int size = buf.readVarInt();
                if (size < 0 || size > MAX_CURRENCIES) {
                    throw new IllegalArgumentException("Invalid currency attachment size " + size);
                }
                Map<Identifier, Currency> currencies = new HashMap<>();
                for (int i = 0; i < size; i++) {
                    Identifier id = Identifier.STREAM_CODEC.decode(buf);
                    if (currencies.putIfAbsent(id, Currency.STREAM_CODEC.decode(buf)) != null) {
                        throw new IllegalArgumentException("Duplicate currency " + id);
                    }
                }
                return new CurrencyAttachment(currencies);
            });

    /**
     * Copies the supplied map to make the attachment immutable.
     * @throws IllegalArgumentException if more than 16,384 entries are supplied
     * @throws NullPointerException if the map or any key or value is null
     */
    public CurrencyAttachment {
        currencies = Map.copyOf(currencies);
        if (currencies.size() > MAX_CURRENCIES) throw new IllegalArgumentException("Too many currencies");
    }

    /**
     * Returns only an explicitly stored balance, without consulting the registry.
     * @param currencyId currency identifier
     * @return the stored balance, or empty if no entry exists
     */
    public Optional<Double> value(Identifier currencyId) {
        return Optional.ofNullable(currencies.get(currencyId)).map(Currency::value);
    }

    /**
     * Returns the stored balance or the supplied definition's starting balance.
     * @param id currency identifier
     * @param definition definition providing the default
     * @return the balance
     */
    public double value(Identifier id, Currency definition) {
        return value(id).orElse(definition.value());
    }

    /**
     * Returns a copy with one balance replaced, validated against the definition.
     * This does not update a player's attachment or synchronize it.
     * @param id currency identifier
     * @param definition currency display information and rules
     * @param value new balance
     * @return a new attachment
     * @throws IllegalArgumentException if the balance violates the rules or the attachment is full
     */
    public CurrencyAttachment withValue(Identifier id, Currency definition, double value) {
        Map<Identifier, Currency> updated = new HashMap<>(currencies);
        updated.put(id, definition.withValue(value));
        return new CurrencyAttachment(updated);
    }

    CurrencyAttachment change(Identifier id, Currency definition, double amount, boolean subtract) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Invalid currency amount: " + amount);
        }
        if (definition.wholeOnly() && amount != Math.rint(amount)) {
            throw new IllegalArgumentException("Currency amount must be whole: " + amount);
        }
        return withValue(id, definition, value(id, definition) + (subtract ? -amount : amount));
    }

    /**
     * Sets a registered currency's balance on the logical server.
     * @param player player whose balance is changed
     * @param currencyId registered currency identifier
     * @param value new balance
     * @throws IllegalArgumentException if called on the client, the currency is
     *         unknown, or the value violates its rules
     * @see PlayerCurrencyHandler#setValue(Player, Identifier, double)
     */
    public static void setValue(Player player, Identifier currencyId, double value) {
        PlayerCurrencyHandler.setValue(player, currencyId, value);
    }
}
