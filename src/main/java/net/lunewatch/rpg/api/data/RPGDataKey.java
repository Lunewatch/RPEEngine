package net.lunewatch.rpg.api.data;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * A handle to a deferred entity attachment type.
 * @param <T> attachment value type
 * @param holder deferred registry holder
 */
public record RPGDataKey<T>(DeferredHolder<AttachmentType<?>, AttachmentType<T>> holder) {
    /**
     * Resolves the attachment type after registration.
     * @return the registered attachment type
     * @throws IllegalStateException if the holder has not been bound
     */
    public AttachmentType<T> type() {
        return holder.get();
    }
}
