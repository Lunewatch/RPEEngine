package net.lunewatch.rpg.mob;

import net.lunewatch.rpg.api.damage.DamageCalculator;
import net.lunewatch.rpg.api.health.HealthOverride;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Internal mob-side combat, kept separate from player handling: outgoing damage
 * is the mob's attack stat run through the damage provider; incoming damage
 * reduces the mob's custom pool. Consumers use {@code RpgMobs.attack} instead.
 */
public final class MobCombat {
    private MobCombat() {}

    /**
     * Damage an RPG mob deals to a target: its attack stat through the damage provider.
     * @param attacker RPG mob
     * @param target damage recipient
     * @return final damage
     */
    public static double outgoingDamage(LivingEntity attacker, LivingEntity target) {
        double base = RpgMobs.type(attacker).orElseThrow().attackDamage().of(attacker);
        return DamageCalculator.calculateDamage(attacker, target, base);
    }

    /**
     * Applies an incoming damage event to an RPG mob's pool. Only RPG-mob
     * attacks, or sources allowed through {@link HealthOverride}, deal damage.
     * @param event incoming damage event for an RPG mob
     * @param damage already-calculated damage
     * @param rpgAttack whether the source is an RPG mob
     */
    public static void onIncomingDamage(LivingIncomingDamageEvent event, double damage, boolean rpgAttack) {
        LivingEntity target = event.getEntity();
        if ((!rpgAttack && !HealthOverride.allowsAdditionalDamage(target, event.getSource())) || damage == 0) {
            event.setCanceled(true);
            return;
        }
        target.getCombatTracker().recordDamage(event.getSource(), (float) Math.min(damage, Float.MAX_VALUE));
        RpgMobs.damagePool(target, damage);
        target.invulnerableTime = 0;
        event.setInvulnerabilityTicks(0);
        event.setAmount(0);
    }
}
