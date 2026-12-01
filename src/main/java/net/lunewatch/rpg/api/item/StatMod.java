package net.lunewatch.rpg.api.item;

import java.math.BigDecimal;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.lunewatch.rpg.api.stat.StatType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/**
 * A single stat modifier, e.g. "+10 Strength", "x1.5 Speed" or "/2 Damage". Pure data, saved and
 * synced as part of ItemStatMods. StatEngine.apply() combines them.
 *
 * <pre>
 * public static final Identifier STRENGTH = Identifier.fromNamespaceAndPath("mymod", "strength");
 * public static final Identifier REFORGE  = Identifier.fromNamespaceAndPath("mymod", "reforge");
 *
 * StatMod.of(STRENGTH, Component.literal("Strength"), 10)            // add 10
 * StatMod.multiply(STRENGTH, Component.literal("Strength"), 1.5)     // times 1.5
 * StatMod.divide(SPEED, Component.literal("Speed"), 2)               // divided by 2
 * StatMod.of(STRENGTH, Component.literal("Strength"), 4).withSource(REFORGE)   // what caused it
 * StatMod.of(SPEED, Component.literal("Speed"), -5)
 *         .withValueStyle(Style.EMPTY.withColor(ChatFormatting.DARK_RED))
 * </pre>
 *
 * For multiply and divide the amount is a factor, not a percentage: multiply by 1.1 for +10%.
 * Default colors: green if the change raises the stat, red if it lowers it; name gray.
 *
 * @param stat       identifier of the stat being modified, e.g. mymod:strength
 * @param name       display name, literal or translatable
 * @param amount     the number to add, multiply by or divide by
 * @param nameStyle  style for the name in lore, or null for the default
 * @param valueStyle style for the number in lore, or null for the default
 * @param source     optional identifier of what caused this mod, or null if unset
 * @param operation  how the amount is applied;
 */
