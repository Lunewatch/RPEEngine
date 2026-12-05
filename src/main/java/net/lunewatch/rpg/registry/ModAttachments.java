package net.lunewatch.rpg.registry;

import java.util.Map;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.currency.CurrencyAttachment;
import net.lunewatch.rpg.api.inventory.InventoryPolicies;
import net.lunewatch.rpg.statengine.StatSnapshot;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RPGEngine.MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StatSnapshot>> SNAPSHOT =
            TYPES.register("stat_snapshot", () -> AttachmentType.builder(() -> new StatSnapshot(Map.of()))
                    .sync(StatSnapshot.STREAM_CODEC).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CurrencyAttachment>> CURRENCIES =
            TYPES.register("currencies", () -> AttachmentType.builder(() -> new CurrencyAttachment(Map.of()))
                    .serialize(CurrencyAttachment.MAP_CODEC).copyOnDeath()
                    .sync((holder, player) -> holder == player, CurrencyAttachment.STREAM_CODEC).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<InventoryPolicies>> INVENTORY_POLICIES =
            TYPES.register("inventory_policies", () -> AttachmentType.builder(() -> new InventoryPolicies(Map.of()))
                    .serialize(InventoryPolicies.CODEC).copyOnDeath().build());

    private ModAttachments() {}
}
