package net.lunewatch.rpg.api.currency;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A currency's display information, balance, and balance rules. The value in a
 * registered definition is the starting balance; stored player entries use it as
 * their current balance. Decimal values use {@code double} and are subject to
 * floating-point rounding.
 *
 * @param name display name
 * @param prefix text placed before a displayed balance
 * @param suffix text placed after a displayed balance
 * @param value finite balance satisfying the configured rules
 * @param allowNegative whether balances may be below zero
 * @param wholeOnly whether balances must be whole numbers
 */
public record Currency(String name, String prefix, String suffix, Double value,
                       boolean allowNegative, boolean wholeOnly) {
    /** Persistent codec; omitted rule flags default to {@code false}. */
    public static final Codec<Currency> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(Currency::name),
            Codec.STRING.fieldOf("prefix").forGetter(Currency::prefix),
            Codec.STRING.fieldOf("suffix").forGetter(Currency::suffix),
            Codec.DOUBLE.fieldOf("value").forGetter(Currency::value),
            Codec.BOOL.optionalFieldOf("allow_negative", false).forGetter(Currency::allowNegative),
            Codec.BOOL.optionalFieldOf("whole_only", false).forGetter(Currency::wholeOnly)
    ).apply(instance, Currency::new));

    /** Network codec for the display fields, balance, and rules. */
    public static final StreamCodec<ByteBuf, Currency> STREAM_CODEC = StreamCodec.of(
            (buf, currency) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, currency.name);
                ByteBufCodecs.STRING_UTF8.encode(buf, currency.prefix);
                ByteBufCodecs.STRING_UTF8.encode(buf, currency.suffix);
                buf.writeDouble(currency.value);
                buf.writeBoolean(currency.allowNegative);
                buf.writeBoolean(currency.wholeOnly);
            },
            buf -> new Currency(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), buf.readDouble(), buf.readBoolean(), buf.readBoolean()));

    /**
     * Creates a decimal currency that does not allow negative balances.
     * @param name display name
     * @param prefix text placed before a displayed balance
     * @param suffix text placed after a displayed balance
     * @param value starting or current balance
     * @throws IllegalArgumentException if the value is negative or not finite
     */
    public Currency(String name, String prefix, String suffix, Double value) {
        this(name, prefix, suffix, value, false, false);
    }

    /**
     * Validates the display fields and the balance against the configured rules.
     * @throws IllegalArgumentException if the value is not finite or violates a rule
     * @throws NullPointerException if a display field or value is null
     */
    public Currency {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(prefix, "prefix");
        Objects.requireNonNull(suffix, "suffix");
        Objects.requireNonNull(value, "value");
        validateValue(value, allowNegative, wholeOnly);
    }

    /**
     * Validates a balance against this currency's rules.
     * @param amount proposed balance
     * @throws IllegalArgumentException if the balance is not finite or violates a rule
     */
    public void validateValue(double amount) {
        validateValue(amount, allowNegative, wholeOnly);
    }

    /**
     * Creates a copy with a different validated balance.
     * @param amount new balance
     * @return a currency with the same display fields and rules
     * @throws IllegalArgumentException if the balance is not finite or violates a rule
     */
    public Currency withValue(double amount) {
        return new Currency(name, prefix, suffix, amount, allowNegative, wholeOnly);
    }

    private static void validateValue(double amount, boolean allowNegative, boolean wholeOnly) {
        if (!Double.isFinite(amount) || (!allowNegative && amount < 0)
                || (wholeOnly && amount != Math.rint(amount))) {
            throw new IllegalArgumentException("Invalid currency balance: " + amount);
        }
    }
}
