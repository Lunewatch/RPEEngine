package net.lunewatch.rpg.event;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.mob.MobCombat;
import net.lunewatch.rpg.api.health.HealthOverride;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

@EventBusSubscriber(modid = RPGEngine.MODID)
public class DamageEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        double damage = event.getAmount();
        boolean rpgAttack = false;
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            var attackerType = RpgMobs.type(attacker);
            if (attackerType.isPresent()) {
                rpgAttack = true;
                damage = MobCombat.outgoingDamage(attacker, target);
            }
        }
        if (target instanceof ServerPlayer player && HealthOverride.isEnabled()) {
            event.setCanceled(true);
            if (rpgAttack || HealthOverride.allowsAdditionalDamage(target, event.getSource())) {
                HealthOverride.applyDamage(player, event.getSource(), damage);
            }
        } else if (RpgMobs.type(target).isPresent()) {
            MobCombat.onIncomingDamage(event, damage, rpgAttack);
        } else {
            if (damage > Float.MAX_VALUE) {
                throw new IllegalArgumentException("Damage exceeds vanilla's float range for " + target.getUUID());
            }
            event.setAmount((float) damage);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHeal(LivingHealEvent event) {
        if (!event.getEntity().level().isClientSide() && RpgMobs.type(event.getEntity()).isPresent()) {
            RpgMobs.heal(event.getEntity(), event.getAmount());
            event.setAmount(0);
        }
    }
}
