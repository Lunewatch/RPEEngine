package net.lunewatch.rpg.api.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.lunewatch.rpg.registry.ModDataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The stat mods carried by an ItemStack, and the slots they are active in. This is a data
 * component, so it lives on the STACK (saved, synced, and part of stack equality), works on any
 * item class including vanilla items, and can be changed at any time. Immutable: every change
 * returns a new instance.
 *
 * <pre>
 * // Default for every stack of an item (properties must be a Supplier, see ModItems):
 * () -> new Item.Properties().component(ItemStatMods.type(),
 *         ItemStatMods.held(StatMod.of(STRENGTH, Component.literal("Strength"), 10)))
 *
 * // Read (never null; empty if the stack has none)
 * ItemStatMods mods = ItemStatMods.get(stack);
 *
 * // Change a specific stack on the go (server side)
 * ItemStatMods.modify(stack, m -> m.add(StatMod.of(STRENGTH, Component.literal("Strength"), 5)));
 * ItemStatMods.modify(stack, m -> m.replace(StatMod.of(STRENGTH, Component.literal("Strength"), 20)));
 * ItemStatMods.modify(stack, m -> m.remove(STRENGTH));
 *
 * // Tag mods with what caused them, then manage them by cause
 * ItemStatMods.modify(stack, m -> m.replace(StatMod.of(STRENGTH, Component.literal("Strength"), 4).withSource(REFORGE)));
 * ItemStatMods.modify(stack, m -> m.removeSource(REFORGE));   // leaves mods from other sources alone
 * ItemStatMods.set(stack, ItemStatMods.worn(EquipmentSlot.HEAD, StatMod.of(DEFENSE, Component.literal("Defense"), 5)));
 * ItemStatMods.clear(stack);   // back to the item's default
 * </pre>
 *
 * Stacks only save what differs from the item's default. Stacks with different mods do not
 * merge. Lore: mods.lore() gives one colored line per mod; pass a formatter for full control.
 */
public record ItemStatMods(Set<EquipmentSlot> slots, List<StatMod> mods) {

    public ItemStatMods {
        slots = Set.copyOf(slots);
        mods = List.copyOf(mods);
    }

    /** Main hand only. */
    public static final Set<EquipmentSlot> HELD = Set.of(EquipmentSlot.MAINHAND);

    /** No mods, no active slots. */
    public static final ItemStatMods EMPTY = new ItemStatMods(Set.of(), List.of());

    // ------------------------------------------------------------------
    // Serialization
    // ------------------------------------------------------------------

    private static final Codec<EquipmentSlot> SLOT_CODEC = StringRepresentable.fromEnum(EquipmentSlot::values);

    private static final Codec<Set<EquipmentSlot>> SLOTS_CODEC =
            SLOT_CODEC.listOf().xmap(list -> Set.copyOf(list), set -> List.copyOf(set));

    private static final StreamCodec<ByteBuf, EquipmentSlot> SLOT_STREAM =
            ByteBufCodecs.idMapper(i -> EquipmentSlot.values()[i], EquipmentSlot::ordinal);

    private static final StreamCodec<ByteBuf, Set<EquipmentSlot>> SLOTS_STREAM =
            SLOT_STREAM.apply(ByteBufCodecs.list()).map(list -> Set.copyOf(list), set -> List.copyOf(set));

