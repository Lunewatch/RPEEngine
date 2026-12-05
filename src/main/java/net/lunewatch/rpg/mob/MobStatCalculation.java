package net.lunewatch.rpg.mob;

import java.util.List;
import net.lunewatch.rpg.api.mob.MobStat;
import net.lunewatch.rpg.api.mob.MobStatChange;

/** Mob-only numeric calculation. */
public final class MobStatCalculation {
    private MobStatCalculation() {}

    public static double calculate(MobStat stat, double base, List<MobStatChange> changes) {
        double add = 0;
        double multiply = 1;
        double additiveMultiply = 1;
        for (MobStatChange change : changes) {
            if (!stat.equals(change.stat())) continue;
            switch (change.operation()) {
                case ADD -> add += change.amount();
                case MULTIPLY -> multiply *= change.amount();
                case ADDITIVE_MULTIPLY -> additiveMultiply += change.amount() - 1;
            }
            if (!Double.isFinite(add) || !Double.isFinite(multiply) || !Double.isFinite(additiveMultiply)) {
                throw new IllegalArgumentException("Non-finite modifier result for mob stat " + stat.id());
            }
        }
        double value = (base + add) * multiply * additiveMultiply;
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite mob stat " + stat.id());
        return Math.max(stat.min(), Math.min(stat.max(), value));
    }
}
