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
 * ItemStatMods.clear(stack);   // remove the component
 * </pre>
 *
 * Stacks only save what differs from the item's default. Stacks with different mods do not
 * merge. Lore: mods.lore() gives one colored line per mod; pass a formatter for full control.
 *
 * @param slots equipment slots in which all of these modifiers are active
 * @param mods modifiers carried by the stack
 */
public record ItemStatMods(Set<EquipmentSlot> slots, List<StatMod> mods) {

    /**
     * Creates an immutable copy of the slot set and modifier list.
     * @param slots active equipment slots
     * @param mods modifiers carried by the stack
     * @throws NullPointerException if a collection or one of its elements is null
     */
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

    /** Persistent encoding of slots and modifiers. */
    public static final Codec<ItemStatMods> CODEC = RecordCodecBuilder.create(i -> i.group(
            SLOTS_CODEC.optionalFieldOf("slots", Set.of()).forGetter(ItemStatMods::slots),
            StatMod.CODEC.listOf().optionalFieldOf("mods", List.of()).forGetter(ItemStatMods::mods)
    ).apply(i, ItemStatMods::new));

    /** Network encoding of slots and modifiers. */
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemStatMods> STREAM_CODEC = StreamCodec.composite(
            SLOTS_STREAM, ItemStatMods::slots,
            StatMod.STREAM_CODEC.apply(ByteBufCodecs.list()), ItemStatMods::mods,
            ItemStatMods::new);

    // ------------------------------------------------------------------
    // Stack access
    // ------------------------------------------------------------------

    /**
     * Returns the registered component type. Call only after registration.
     * @return the stat-modifier component type
     */
    public static DataComponentType<ItemStatMods> type() {
        return ModDataComponents.STAT_MODS.get();
    }

    /**
     * Reads a stack's effective component.
     * @param stack item stack to inspect
     * @return the component, or {@link #EMPTY} when absent
     */
    public static ItemStatMods get(ItemStack stack) {
        return stack.getOrDefault(type(), EMPTY);
    }

    /**
     * Checks whether a stack has the component.
     * @param stack item stack to inspect
     * @return whether the component is present
     */
    public static boolean has(ItemStack stack) {
        return stack.has(type());
    }

    /**
     * Replaces the stack's component. Make persistent changes on the server.
     * @param stack item stack to update
     * @param mods replacement component
     */
    public static void set(ItemStack stack, ItemStatMods mods) {
        stack.set(type(), mods);
    }

    /**
     * Reads, transforms, and writes back the stack's component.
     * @param stack item stack to update
     * @param change transformation applied to the current component or {@link #EMPTY}
     */
    public static void modify(ItemStack stack, UnaryOperator<ItemStatMods> change) {
        stack.set(type(), change.apply(get(stack)));
    }

    /**
     * Removes the component from the stack.
     * @param stack item stack to update
     */
    public static void clear(ItemStack stack) {
        stack.remove(type());
    }

    // ------------------------------------------------------------------
    // Factories
    // ------------------------------------------------------------------

    /**
     * Creates modifiers active in the main hand.
     * @param mods modifiers carried by the stack
     * @return a new component
     */
    public static ItemStatMods held(StatMod... mods) {
        return new ItemStatMods(HELD, List.of(mods));
    }

    /**
     * Creates modifiers active in one equipment slot.
     * @param slot active equipment slot
     * @param mods modifiers carried by the stack
     * @return a new component
     */
    public static ItemStatMods worn(EquipmentSlot slot, StatMod... mods) {
        return new ItemStatMods(Set.of(slot), List.of(mods));
    }

    // ------------------------------------------------------------------
    // Immutable updates (each returns a new instance)
    // ------------------------------------------------------------------

    /**
     * Returns a copy with a modifier appended; several modifiers may share a stat.
     * @param mod modifier to append
     * @return the modified copy
     */
    public ItemStatMods add(StatMod mod) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.add(mod);
        return new ItemStatMods(slots, copy);
    }

    /**
     * Removes existing mods for the same stat, from the same source (two unset sources count as
     * the same), with the same operation and target, then adds this one. Mods from other sources or with
     * other operations are left alone.
     * @param mod replacement modifier
     * @return the modified copy
     */
    public ItemStatMods replace(StatMod mod) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> existing.stat().equals(mod.stat())
                && existing.operation() == mod.operation()
                && existing.target() == mod.target()
                && Objects.equals(existing.source(), mod.source()));
        copy.add(mod);
        return new ItemStatMods(slots, copy);
    }

    /**
     * Removes every modifier for a stat, regardless of source.
     * @param stat stat identifier
     * @return the modified copy
     */
    public ItemStatMods remove(Identifier stat) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> existing.stat().equals(stat));
        return new ItemStatMods(slots, copy);
    }

    /**
     * Removes modifiers for a stat from a particular source.
     * @param stat stat identifier
     * @param source non-null source identifier
     * @return the modified copy
     */
    public ItemStatMods remove(Identifier stat, Identifier source) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> existing.stat().equals(stat) && source.equals(existing.source()));
        return new ItemStatMods(slots, copy);
    }

    /**
     * Removes every modifier from a particular source.
     * @param source non-null source identifier
     * @return the modified copy
     */
    public ItemStatMods removeSource(Identifier source) {
        List<StatMod> copy = new ArrayList<>(mods);
        copy.removeIf(existing -> source.equals(existing.source()));
        return new ItemStatMods(slots, copy);
    }

    /**
     * Copies the component with a different set of active slots.
     * @param newSlots replacement active slots
     * @return the modified copy
     */
    public ItemStatMods withSlots(Set<EquipmentSlot> newSlots) {
        return new ItemStatMods(newSlots, mods);
    }

    // ------------------------------------------------------------------
    // Queries and lore
    // ------------------------------------------------------------------

    /**
     * Checks whether the component is active in a slot.
     * @param slot equipment slot
     * @return whether the slot is active
     */
    public boolean isActiveIn(EquipmentSlot slot) {
        return slots.contains(slot);
    }

    /**
     * Finds modifiers for a stat.
     * @param stat stat identifier
     * @return matching modifiers
     */
    public List<StatMod> forStat(Identifier stat) {
        return mods.stream().filter(mod -> mod.stat().equals(stat)).toList();
    }

    /**
     * Finds modifiers from a source.
     * @param source non-null source identifier
     * @return matching modifiers
     */
    public List<StatMod> fromSource(Identifier source) {
        return mods.stream().filter(mod -> source.equals(mod.source())).toList();
    }

    /**
     * Gets modifiers active in a slot.
     * @param slot equipment slot
     * @return all modifiers if the slot is active, otherwise an empty list
     */
    public List<StatMod> activeIn(EquipmentSlot slot) {
        return isActiveIn(slot) ? mods : List.of();
    }

    /** @return one formatted lore line per modifier */
    public List<Component> lore() {
        return lore(StatMod::toComponent);
    }

    /**
     * Formats each modifier as a lore line.
     * @param formatter formatter applied to each modifier
     * @return one formatted component per modifier
     */
    public List<Component> lore(Function<StatMod, Component> formatter) {
        List<Component> lines = new ArrayList<>();
        for (StatMod mod : mods) {
            lines.add(formatter.apply(mod));
        }
        return lines;
    }
}