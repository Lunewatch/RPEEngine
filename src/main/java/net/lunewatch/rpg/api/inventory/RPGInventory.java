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
 * <p>The filter is enforced by {@link #insert(ItemStack)} and by menu slot
 * placement, but not by direct calls such as {@link #setItem(int, ItemStack)}.
 * When obtained from a definition, mutations should run on the server thread.
 */
public class RPGInventory extends SimpleContainer implements ValueIOSerializable {
    private record Entry(int slot, ItemStack stack) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("Slot").forGetter(Entry::slot),
                ItemStack.MAP_CODEC.forGetter(Entry::stack)
        ).apply(instance, Entry::new));
    }
    private final Predicate<ItemStack> filter;

    /**
     * Creates empty storage with the supplied placement filter.
     * @param size number of slots
     * @param filter predicate accepting permitted stacks
     * @throws NullPointerException if {@code filter} is null
     */
    public RPGInventory(int size, Predicate<ItemStack> filter) {
        super(size);
        this.filter = Objects.requireNonNull(filter, "filter");
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) { return filter.test(stack); }

    /**
     * Inserts into the whole inventory while respecting the filter.
     * @param stack stack to insert
     * @return the remaining items, or {@link ItemStack#EMPTY} if all fit
     */
    public ItemStack insert(ItemStack stack) {
        return filter.test(stack) ? addItem(stack) : stack;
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
        var list = out.list("Items", Entry.CODEC);
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) list.add(new Entry(i, getItem(i)));
        }
    }

    @Override
    public void deserialize(ValueInput in) {
        NonNullList<ItemStack> list = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        for (Entry entry : in.listOrEmpty("Items", Entry.CODEC)) {
            if (entry.slot() >= 0 && entry.slot() < list.size()) list.set(entry.slot(), entry.stack());
        }
        for (int i = 0; i < list.size(); i++) setItem(i, list.get(i));
    }
}
