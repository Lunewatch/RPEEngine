package net.lunewatch.rpg.dev.datagen;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.dev.ModItems;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;

public class ModModelProvider extends ModelProvider {
    public ModModelProvider(PackOutput output) {
        super(output, RPGEngine.MODID);
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        // TODO
        //itemModels.generateFlatItem(ModItems.EXAMPLE_ITEM.get(), Items.DIAMOND_SHOVEL, ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ModItems.TEST_ITEM.get(), Items.DIAMOND_SHOVEL, ModelTemplates.FLAT_ITEM);
    }
}
