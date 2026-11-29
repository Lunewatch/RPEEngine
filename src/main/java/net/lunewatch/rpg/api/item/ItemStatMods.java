package net.lunewatch.rpg.api.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Holds an item's stat mods and the slots they are active in.
 *
 * <pre>
 * private final ItemStatMods stats = ItemStatMods.held(
 *         StatMod.of("strength", Component.literal("Strength"), 10),
 *         StatMod.of("speed", Component.literal("Speed"), -5));
 *
 * ItemStatMods.worn(EquipmentSlot.HEAD, StatMod.of("defense", Component.literal("Defense"), 5))
 * </pre>
 *
 * Lore: stats.lore() gives one colored line per mod. Pass a formatter to lore(...) for full
 * control, or build your own lines from mods().
 */

public final class ItemStatMods {

    /** Main hand only. */
    public static final Set<EquipmentSlot> HELD = Set.of(EquipmentSlot.MAINHAND);

    private final Set<EquipmentSlot> slots;
    private final List<StatMod> mods;

    public ItemStatMods(Set<EquipmentSlot> slots, List<StatMod> mods) {
        this.slots = Set.copyOf(slots);
        this.mods = List.copyOf(mods);
    }

    /** Mods active while held in the main hand. */
    public static ItemStatMods held(StatMod... mods) {
        return new ItemStatMods(HELD, List.of(mods));
    }

    /** Mods active while worn in the given slot. */
    public static ItemStatMods worn(EquipmentSlot slot, StatMod... mods) {
        return new ItemStatMods(Set.of(slot), List.of(mods));
    }

    public List<StatMod> mods() {
        return mods;
    }

    public Set<EquipmentSlot> slots() {
        return slots;
    }

    public boolean isActiveIn(EquipmentSlot slot) {
        return slots.contains(slot);
    }

    /** One line per mod using each mod's own colors, e.g. "+10 Strength". */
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