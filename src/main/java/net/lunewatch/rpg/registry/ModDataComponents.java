package net.lunewatch.rpg.registry;


import com.mojang.serialization.Codec;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.item.ItemStatMods;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Data components: per-ItemStack data. Items only. For players/entities use ModAttachments.
 *
 * <pre>
 * 1. Make a value type (a record, so it is immutable and has equals/hashCode):
 *
 *      public record Level(int value) {
 *          public static final Codec&lt;Level&gt; CODEC = Codec.INT.xmap(Level::new, Level::value);
 *          public static final StreamCodec&lt;RegistryFriendlyByteBuf, Level&gt; STREAM_CODEC =
 *                  ByteBufCodecs.VAR_INT.map(Level::new, Level::value);
 *      }
 *
 * 2. Register it with one of the helpers below:
 *
 *      public static final DeferredHolder&lt;DataComponentType&lt;?&gt;, DataComponentType&lt;Level&gt;> LEVEL =
 *              synced("level", Level.CODEC, Level.STREAM_CODEC);   // saved + sent to client
 *      ... persistent("secret", Codec.STRING);                      // saved, server-only
 *      ... flag("soulbound");                                       // no data, present/absent
 *
 * 3. Use it:
 *
 *      stack.set(ModDataComponents.LEVEL.get(), new Level(5));
 *      stack.get(ModDataComponents.LEVEL.get());                    // null if absent
 *      stack.getOrDefault(ModDataComponents.LEVEL.get(), new Level(1));
 *      stack.update(ModDataComponents.LEVEL.get(), new Level(1), l -> new Level(l.value() + 1));
 *      stack.remove(ModDataComponents.LEVEL.get());
 *
 * 4. Default on every stack of an item (do this inside a Supplier, see ModItems):
 *
 *      new Item.Properties().component(ModDataComponents.LEVEL.get(), new Level(1))
 *
 * Notes: never mutate values in place, always set a new instance. Use optionalFieldOf in
 * record codecs so you can add fields later without breaking old saves. Components must be
 * registered via COMPONENTS.register(modBus) in your mod constructor.
 * </pre>
 */
public final class ModDataComponents {
    private ModDataComponents() {}

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RPGEngine.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemStatMods>> STAT_MODS =
        synced("stat_mods", ItemStatMods.CODEC, ItemStatMods.STREAM_CODEC);


    /**
     * Creates a new persistent data component.
     */
    public static <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> persistent(
            String name, Codec<T> codec) {
        return COMPONENTS.registerComponentType(name, b -> b.persistent(codec));
    }

    /**
     * Creates a new persistent and network-synchronized data component. The stream codec is used
     */
    public static <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> synced(
            String name, Codec<T> codec, StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        return COMPONENTS.registerComponentType(name,
                b -> b.persistent(codec).networkSynchronized(streamCodec));
    }

    /**
     * Creates a new flag data component. A flag has no data, it is either present or absent.
     */
    public static DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> flag(String name) {
        return synced(name, Unit.CODEC, Unit.STREAM_CODEC);
    }
}