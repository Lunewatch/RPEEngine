package net.lunewatch.rpg.api.item;

import java.math.BigDecimal;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.lunewatch.rpg.api.stat.StatOperation;
import net.lunewatch.rpg.api.stat.StatTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * A single stat modifier, e.g. "+10 Strength" or "x1.5 Speed". Pure data, saved and
 * synced as part of ItemStatMods.
 *
 * <pre>
 * public static final Identifier STRENGTH = Identifier.fromNamespaceAndPath("mymod", "strength");
 * public static final Identifier REFORGE  = Identifier.fromNamespaceAndPath("mymod", "reforge");
 *
 * StatMod.of(STRENGTH, Component.literal("Strength"), 10)            // add 10
 * StatMod.of(STRENGTH, Component.literal("Strength"), 1.5, StatOperation.MULTIPLY)
 * StatMod.of(STRENGTH, Component.literal("Strength"), 4).withSource(REFORGE)   // what caused it
 * StatMod.of(SPEED, Component.literal("Speed"), -5)
 *         .withValueStyle(Style.EMPTY.withColor(ChatFormatting.DARK_RED))
 * </pre>
 *
 * For multiplication the amount is a factor, not a percentage: use 1.1 for +10%.
 * Default colors: green if the change raises the stat, red if it lowers it; name gray.
 *
 * @param stat       identifier of the stat being modified, e.g. mymod:strength
 * @param name       display name, literal or translatable
 * @param amount     finite amount to add or multiplication factor
 * @param nameStyle  style for the name in lore, or null for the default
 * @param valueStyle style for the number in lore, or null for the default
 * @param source     optional identifier of what caused this mod, or null if unset
 * @param operation  how the amount is applied
 * @param target     whether the value, minimum, or maximum is modified
 */
