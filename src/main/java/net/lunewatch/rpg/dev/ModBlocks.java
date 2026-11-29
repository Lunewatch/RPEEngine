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