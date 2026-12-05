package net.lunewatch.rpg.statengine;

import net.lunewatch.rpg.registry.ModAttachments;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** @deprecated use {@link ModAttachments}. */
@Deprecated
public final class StatAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES = ModAttachments.TYPES;
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StatSnapshot>> SNAPSHOT = ModAttachments.SNAPSHOT;

    private StatAttachments() {}
}
