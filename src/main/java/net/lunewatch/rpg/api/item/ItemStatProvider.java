package net.lunewatch.rpg.api.item;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.StatProvider;
import net.lunewatch.rpg.api.stat.Stats;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.function.Consumer;

public class ItemStatProvider implements StatProvider {

    @Override
    public void provide(LivingEntity entity, Consumer<StatMod> out) {
        ArrayList<StatMod> mods = new ArrayList<>();
        Player player = (Player) entity;
        player.sendSystemMessage(Component.literal("Finding item stat mods"));

        mods.addAll(ItemStatMods.get(player.getMainHandItem()).activeIn(EquipmentSlot.MAINHAND));
        mods.addAll(ItemStatMods.get(player.getItemBySlot(EquipmentSlot.HEAD)).activeIn(EquipmentSlot.HEAD));
        mods.addAll(ItemStatMods.get(player.getItemBySlot(EquipmentSlot.BODY)).activeIn(EquipmentSlot.BODY));
        mods.addAll(ItemStatMods.get(player.getItemBySlot(EquipmentSlot.LEGS)).activeIn(EquipmentSlot.LEGS));
        mods.addAll(ItemStatMods.get(player.getItemBySlot(EquipmentSlot.FEET)).activeIn(EquipmentSlot.FEET));
        player.sendSystemMessage(Component.literal("Found " + mods.size() + " item stat mods"));

        for (StatMod mod : mods) {
            out.accept(mod);
        }
    }

    public static void register() {
        Stats.engine().registerStatProvider(Identifier.fromNamespaceAndPath(RPGEngine.MODID, "item_stat_provider"), 0, new ItemStatProvider());
    }
}
