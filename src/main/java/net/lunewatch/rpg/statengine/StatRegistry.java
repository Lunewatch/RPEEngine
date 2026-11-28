package net.lunewatch.rpg.statengine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import com.mojang.serialization.Codec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers stats (data attachments) under a mod's own namespace. Each mod that uses the
 * library creates one of these with its mod id. Every registry created is tracked so the
 * engine can find every stat from every mod.
 *
 * <pre>
 * public static final StatRegistry STATS = new StatRegistry("mymod");
 *
 * public static final StatType&lt;Mana&gt; MANA =
 *         STATS.synced("mana", () -> new Mana(100, 100), Mana.CODEC, Mana.STREAM_CODEC, true);
 * public static final StatType&lt;Integer&gt; GOLD = STATS.saved("gold", () -> 0, Codec.INT, true);
 * public static final StatType&lt;Integer&gt; COMBAT = STATS.transientData("combat", () -> 0);
 *
 * // in the mod constructor:
 * STATS.register(modBus);
 * </pre>
 *
 * The registry field must be declared above the stat fields, and must be registered on the
 * mod event bus before registries freeze (the mod constructor is the safe place).
 */
public final class StatRegistry {

    private static final List<StatRegistry> ALL = new CopyOnWriteArrayList<>();

    private final String modId;
    private final DeferredRegister<AttachmentType<?>> attachments;
    private final List<StatType<?>> statTypes = new ArrayList<>();

    public StatRegistry(String modId) {
        this.modId = modId;
        this.attachments = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, modId);
        ALL.add(this);
    }

    // ------------------------------------------------------------------
    // Registration
    // ------------------------------------------------------------------

    /** Wraps a registered attachment as a StatType and records it. */
    private <T> StatType<T> getStatType(
            DeferredHolder<AttachmentType<?>, AttachmentType<T>> attachment, Supplier<T> defaultValue) {
        StatType<T> stat = new StatType<>(attachment, defaultValue);
        statTypes.add(stat);
        return stat;
    }

    /** Fully custom: apply any builder options you need. */
    public <T> StatType<T> register(
            String name, Supplier<T> defaultValue, UnaryOperator<AttachmentType.Builder<T>> config) {
        return getStatType(
                attachments.register(name, () -> config.apply(AttachmentType.builder(defaultValue)).build()),
                defaultValue);
    }

    /** Saved to disk, not synced. Server-side data. */
    public <T> StatType<T> saved(String name, Supplier<T> defaultValue, Codec<T> codec, boolean copyOnDeath) {
        return register(name, defaultValue, b -> {
            b.serialize(codec.fieldOf("value"));
            if (copyOnDeath) b.copyOnDeath();
            return b;
        });
    }

    /** Saved to disk and synced to clients. Needed for HUDs and client-visible data. */
    public <T> StatType<T> synced(
            String name, Supplier<T> defaultValue, Codec<T> codec,
            StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec, boolean copyOnDeath) {
        return register(name, defaultValue, b -> {
            b.serialize(codec.fieldOf("value")).sync(streamCodec);
            if (copyOnDeath) b.copyOnDeath();
            return b;
        });
    }

    /** Runtime only: never saved, never synced. */
    public <T> StatType<T> transientData(String name, Supplier<T> defaultValue) {
        return register(name, defaultValue, b -> b);
    }

    /** Call once from the owning mod's constructor. */
    public void register(IEventBus modBus) {
        attachments.register(modBus);
    }

    // ------------------------------------------------------------------
    // Lookup (for the engine)
    // ------------------------------------------------------------------

    public String getModId() {
        return modId;
    }

    /** Stats registered through this registry, in registration order. */
    public List<StatType<?>> getStatTypes() {
        return Collections.unmodifiableList(statTypes);
    }

    /** Every StatRegistry created by any mod. */
    public static List<StatRegistry> getAll() {
        return Collections.unmodifiableList(ALL);
    }

    /** Every stat from every mod's registry. */
    public static List<StatType<?>> allStatTypes() {
        List<StatType<?>> out = new ArrayList<>();
        for (StatRegistry registry : ALL) out.addAll(registry.statTypes);
        return out;
    }
}