public record StatMod(
    Identifier stat,
    Component name,
    double amount,
    @Nullable Style nameStyle,
    @Nullable Style valueStyle,
    @Nullable Identifier source,
    StatOperation operation,
    StatTarget target) {

    /**
     * Validates a modifier.
     * @param stat target stat identifier
     * @param name display name
     * @param amount finite additive amount or factor
     * @param nameStyle optional display-name style
     * @param valueStyle optional value style
     * @param source optional source identifier
     * @param operation operation applied to the target
     * @param target value or bound to modify
     * @throws IllegalArgumentException if the amount is not finite
     * @throws NullPointerException if stat, name, operation, or target is null
     */
    public StatMod {
        java.util.Objects.requireNonNull(stat, "stat");
        java.util.Objects.requireNonNull(name, "name");
        java.util.Objects.requireNonNull(operation, "operation");
        java.util.Objects.requireNonNull(target, "target");
        if (!Double.isFinite(amount)) throw new IllegalArgumentException("Non-finite stat modifier for " + stat);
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

    /** Persistent encoding; missing operation and target default to ADD and VALUE. */
    public static final Codec<StatMod> CODEC = RecordCodecBuilder.create(i -> i.group(
        Identifier.CODEC.fieldOf("stat").forGetter(StatMod::stat),
        ComponentSerialization.CODEC.fieldOf("name").forGetter(StatMod::name),
        Codec.DOUBLE.fieldOf("amount").forGetter(StatMod::amount),
        STYLE_CODEC.optionalFieldOf("name_style").forGetter(m -> Optional.ofNullable(m.nameStyle())),
        STYLE_CODEC.optionalFieldOf("value_style").forGetter(m -> Optional.ofNullable(m.valueStyle())),
        Identifier.CODEC.optionalFieldOf("source").forGetter(m -> Optional.ofNullable(m.source())),
        StatOperation.CODEC.optionalFieldOf("operation", StatOperation.ADD).forGetter(StatMod::operation),
        StatTarget.CODEC.optionalFieldOf("target", StatTarget.VALUE).forGetter(StatMod::target)
    ).apply(i, (stat, name, amount, nameStyle, valueStyle, source, operation, target) ->
        new StatMod(stat, name, amount,
            nameStyle.orElse(null), valueStyle.orElse(null), source.orElse(null), operation, target)));

    /** Network encoding for item modifier data. */
    public static final StreamCodec<RegistryFriendlyByteBuf, StatMod> STREAM_CODEC = StreamCodec.of(
        (buf, m) -> {
            Identifier.STREAM_CODEC.encode(buf, m.stat());
            ComponentSerialization.STREAM_CODEC.encode(buf, m.name());
            buf.writeDouble(m.amount());
            OPT_STYLE_STREAM.encode(buf, Optional.ofNullable(m.nameStyle()));
            OPT_STYLE_STREAM.encode(buf, Optional.ofNullable(m.valueStyle()));
            OPT_ID_STREAM.encode(buf, Optional.ofNullable(m.source()));
            StatOperation.STREAM_CODEC.encode(buf, m.operation());
            StatTarget.STREAM_CODEC.encode(buf, m.target());
        },
        buf -> new StatMod(
            Identifier.STREAM_CODEC.decode(buf),
            ComponentSerialization.STREAM_CODEC.decode(buf),
            buf.readDouble(),
            OPT_STYLE_STREAM.decode(buf).orElse(null),
            OPT_STYLE_STREAM.decode(buf).orElse(null),
            OPT_ID_STREAM.decode(buf).orElse(null),
            StatOperation.STREAM_CODEC.decode(buf),
            StatTarget.STREAM_CODEC.decode(buf)));

    // ------------------------------------------------------------------
    // Factories and copies
    // ------------------------------------------------------------------

    /**
     * Creates an additive value modifier.
     * @param stat target stat identifier
     * @param name display name
     * @param amount finite amount to add; negative amounts subtract
     * @return the new modifier
     */
    public static StatMod of(Identifier stat, Component name, double amount) {
        return new StatMod(stat, name, amount, null, null, null, StatOperation.ADD, StatTarget.VALUE);
    }

    /**
     * Creates a value modifier with an explicit operation.
     * @param stat target stat identifier
     * @param name display name
     * @param amount finite additive amount or multiplication factor
     * @param op operation applied to the stat
     * @return the new modifier
     */
    public static StatMod of(Identifier stat, Component name, double amount, StatOperation op) {
        return new StatMod(stat, name, amount, null, null, null, op, StatTarget.VALUE);
    }



    /**
     * Copies this modifier with a different operation.
     * @param operation new operation
     * @return the modified copy
     */
    public StatMod withOperation(StatOperation operation) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation, target);
    }

    /**
     * Copies this modifier with a different amount.
     * @param amount new finite additive amount or factor
     * @return the modified copy
     */
    public StatMod withAmount(double amount) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation, target);
    }

    /**
     * Copies this modifier with a different target.
     * @param target value or bound to modify
     * @return the modified copy
     */
    public StatMod withTarget(StatTarget target) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation, target);
    }

    /**
     * Copies this modifier with a source tag.
     * @param source source identifier, or null to clear it
     * @return the modified copy
     */
    public StatMod withSource(Identifier source) {
        return new StatMod(stat, name, amount, nameStyle, valueStyle, source, operation, target);
    }

    /**
     * Copies this modifier with a display-name style.
     * @param style style, or null for the default
     * @return the modified copy
     */
    public StatMod withNameStyle(Style style) {
        return new StatMod(stat, name, amount, style, valueStyle, source, operation, target);
    }

    /**
     * Copies this modifier with a value style.
     * @param style style, or null for the default
     * @return the modified copy
     */
    public StatMod withValueStyle(Style style) {
        return new StatMod(stat, name, amount, nameStyle, style, source, operation, target);
    }

    // ------------------------------------------------------------------
    // Lore
    // ------------------------------------------------------------------

    /** @return the formatted and colored amount with its operation */
    public Component valueText() {
        Style style = valueStyle != null ? valueStyle
            : Style.EMPTY.withColor(raisesStat() ? ChatFormatting.GREEN : ChatFormatting.RED);
        return Component.literal(formatAmount()).withStyle(style);
    }

    /** @return the styled stat name, including a suffix for bound targets */
    public Component nameText() {
        Style style = nameStyle != null ? nameStyle : Style.EMPTY.withColor(ChatFormatting.GRAY);
        Component label = name.copy().withStyle(style);
        if (target == StatTarget.VALUE) return label;
        return Component.empty().append(label).append(target == StatTarget.MIN ? " (min)" : " (max)");
    }

    /**
     * Creates a full lore line without the source tag.
     * @return formatted stat name and value
     */
    public Component toComponent() {
        return Component.empty().append(nameText()).append(" ").append(valueText());
    }

    /** Whether this mod makes the stat larger (or leaves it unchanged). */
    private boolean raisesStat() {
        return switch (operation) {
            case ADD -> amount >= 0;
            case MULTIPLY -> amount >= 1;
            case ADDITIVE_MULTIPLY -> amount >= 1;
        };
    }

    private String formatAmount() {
        return switch (operation) {
            case ADD -> (amount < 0 ? "-" : "+") + plain(Math.abs(amount));
            case MULTIPLY -> "\u00d7" + plain(amount);
            case ADDITIVE_MULTIPLY -> "\u00d7" + plain(amount);
        };
    }

    private static String plain(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}