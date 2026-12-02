package net.lunewatch.rpg.statengine;

import java.util.Map;
import net.lunewatch.rpg.RPGEngine;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class StatAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RPGEngine.MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StatSnapshot>> SNAPSHOT =
            TYPES.register("stat_snapshot", () -> AttachmentType.builder(() -> new StatSnapshot(Map.of()))
                    .sync(StatSnapshot.STREAM_CODEC).build());

    private StatAttachments() {}
}
