package net.lunewatch.rpg.mob;

import net.lunewatch.rpg.RPGEngine;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class MobAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RPGEngine.MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MobData>> MOB =
            TYPES.register("mob", () -> AttachmentType.builder(
                    () -> new MobData(Identifier.fromNamespaceAndPath(RPGEngine.MODID, "uninitialized"), 0, java.util.Map.of()))
                    .serialize(MobData.CODEC).build());

    private MobAttachments() {}
}