    public static final Codec<ItemStatMods> CODEC = RecordCodecBuilder.create(i -> i.group(
            SLOTS_CODEC.optionalFieldOf("slots", Set.of()).forGetter(ItemStatMods::slots),
            StatMod.CODEC.listOf().optionalFieldOf("mods", List.of()).forGetter(ItemStatMods::mods)
    ).apply(i, ItemStatMods::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ItemStatMods> STREAM_CODEC = StreamCodec.composite(
            SLOTS_STREAM, ItemStatMods::slots,
            StatMod.STREAM_CODEC.apply(ByteBufCodecs.list()), ItemStatMods::mods,
            ItemStatMods::new);

    // ------------------------------------------------------------------
    // Stack access
    // ------------------------------------------------------------------

    /** The registered component type. Only call after registration (inside a Supplier or event). */
    public static DataComponentType<ItemStatMods> type() {
        return ModDataComponents.STAT_MODS.get();
    }

    /** The stack's mods, or EMPTY if it has none. Never null. */
    public static ItemStatMods get(ItemStack stack) {
        return stack.getOrDefault(type(), EMPTY);
    }

    public static boolean has(ItemStack stack) {
        return stack.has(type());
    }

    /** Replaces the stack's mods. Do this on the server so it saves and syncs. */
    public static void set(ItemStack stack, ItemStatMods mods) {
        stack.set(type(), mods);
    }

    /** Reads, transforms and writes back the stack's mods. */
    public static void modify(ItemStack stack, UnaryOperator<ItemStatMods> change) {
        stack.set(type(), change.apply(get(stack)));
    }

    /** Removes the stack's own value, so it falls back to the item's default (or EMPTY). */
    public static void clear(ItemStack stack) {
        stack.remove(type());
    }

    // ------------------------------------------------------------------
    // Factories
    // ------------------------------------------------------------------

    /** Mods active while held in the main hand. */
    public static ItemStatMods held(StatMod... mods) {
        return new ItemStatMods(HELD, List.of(mods));
    }

    /** Mods active while worn in the given slot. */
    public static ItemStatMods worn(EquipmentSlot slot, StatMod... mods) {
        return new ItemStatMods(Set.of(slot), List.of(mods));
    }

    // ------------------------------------------------------------------
    // Immutable updates (each returns a new instance)
    // ------------------------------------------------------------------

    /** Appends a mod. Several mods may share one stat id. */
    public ItemStatMods add(StatMod mod) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.add(mod);
        return new ItemStatMods(slots, copy);
    }

    /**
     * Removes existing mods for the same stat, from the same source (two unset sources count as
     * the same), with the same operation, then adds this one. Mods from other sources or with
     * other operations are left alone.
     */
    public ItemStatMods replace(StatMod mod) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> existing.stat().equals(mod.stat())
                && existing.operation() == mod.operation()
                && Objects.equals(existing.source(), mod.source()));
        copy.add(mod);
        return new ItemStatMods(slots, copy);
    }

    /** Removes every mod for the given stat, whatever its source. */
    public ItemStatMods remove(Identifier stat) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> existing.stat().equals(stat));
        return new ItemStatMods(slots, copy);
    }

    /** Removes mods for the given stat that came from the given source. */
    public ItemStatMods remove(Identifier stat, Identifier source) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> existing.stat().equals(stat) && source.equals(existing.source()));
        return new ItemStatMods(slots, copy);
    }

    /** Removes every mod that came from the given source. */
    public ItemStatMods removeSource(Identifier source) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> source.equals(existing.source()));
        return new ItemStatMods(slots, copy);
    }

    public ItemStatMods withSlots(Set<EquipmentSlot> newSlots) {
        return new ItemStatMods(newSlots, mods);
    }

    // ------------------------------------------------------------------
    // Queries and lore
    // ------------------------------------------------------------------

    public boolean isActiveIn(EquipmentSlot slot) {
        return slots.contains(slot);
    }

    /** Every mod for the given stat. */
    public List<StatMod> forStat(Identifier stat) {
        return mods.stream().filter(mod -> mod.stat().equals(stat)).toList();
    }

    /** Every mod that came from the given source. */
    public List<StatMod> fromSource(Identifier source) {
        return mods.stream().filter(mod -> source.equals(mod.source())).toList();
    }

    /** Every mod that works in the given slot. */
    public List<StatMod> activeIn(EquipmentSlot slot) {
        return isActiveIn(slot) ? mods : List.of();
    }

    /** One line per mod using each mod's own colors, e.g. "Strength +10". */
    public List<Component> lore() {
        return lore(StatMod::toComponent);
    }

    /** One line per mod, formatted however you like. */
    public List<Component> lore(Function<StatMod, Component> formatter) {
        List<Component> lines = new ArrayList<>();
        for (StatMod mod : mods) {
            lines.add(formatter.apply(mod));
        }
        return lines;
    }
}