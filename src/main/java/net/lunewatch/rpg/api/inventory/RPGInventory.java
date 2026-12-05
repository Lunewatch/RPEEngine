package net.lunewatch.rpg.api.inventory;

import java.util.function.Predicate;
import java.util.Objects;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

/**
 * Mutable, persistent item storage for an entity.
 *
 * <p>The filter and unlocked-slot limit are enforced by
 * {@link #insert(ItemStack)} and menu interaction, but not by direct container
 * mutations or the {@link #count(Predicate)} and {@link #consume(Predicate, int)}
 * helpers. When obtained from a definition, mutations should run on the server
 * thread.
 */
public class RPGInventory extends SimpleContainer implements ValueIOSerializable {
    private record Entry(int slot, ItemStack stack) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("Slot").forGetter(Entry::slot),
                ItemStack.MAP_CODEC.forGetter(Entry::stack)
        ).apply(instance, Entry::new));
    }
    private final Predicate<ItemStack> filter;
    private int unlockedSlots;

    /**
     * Creates empty storage with the supplied placement filter.
     * @param size number of slots
     * @param filter predicate accepting permitted stacks
     * @throws NullPointerException if {@code filter} is null
     */
    public RPGInventory(int size, Predicate<ItemStack> filter) {
        super(size);
        this.filter = Objects.requireNonNull(filter, "filter");
        this.unlockedSlots = size;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isSlotUnlocked(slot) && filter.test(stack);
    }

    /**
     * Returns the number of consecutive slots available from slot zero.
     * New inventories and inventories saved before this limit was introduced
     * have all slots unlocked.
     *
     * @return the persisted unlocked-slot count
     */
    public int unlockedSlots() {
        return unlockedSlots;
    }

    /**
     * Changes the number of consecutive unlocked slots. Contents in newly
     * locked slots remain stored and become visible again when unlocked.
     *
     * @param count unlocked slots, from zero through the inventory capacity
     * @throws IllegalArgumentException if the count is outside that range
     */
    public void setUnlockedSlots(int count) {
        if (count < 0 || count > getContainerSize()) {
            throw new IllegalArgumentException("Unlocked slots must be between 0 and " + getContainerSize());
        }
        if (unlockedSlots != count) {
            unlockedSlots = count;
            setChanged();
        }
    }

    /**
     * Checks whether a storage slot is within the unlocked prefix.
     * @param slot zero-based storage slot
     * @return whether the slot exists and is unlocked
     */
    public boolean isSlotUnlocked(int slot) {
        return slot >= 0 && slot < unlockedSlots;
    }

    /**
     * Inserts across all unlocked slots, including those on other pages, while
     * respecting the filter.
     * @param stack stack to insert
     * @return the remaining items, or {@link ItemStack#EMPTY} if all fit
     */
    public ItemStack insert(ItemStack stack) {
        if (stack.isEmpty() || !filter.test(stack)) return stack;
        ItemStack remaining = stack.copy();
        for (int i = 0; i < unlockedSlots && !remaining.isEmpty(); i++) {
            ItemStack target = getItem(i);
            if (ItemStack.isSameItemSameComponents(target, remaining)) {
                int amount = Math.min(remaining.getCount(), getMaxStackSize(target) - target.getCount());
                if (amount > 0) {
                    target.grow(amount);
                    remaining.shrink(amount);
                    setChanged();
                }
            }
        }
        for (int i = 0; i < unlockedSlots && !remaining.isEmpty(); i++) {
            if (getItem(i).isEmpty()) {
                setItem(i, remaining.split(Math.min(remaining.getCount(), getMaxStackSize(remaining))));
            }
        }
        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }

    /**
     * Counts items in matching, nonempty stacks across all slots.
     * @param match predicate selecting stacks to count
     * @return the sum of matching stack counts
     */
    public int count(Predicate<ItemStack> match) {
        int total = 0;
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack s = getItem(i);
            if (!s.isEmpty() && match.test(s)) total += s.getCount();
        }
        return total;
    }

    /**
     * Removes matching items in slot order.
     * @param match predicate selecting stacks to consume
     * @param amount maximum number of items to remove
     * @return the number actually removed; zero when {@code amount} is nonpositive
     */
    public int consume(Predicate<ItemStack> match, int amount) {
        int left = amount;
        for (int i = 0; i < getContainerSize() && left > 0; i++) {
            ItemStack s = getItem(i);
            if (s.isEmpty() || !match.test(s)) continue;
            int take = Math.min(left, s.getCount());
            s.shrink(take);
            left -= take;
        }
        setChanged();
        return amount - left;
    }

    @Override
    public void serialize(ValueOutput out) {
        out.putInt("UnlockedSlots", unlockedSlots);
        var list = out.list("Items", Entry.CODEC);
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) list.add(new Entry(i, getItem(i)));
        }
    }

    @Override
    public void deserialize(ValueInput in) {
        int savedUnlocked = in.getIntOr("UnlockedSlots", getContainerSize());
        if (savedUnlocked < 0) throw new IllegalArgumentException("Saved unlocked slot count is negative");
        setUnlockedSlots(Math.min(savedUnlocked, getContainerSize()));
        NonNullList<ItemStack> list = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        for (Entry entry : in.listOrEmpty("Items", Entry.CODEC)) {
            if (entry.slot() >= 0 && entry.slot() < list.size()) list.set(entry.slot(), entry.stack());
        }
        for (int i = 0; i < list.size(); i++) setItem(i, list.get(i));
    }
}
