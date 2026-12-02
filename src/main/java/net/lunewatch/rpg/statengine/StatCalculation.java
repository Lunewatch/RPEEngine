package net.lunewatch.rpg.statengine;

import java.util.List;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatChange;
import net.lunewatch.rpg.api.stat.StatTarget;
import net.lunewatch.rpg.api.stat.StatValue;

/** Pure numeric calculation shared by the engine and tests. */
public final class StatCalculation {
    private StatCalculation() {}

    public static StatValue calculate(NumericStat stat, List<StatChange> changes) {
        double min = calculateTarget(stat, changes, StatTarget.MIN, stat.min());
        double max = calculateTarget(stat, changes, StatTarget.MAX, stat.max());
        if (min > max) throw new IllegalArgumentException("Minimum exceeds maximum for " + stat.id());
        double value = calculateTarget(stat, changes, StatTarget.VALUE, stat.defaultValue());
        return new StatValue(Math.max(min, Math.min(max, value)), min, max);
    }

    private static double calculateTarget(NumericStat stat, List<StatChange> changes, StatTarget target, double initial) {
        double add = 0;
        double multiply = 1;
        double additiveMultiply = 1;
        for (StatChange change : changes) {
            if (!stat.id().equals(change.stat())) throw new IllegalArgumentException("Change targets another stat");
            if (change.target() != target) continue;
            switch (change.operation()) {
                case ADD -> add += change.amount();
                case MULTIPLY -> multiply *= change.amount();
                case ADDITIVE_MULTIPLY -> additiveMultiply += change.amount() - 1;
            }
            if (!Double.isFinite(add) || !Double.isFinite(multiply) || !Double.isFinite(additiveMultiply)) {
                throw new IllegalArgumentException("Non-finite modifier result for " + stat.id());
            }
        }
        double value = (initial + add) * multiply * additiveMultiply;
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite result for " + stat.id());
        return value;
    }
}
