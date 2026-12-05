package net.lunewatch.rpg.api.mob;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * Melee goal for RPG mobs. Uses vanilla pathing and timing, but delivers damage
 * through {@link RpgMobs#attack}, so the mob's attack stat and damage provider apply.
 */
public class RpgMeleeAttackGoal extends MeleeAttackGoal {
    private final PathfinderMob mob;

    /**
     * Creates the goal.
     * @param mob wrapped RPG mob
     * @param speed movement speed modifier while chasing
     * @param followUnseen whether to keep following a target that is out of sight
     */
    public RpgMeleeAttackGoal(PathfinderMob mob, double speed, boolean followUnseen) {
        super(mob, speed, followUnseen);
        this.mob = mob;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (!canPerformAttack(target)) return;
        resetAttackCooldown();
        mob.swing(InteractionHand.MAIN_HAND);
        if (target instanceof ServerPlayer player) RpgMobs.attackPlayer(mob, player);
        else RpgMobs.attack(mob, target);
    }
}
