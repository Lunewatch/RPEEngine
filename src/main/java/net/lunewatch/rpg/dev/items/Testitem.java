package net.lunewatch.rpg.dev.items;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.item.ItemStatMods;
import net.lunewatch.rpg.api.item.StatMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

public class Testitem extends BaseItem {
    public Testitem(Properties properties) {
        super(properties, ItemStatMods.held(
            StatMod.of(Identifier.fromNamespaceAndPath(RPGEngine.MODID, "strength"), Component.literal("Strength"), -10),
            StatMod.of(Identifier.fromNamespaceAndPath(RPGEngine.MODID, "speed"), Component.literal("Speed"), 58)
        ));

    }
}
