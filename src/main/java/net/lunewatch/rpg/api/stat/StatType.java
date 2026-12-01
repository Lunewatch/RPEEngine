package net.lunewatch.rpg.api.stat;

import java.util.function.Supplier;

import net.lunewatch.rpg.api.event.StatChangeEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Wraps a registered attachment as a stat type. This is the main interface for interacting with stats.
 * <p>
 * Not intended to be manually constructed; use {@link StatRegistry} to create new stat types.
 */
public record StatType<T>(
    DeferredHolder<AttachmentType<?>, AttachmentType<T>> attachment,
    Supplier<T> defaultSupplier) {

    /**
     * Returns the id of the stat, e.g. "mana".
     * @return the id of the stat
     */
    public String id() {
        return attachment.getId().getPath();
    }

    /**
     * Returns the full id of the stat, e.g. "mymod:mana".
     * @return the full id of the stat
     */
    public String fullId() {
        return attachment.getId().toString();
    }

    /**
     * Returns the identifier of the stat, e.g. "mymod:mana".
     * @return the identifier of the stat
     */
    public Identifier identifier() {
        return attachment.getId();
    }

    /**
     * Returns the default value for this stat.
     * @return the default value
     */
    public T defaultValue() {
        return defaultSupplier.get();
    }

    /**
     * Gets the value of this stat for the given holder.
     * If the holder does not have a value for this stat, the default value is returned, and the holder is updated to have that value.
     * @param holder the holder to get the value from
     * @return the value of this stat for the given holder
     */
    public T get(IAttachmentHolder holder) {
        return holder.getData(attachment.get());
    }

    /**
     * Sets the value of this stat for the given holder.
     * @param holder the holder to set the value for
     * @param value the value to set
     */
    public void set(IAttachmentHolder holder, T value) {
        T oldValue = holder.getData(attachment.get());

        StatChangeEvent.Pre pre = new StatChangeEvent.Pre((Entity) holder, this, oldValue, value);
        NeoForge.EVENT_BUS.post(pre);
        if (pre.isCanceled()) return;

        @SuppressWarnings("unchecked")
        T finalValue = (T) pre.getNewValue();      // a handler may have changed it

        holder.setData(attachment.get(), finalValue);
    }
}