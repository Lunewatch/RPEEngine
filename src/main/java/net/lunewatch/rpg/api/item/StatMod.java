package net.lunewatch.rpg.api.item;

import java.math.BigDecimal;

import net.lunewatch.rpg.api.stat.StatType;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * A single stat modifier, e.g. "+10 Strength" or "-5 Speed".
 *
 * <pre>
 * StatMod.of("strength", Component.literal("Strength"), 10)
 * StatMod.of("strength", Component.literal("Strength"), 10, ModStats.EXAMPLE_STAT_CONTAINER)   // with base stat
 * StatMod.of("speed", Component.literal("Speed"), -5)
 *         .withValueStyle(Style.EMPTY.withColor(ChatFormatting.DARK_RED))
 * </pre>
 *
 * Default colors: value green if positive, red if negative; name gray.
 *
 * @param id         key the consumer uses to tell which stat this is, e.g. "strength"
 * @param name       display name, literal or translatable
 * @param amount     signed amount
 * @param baseStat   optional reference to the stat this mod belongs to (for the consumer's use
 *                   only, nothing in the library reads it); null if unset
 * @param nameStyle  style for the name in lore, or null for the default
 * @param valueStyle style for the number in lore, or null for the default
 */

public record StatMod(
    Identifier stat,
    @Nullable Identifier baseStat,
    Component name,
    double amount,
    @Nullable Style nameStyle,
    @Nullable Style valueStyle) {

    public static StatMod of(Identifier stat, Component name, double amount) {
        return new StatMod(stat, null, name, amount, null, null);
    }

    public static StatMod of(Identifier stat, Component name, double amount, Identifier baseStat) {
        return new StatMod(stat, baseStat, name, amount, null, null);
    }

    /** Uses the registered id of the given StatType as the base stat. */
    public static StatMod of(Identifier stat, Component name, double amount, StatType<?> baseStat) {
        return new StatMod(stat, baseStat.attachment().getId(), name, amount, null, null);
    }

    public StatMod withBaseStat(Identifier baseStat) {
        return new StatMod(stat, baseStat, name, amount, nameStyle, valueStyle);
    }

    public StatMod withBaseStat(StatType<?> baseStat) {
        return withBaseStat(baseStat.attachment().getId());
    }

    public StatMod withNameStyle(Style style) {
        return new StatMod(stat, baseStat, name, amount, style, valueStyle);
    }

    public StatMod withValueStyle(Style style) {
        return new StatMod(stat, baseStat, name, amount, nameStyle, style);
    }

    // ------------------------------------------------------------------
    // Lore
    // ------------------------------------------------------------------

    /** The signed number, e.g. "+10" or "-2.5", colored. */
    public Component valueText() {
        Style style = valueStyle != null ? valueStyle
                : Style.EMPTY.withColor(amount < 0 ? ChatFormatting.RED : ChatFormatting.GREEN);
        return Component.literal(formatAmount()).withStyle(style);
    }

    /** The stat name, colored. */
    public Component nameText() {
        Style style = nameStyle != null ? nameStyle : Style.EMPTY.withColor(ChatFormatting.GRAY);
        return name.copy().withStyle(style);
    }

    /** A full lore line, e.g. "+10 Strength". */
    public Component toComponent() {
        return Component.empty().append(nameText()).append(" ").append(valueText());
    }

    private String formatAmount() {
        String number = BigDecimal.valueOf(Math.abs(amount)).stripTrailingZeros().toPlainString();
        return (amount < 0 ? "-" : "+") + number;
    }
}