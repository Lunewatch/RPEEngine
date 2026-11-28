package net.lunewatch.rpg.dev;

import java.util.function.Function;
import java.util.function.Supplier;


import net.lunewatch.rpg.RPGEngine;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * All blocks. block() registers the block and its BlockItem together, so you can't forget
 * the item. Add your own presets (ore(), stone()...) that call it.
 *
 * <pre>
 * Plain block + item:
 *      public static final DeferredBlock&lt;Block&gt; RUBY_ORE = block("ruby_ore",
 *              () -> BlockBehaviour.Properties.of().strength(3.0f).requiresCorrectToolForDrops());
 *
 * Custom block class + item:
 *      public static final DeferredBlock&lt;AltarBlock&gt; ALTAR = block("altar", AltarBlock::new,
 *              () -> BlockBehaviour.Properties.of().strength(5.0f));
 *
 * Block with no item (technical blocks):
 *      public static final DeferredBlock&lt;Block&gt; PORTAL = blockNoItem("portal", Block::new,
 *              BlockBehaviour.Properties::of);
 * </pre>
 *
 * Properties are passed as a Supplier so they are built at registration time. Register via
 * BLOCKS.register(modBus) in your mod constructor, alongside ModItems.ITEMS. Models,
 * blockstates, loot tables and lang entries are still separate (datagen is the easiest route).
 */
public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RPGEngine.MODID);

    /** Block with no item. Sets the registry id on the properties, which blocks require. */
    public static <B extends Block> DeferredBlock<B> blockNoItem(
        String name, Function<BlockBehaviour.Properties, B> factory,
        Supplier<BlockBehaviour.Properties> props) {
        return BLOCKS.register(name, id ->
            factory.apply(props.get().setId(ResourceKey.create(Registries.BLOCK, id))));
    }

    /** Custom block class + its BlockItem. */
    public static <B extends Block> DeferredBlock<B> block(
        String name, Function<BlockBehaviour.Properties, B> factory,
        Supplier<BlockBehaviour.Properties> props) {
        DeferredBlock<B> block = blockNoItem(name, factory, props);
        ModItems.item(name, p -> new BlockItem(block.get(), p.useBlockDescriptionPrefix()), Item.Properties::new);
        return block;
    }

    /** Plain block + item. */
    public static DeferredBlock<Block> block(String name, Supplier<BlockBehaviour.Properties> props) {
        return block(name, Block::new, props);
    }
}