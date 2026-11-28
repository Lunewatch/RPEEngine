package net.lunewatch.rpg.statengine;

import java.util.function.Supplier;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * A registered stat: wraps the attachment it was registered as, plus its default supplier so
 * the default can be read without a holder. Created by StatRegistry, never by hand.
 */
public record StatType<T>(
    DeferredHolder<AttachmentType<?>, AttachmentType<T>> attachment,
    Supplier<T> defaultSupplier) {

    /** Registry path of the stat, e.g. "mana". */
    public String id() {
        return attachment.getId().getPath();
    }

    /** Full id including the owning mod's namespace, e.g. "theirmod:mana". */
    public String fullId() {
        return attachment.getId().toString();
    }

    /** A fresh default value. No holder needed. */
    public T defaultValue() {
        return defaultSupplier.get();
    }

    public T get(IAttachmentHolder holder) {
        return holder.getData(attachment.get());
    }

    public void set(IAttachmentHolder holder, T value) {
        holder.setData(attachment.get(), value);
    }
}