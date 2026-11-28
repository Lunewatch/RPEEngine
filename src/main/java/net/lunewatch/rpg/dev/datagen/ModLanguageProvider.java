package net.lunewatch.rpg.dev.datagen;

import net.lunewatch.rpg.RPGEngine;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLanguageProvider extends LanguageProvider {
    public ModLanguageProvider(PackOutput output) {
        super(output, RPGEngine.MODID, "en_us");
    }

    @Override
    protected void addTranslations() {
        // Creative Tabs
        this.add("itemGroup." + RPGEngine.MODID + ".example_tab", "Example Tab");

        // Items
        this.add("item.rpgengine.example_item", "Example Item");
    }
}
