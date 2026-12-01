package net.lunewatch.rpg.api.item;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.StatChanges;
import net.lunewatch.rpg.api.stat.StatProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * Provides modifiers from every equipment slot on any living entity.
 * The engine registers an instance automatically.
 */
public final class ItemStatProvider implements StatProvider {
    /** Identifier used to invalidate the built-in equipment provider. */
    public static final Identifier ID = Identifier.fromNamespaceAndPath(RPGEngine.MODID, "item_stat_provider");

    /**
     * Emits active item modifiers from all equipment slots.
     * @param entity living entity whose equipment is read
     * @param changes collector receiving the item contributions
     */
    @Override
    public void provide(LivingEntity entity, StatChanges changes) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            for (StatMod mod : ItemStatMods.get(entity.getItemBySlot(slot)).activeIn(slot)) {
                changes.add(mod.stat(), mod.target(), mod.operation(), mod.amount());
            }
        }
    }
}