public record StatMod(
    Identifier stat,
    Component name,
    double amount,
    @Nullable Style nameStyle,
    @Nullable Style valueStyle,
    @Nullable Identifier source,
    StatMod.Operation operation) {

    /**
     * How a mod's amount is applied. The engine combines them in a fixed order, so the order
     * mods were added in does not matter: (base + all ADD) x all MULTIPLY / all DIVIDE.
     */
    public enum Operation implements StringRepresentable {
        ADD("add"),
        MULTIPLY("multiply"),
        ADDITIVE_MULTIPLY("additive_multiply"),
        DIVIDE("divide"),
        ADDITIVE_DIVIDE("additive_divide");

        public static final Codec<Operation> CODEC = StringRepresentable.fromEnum(Operation::values);
        public static final StreamCodec<ByteBuf, Operation> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], Operation::ordinal);

        private final String id;

        Operation(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }
    }

    // ------------------------------------------------------------------
    // Serialization. A Style is stored as the style of an empty Component, so it reuses the
    // vanilla component codecs. Swap for a direct Style codec if you prefer.
    // ------------------------------------------------------------------

    private static final Codec<Style> STYLE_CODEC = ComponentSerialization.CODEC.xmap(
        Component::getStyle, style -> Component.empty().setStyle(style));

    private static final StreamCodec<RegistryFriendlyByteBuf, Style> STYLE_STREAM =
        ComponentSerialization.STREAM_CODEC.map(
            Component::getStyle, style -> Component.empty().setStyle(style));

    private static final StreamCodec<ByteBuf, Optional<Identifier>> OPT_ID_STREAM =
        ByteBufCodecs.optional(Identifier.STREAM_CODEC);

    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<Style>> OPT_STYLE_STREAM =
        ByteBufCodecs.optional(STYLE_STREAM);

    /** Every field except stat, name and amount is optional, so old saves keep loading. */
    public static final Codec<StatMod> CODEC = RecordCodecBuilder.create(i -> i.group(
        Identifier.CODEC.fieldOf("stat").forGetter(StatMod::stat),
        ComponentSerialization.CODEC.fieldOf("name").forGetter(StatMod::name),
        Codec.DOUBLE.fieldOf("amount").forGetter(StatMod::amount),
        STYLE_CODEC.optionalFieldOf("name_style").forGetter(m -> Optional.ofNullable(m.nameStyle())),
        STYLE_CODEC.optionalFieldOf("value_style").forGetter(m -> Optional.ofNullable(m.valueStyle())),
        Identifier.CODEC.optionalFieldOf("source").forGetter(m -> Optional.ofNullable(m.source())),
        Operation.CODEC.optionalFieldOf("operation", Operation.ADD).forGetter(StatMod::operation)
    ).apply(i, (stat, name, amount, nameStyle, valueStyle, source, operation) ->
        new StatMod(stat, name, amount,
            nameStyle.orElse(null), valueStyle.orElse(null), source.orElse(null), operation)));

    /** Written by hand: StreamCodec.composite has a limit on how many fields it accepts. */
    public static final StreamCodec<RegistryFriendlyByteBuf, StatMod> STREAM_CODEC = StreamCodec.of(
        (buf, m) -> {
            Identifier.STREAM_CODEC.encode(buf, m.stat());
            ComponentSerialization.STREAM_CODEC.encode(buf, m.name());
            buf.writeDouble(m.amount());
            OPT_STYLE_STREAM.encode(buf, Optional.ofNullable(m.nameStyle()));
            OPT_STYLE_STREAM.encode(buf, Optional.ofNullable(m.valueStyle()));
            OPT_ID_STREAM.encode(buf, Optional.ofNullable(m.source()));
            Operation.STREAM_CODEC.encode(buf, m.operation());
        },
        buf -> new StatMod(
            Identifier.STREAM_CODEC.decode(buf),
            ComponentSerialization.STREAM_CODEC.decode(buf),
            buf.readDouble(),
            OPT_STYLE_STREAM.decode(buf).orElse(null),
            OPT_STYLE_STREAM.decode(buf).orElse(null),
            OPT_ID_STREAM.decode(buf).orElse(null),
            Operation.STREAM_CODEC.decode(buf)));

    // ------------------------------------------------------------------
    // Factories and copies
    // ------------------------------------------------------------------

    /** Adds the amount (negative to subtract). */
    public static StatMod of(Identifier stat, Component name, double amount) {
        return new StatMod(stat, name, amount, null, null, null, Operation.ADD);
    }

    public static StatMod of(Identifier stat, Component name, double amount, Operation op) {
        return new StatMod(stat, name, amount, null, null, null, op);
    }



    public StatMod withOperation(Operation operation) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation);
    }

    public StatMod withAmount(double amount) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation);
    }

    public StatMod withBaseStat(Identifier baseStat) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation);
    }

    public StatMod withBaseStat(StatType<?> baseStat) {
        return withBaseStat(baseStat.attachment().getId());
    }

    /** Tags what caused this mod, e.g. mymod:reforge. */
    public StatMod withSource(Identifier source) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation);
    }

    public StatMod withNameStyle(Style style) {
        return new StatMod(stat, name, amount, style, valueStyle, source, operation);
    }

    public StatMod withValueStyle(Style style) {
        return new StatMod(stat, name, amount, nameStyle, style, source, operation);
    }

    // ------------------------------------------------------------------
    // Lore
    // ------------------------------------------------------------------

    /** The number with its operation, e.g. "+10", "-2.5", "x1.5" or "/2", colored. */
    public Component valueText() {
        Style style = valueStyle != null ? valueStyle
            : Style.EMPTY.withColor(raisesStat() ? ChatFormatting.GREEN : ChatFormatting.RED);
        return Component.literal(formatAmount()).withStyle(style);
    }

    /** The stat name, colored. */
    public Component nameText() {
        Style style = nameStyle != null ? nameStyle : Style.EMPTY.withColor(ChatFormatting.GRAY);
        return name.copy().withStyle(style);
    }

    /** A full lore line, e.g. "Strength +10". The source is not shown; use a custom formatter for that. */
    public Component toComponent() {
        return Component.empty().append(nameText()).append(" ").append(valueText());
    }

    /** Whether this mod makes the stat larger (or leaves it unchanged). */
    private boolean raisesStat() {
        return switch (operation) {
            case ADD -> amount >= 0;
            case MULTIPLY -> amount >= 1;
            case DIVIDE -> amount <= 1;
            case ADDITIVE_MULTIPLY -> amount >= 1;
            case ADDITIVE_DIVIDE -> amount <= 1;
        };
    }

    private String formatAmount() {
        return switch (operation) {
            case ADD -> (amount < 0 ? "-" : "+") + plain(Math.abs(amount));
            case MULTIPLY -> "\u00d7" + plain(amount);
            case DIVIDE -> "\u00f7" + plain(amount);
            case ADDITIVE_MULTIPLY -> "\u00d7" + plain(amount);
            case ADDITIVE_DIVIDE -> "\u00f7" + plain(amount);
        };
    }

    private static String plain(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}