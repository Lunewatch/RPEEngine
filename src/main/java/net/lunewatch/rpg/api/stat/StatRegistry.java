package net.lunewatch.rpg.api.stat;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import com.mojang.serialization.Codec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.ApiStatus;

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
    private static final Map<Identifier, StatType<?>> BY_ID = new ConcurrentHashMap<>();

    private final String modId;
    private final DeferredRegister<AttachmentType<?>> attachments;
    private final List<StatType<?>> statTypes = new ArrayList<>();

    /**
     * Creates a new stat registry for the given mod id. Each mod should create one of these, and register all its stats through it.
     * @param modId the mod id
     */
    public StatRegistry(String modId) {
        this.modId = modId;
        this.attachments = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, modId);
        ALL.add(this);
    }

    // ------------------------------------------------------------------
    // Registration
    // ------------------------------------------------------------------

    /**
     * Creates a new stat type for the given attachment and default value. The attachment must be registered through this registry.
     * @param attachment the attachment to wrap as a stat type
     * @param defaultValue the default value for this stat type
     * @return the new stat type
     * @param <T> the type of the stat
     */
    private <T> StatType<T> getStatType(
            DeferredHolder<AttachmentType<?>, AttachmentType<T>> attachment, Supplier<T> defaultValue) {
        StatType<T> stat = new StatType<>(attachment, defaultValue);
        statTypes.add(stat);
        BY_ID.put(attachment.getId(), stat);
        return stat;
    }

    /**
     * Registers a new stat type with the given name, default value, and attachment configuration. The attachment will be registered through this registry.
     * @param name the name of the stat type, without the mod id prefix
     * @param defaultValue the default value for this stat type
     * @param config the configuration for the attachment type
     * @return the new stat type
     * @param <T> the type of the stat
     */
    public <T> StatType<T> register(
            String name, Supplier<T> defaultValue, UnaryOperator<AttachmentType.Builder<T>> config) {
        return getStatType(
                attachments.register(name, () -> config.apply(AttachmentType.builder(defaultValue)).build()),
                defaultValue);
    }

    /**
     * Registers a new stat type that is saved to disk, with the given name, default value, and codec. The attachment will be registered through this registry.
     * This is not synced to clients, for server-side.
     * @param name the name of the stat type, without the mod id prefix
     * @param defaultValue the default value for this stat type
     * @param codec the codec for the stat type
     * @param copyOnDeath whether the stat should be copied to the player on death
     * @return the new stat type
     * @param <T> the type of the stat
     */
    public <T> StatType<T> saved(String name, Supplier<T> defaultValue, Codec<T> codec, boolean copyOnDeath) {
        return register(name, defaultValue, b -> {
            b.serialize(codec.fieldOf("value"));
            if (copyOnDeath) b.copyOnDeath();
            return b;
        });
    }

    /**
     * Registers a new stat type that is synced to clients, with the given name, default value, codec, and stream codec. The attachment will be registered through this registry.
     * This is synecd to clients, used for HUDS, or anything required to be known by the client. Needs a {@link StreamCodec}.
     * @param name the name of the stat type, without the mod id prefix
     * @param defaultValue the default value for this stat type
     * @param codec the codec for the stat type
     * @param streamCodec the stream codec for the stat type
     * @param copyOnDeath whether the stat should be copied to the player on death
     * @return the new stat type
     * @param <T> the type of the stat
     */
    public <T> StatType<T> synced(
            String name, Supplier<T> defaultValue, Codec<T> codec,
            StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec, boolean copyOnDeath) {
        return register(name, defaultValue, b -> {
            b.serialize(codec.fieldOf("value")).sync(streamCodec);
            if (copyOnDeath) b.copyOnDeath();
            return b;
        });
    }

    /**
     * Registers a new stat type that is transient, with the given name and default value. The attachment will be registered through this registry.
     * This is not saved to disk, and is not synced to clients.
     * @param name the name of the stat type, without the mod id prefix
     * @param defaultValue the default value for this stat type
     * @return the new stat type
     * @param <T> the type of the stat
     */
    public <T> StatType<T> transientData(String name, Supplier<T> defaultValue) {
        return register(name, defaultValue, b -> b);
    }

    /**
     * Registers the attachments in this registry with the given mod event bus. This should be called during mod initialization, on the common side.
     * @param modBus the mod event bus to register with
     */
    public void register(IEventBus modBus) {
        attachments.register(modBus);
    }

    /**
     * Finds a stat type by its registered id. Returns an empty optional if no stat type is registered with the given id.
     * @param id the id of the stat type to find
     * @return an optional containing the stat type, or empty if not found
     */
    public static Optional<StatType<?>> find(Identifier id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    // ------------------------------------------------------------------
    // Lookup (for the engine)
    // ------------------------------------------------------------------

    @ApiStatus.Internal
    public String getModId() {
        return modId;
    }

    /** Stats registered through this registry, in registration order. */
    @ApiStatus.Internal
    public List<StatType<?>> getStatTypes() {
        return Collections.unmodifiableList(statTypes);
    }

    /** Every StatRegistry created by any mod. */
    @ApiStatus.Internal
    public static List<StatRegistry> getAll() {
        return Collections.unmodifiableList(ALL);
    }

    /** Every stat from every mod's registry. */
    @ApiStatus.Internal
    public static List<StatType<?>> allStatTypes() {
        List<StatType<?>> out = new ArrayList<>();
        for (StatRegistry registry : ALL) out.addAll(registry.statTypes);
        return out;
    }
}