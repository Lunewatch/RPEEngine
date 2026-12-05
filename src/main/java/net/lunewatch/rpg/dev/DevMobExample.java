package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.damage.DamageCalculator;
import net.lunewatch.rpg.api.health.PlayerHealthPool;
import net.lunewatch.rpg.api.mob.MobNameTag;
import net.lunewatch.rpg.api.mob.RpgMeleeAttackGoal;
import net.lunewatch.rpg.api.mob.RpgMobType;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.lunewatch.rpg.api.mob.MobStat;
import net.lunewatch.rpg.api.mob.MobStatChange;
import net.lunewatch.rpg.api.mob.MobStatOperation;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.Stats;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

/** Playable development example; player pools are intentionally not persisted. */
public final class DevMobExample {
    private static final StatRegistry STATS = new StatRegistry("rpgengine_dev");
    public static final NumericStat PLAYER_HEALTH = STATS.register("player_health", 200, 1, 1.0e9);
    public static final MobStat MOB_HEALTH = new MobStat(
            Identifier.fromNamespaceAndPath("rpgengine_dev", "mob_health"), 100, 1, 1.0e9);
    public static final MobStat MOB_ATTACK = new MobStat(
            Identifier.fromNamespaceAndPath("rpgengine_dev", "mob_attack"), 10, 0, 1.0e9);
    public static final RpgMobType HUNTER = RpgMobType.builder(
                    Identifier.fromNamespaceAndPath(RPGEngine.MODID, "dev_hunter"),
                    EntityType.HUSK, MOB_HEALTH, MOB_ATTACK)
            .baseStat(MOB_HEALTH, 300)
            .baseStat(MOB_ATTACK, 25)
            .stats((entity, changes) -> {
                if (entity.isOnFire()) changes.accept(new MobStatChange(MOB_ATTACK, MobStatOperation.MULTIPLY, 1.5));
            })
            .nameTag(MobNameTag.healthBar(Component.literal("RPG Hunter"), 10))
            .goals(true, mob -> {
                PathfinderMob hunter = (PathfinderMob) mob;
                hunter.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(hunter, Player.class, true));
                hunter.goalSelector.addGoal(1, new RpgMeleeAttackGoal(hunter, 1.2, true));
            }).build();

    public static final PlayerHealthPool PLAYER_POOL =
            new PlayerHealthPool(player -> Stats.engine().get(player, PLAYER_HEALTH));

    private DevMobExample() {}

    public static void initialize() {
        RpgMobs.register(HUNTER);
        DamageCalculator.registerProvider((attacker, target, baseDamage) -> baseDamage*5);
        PLAYER_POOL.install(true);
    }
}
