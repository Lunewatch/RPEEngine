package net.lunewatch.rpg.api.data;

import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Helpers for registering entity attachments.
 *
 * <pre>
 * private static final DeferredRegister&lt;AttachmentType&lt;?&gt;&gt; DATA = RPGData.registry("mygame");
 * public static final RPGDataKey&lt;Integer&gt; LEVEL = RPGData.create(DATA, "level", () -> 1, Codec.INT.fieldOf("level"));
 * // in mod constructor: DATA.register(modBus);
 * </pre>
 */
public final class RPGData {
    private RPGData() {}

    /**
     * Creates an attachment register for a mod namespace.
     * @param modId namespace used by registered attachment names
     * @return a new attachment register
     */
    public static DeferredRegister<AttachmentType<?>> registry(String modId) {
        return DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, modId);
    }

    /**
     * Registers a persistent attachment using a map codec.
     * Prefer immutable values and replace them through the entity attachment API.
     * @param <T> attachment value type
     * @param reg attachment register
     * @param name attachment path
     * @param defaultValue supplier used when the attachment is absent
     * @param codec persistence codec
     * @return a handle to the deferred attachment type
     */
    public static <T> RPGDataKey<T> create(DeferredRegister<AttachmentType<?>> reg, String name,
                                           Supplier<T> defaultValue, MapCodec<T> codec) {
        return create(reg, name, defaultValue, codec, b -> {});
    }

    /**
     * Registers a persistent attachment with additional builder configuration.
     * @param <T> attachment value type
     * @param reg attachment register
     * @param name attachment path
     * @param defaultValue supplier used when the attachment is absent
     * @param codec persistence codec
     * @param customizer configuration such as synchronization or copy-on-death
     * @return a handle to the deferred attachment type
     */
    public static <T> RPGDataKey<T> create(DeferredRegister<AttachmentType<?>> reg, String name,
                                           Supplier<T> defaultValue, MapCodec<T> codec,
                                           Consumer<AttachmentType.Builder<T>> customizer) {
        var holder = reg.register(name, () -> {
            AttachmentType.Builder<T> b = AttachmentType.builder(defaultValue).serialize(codec);
            customizer.accept(b);
            return b.build();
        });
        return new RPGDataKey<>(holder);
    }

    /**
     * Registers a persistent mutable attachment using value I/O serialization.
     * @param <T> serializable attachment value type
     * @param reg attachment register
     * @param name attachment path
     * @param defaultValue supplier of empty attachment values
     * @param customizer additional attachment builder configuration
     * @return a handle to the deferred attachment type
     */
    public static <T extends ValueIOSerializable> RPGDataKey<T> createSerializable(
            DeferredRegister<AttachmentType<?>> reg, String name, Supplier<T> defaultValue,
            Consumer<AttachmentType.Builder<T>> customizer) {
        var holder = reg.register(name, () -> {
            AttachmentType.Builder<T> b = AttachmentType.serializable(defaultValue);
            customizer.accept(b);
            return b.build();
        });
        return new RPGDataKey<>(holder);
    }

    /**
     * Registers an attachment that is neither saved nor synchronized.
     * @param <T> attachment value type
     * @param reg attachment register
     * @param name attachment path
     * @param defaultValue supplier used when the attachment is absent
     * @return a handle to the deferred attachment type
     */
    public static <T> RPGDataKey<T> createTransient(DeferredRegister<AttachmentType<?>> reg, String name,
                                                    Supplier<T> defaultValue) {
        var holder = reg.register(name, () -> AttachmentType.builder(defaultValue).build());
        return new RPGDataKey<>(holder);
    }

    /**
     * Registers an attachment register on a mod event bus.
     * @param reg attachment register
     * @param bus mod event bus
     */
    public static void register(DeferredRegister<AttachmentType<?>> reg, IEventBus bus) {
        reg.register(bus);
    }
}
