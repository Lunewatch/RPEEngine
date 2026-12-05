package net.lunewatch.rpg.mob;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.lunewatch.rpg.api.mob.MobStat;
import net.lunewatch.rpg.api.mob.MobStatChange;
import net.lunewatch.rpg.api.mob.RpgMobType;
import net.minecraft.world.entity.LivingEntity;


/** Evaluates one mob definition independently of the player stat engine. */
public final class MobStats {
    private static final Set<LivingEntity> CALCULATING = Collections.newSetFromMap(new IdentityHashMap<>());

    private MobStats() {}

    public static double get(LivingEntity entity, RpgMobType type, MobData data, MobStat stat) {
        Objects.requireNonNull(stat, "stat");
        Double base = type.baseStats().get(stat);
        if (base == null) throw new IllegalArgumentException("Unknown mob stat " + stat.id() + " for " + type.id());
        base = data.stats().getOrDefault(stat.id(), base);
        if (!CALCULATING.add(entity)) throw new IllegalStateException("Recursive mob stat calculation for " + entity.getUUID());
        try {
            List<MobStatChange> changes = new ArrayList<>();
            type.provideStats(entity, change -> {
                Objects.requireNonNull(change, "mob stat change");
                if (!type.baseStats().containsKey(change.stat())) {
                    throw new IllegalArgumentException("Unknown mob stat " + change.stat().id() + " for " + type.id());
                }
                changes.add(change);
            });
            return MobStatCalculation.calculate(stat, base, changes);
        } finally {
            CALCULATING.remove(entity);
        }
    }
}
