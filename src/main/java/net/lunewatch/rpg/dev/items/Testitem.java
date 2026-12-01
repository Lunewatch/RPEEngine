package net.lunewatch.rpg.dev.items;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.item.ItemStatMods;
import net.lunewatch.rpg.api.item.StatMod;
import net.lunewatch.rpg.api.stat.StatOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class Testitem extends BaseItem {
    public Testitem(Properties properties) {
        super(properties, ItemStatMods.held(
            StatMod.of(Identifier.fromNamespaceAndPath(RPGEngine.MODID, "test/value"), Component.literal("Test"), 100, StatOperation.ADD)
        ));

    }
}
