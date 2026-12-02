package net.lunewatch.rpg.statengine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatChange;
import net.lunewatch.rpg.api.stat.StatOperation;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.StatTarget;
import net.lunewatch.rpg.api.stat.StatValue;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class StatCalculationTest {
    private static NumericStat stat(String path, double value, double min, double max) {
        return new NumericStat(Identifier.fromNamespaceAndPath("calculation_test", path),
                value, min, max, NumericStat.Visibility.BOTH);
    }

    @Test
    void defaultsAndOperations() {
        NumericStat stat = stat("strength", 10, -1000, 1000);
        assertEquals(new StatValue(10, -1000, 1000), StatCalculation.calculate(stat, List.of()));
        List<StatChange> changes = List.of(
                new StatChange(stat, StatOperation.ADD, 5),
                new StatChange(stat, StatOperation.MULTIPLY, 2),
                new StatChange(stat, StatOperation.ADDITIVE_MULTIPLY, 1.2),
                new StatChange(stat, StatOperation.ADDITIVE_MULTIPLY, 1.3));
        assertEquals(45, StatCalculation.calculate(stat, changes).value(), 0.000001);
    }

    @Test
    void negativeMultipliersAndDynamicBounds() {
        NumericStat stat = stat("health", 50, 0, 100);
        List<StatChange> changes = List.of(
                new StatChange(stat, StatTarget.MIN, StatOperation.ADD, -100),
                new StatChange(stat, StatTarget.MAX, StatOperation.ADD, 50),
                new StatChange(stat, StatOperation.MULTIPLY, -2));
        assertEquals(new StatValue(-100, -100, 150), StatCalculation.calculate(stat, changes));
        assertEquals(new StatValue(150, 0, 150), StatCalculation.calculate(stat, List.of(
                new StatChange(stat, StatOperation.ADD, 200),
                new StatChange(stat, StatTarget.MAX, StatOperation.ADD, 50))));
        assertEquals(new StatValue(50, 0, 150), StatCalculation.calculate(stat, List.of(
                new StatChange(stat, StatTarget.MAX, StatOperation.ADDITIVE_MULTIPLY, 1.2),
                new StatChange(stat, StatTarget.MAX, StatOperation.ADDITIVE_MULTIPLY, 1.3))));
    }

    @Test
    void invalidRangesAndNumbersAreRejected() {
        NumericStat stat = stat("test", 0, -10, 10);
        assertThrows(IllegalArgumentException.class, () -> new StatChange(stat, StatOperation.ADD, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> StatCalculation.calculate(stat, List.of(
                new StatChange(stat, StatTarget.MIN, StatOperation.ADD, 30))));
        assertThrows(IllegalArgumentException.class, () -> StatCalculation.calculate(stat, List.of(
                new StatChange(stat, StatOperation.ADD, Double.MAX_VALUE),
                new StatChange(stat, StatOperation.MULTIPLY, 2))));
    }

    @Test
    void supportsAtLeastFiftyDefinitions() {
        StatRegistry registry = new StatRegistry("fifty_stats_test");
        List<NumericStat> stats = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            NumericStat stat = registry.register("stat_" + i, 10, -100, 100);
            stats.add(stat);
            assertEquals(15, StatCalculation.calculate(stat,
                    List.of(new StatChange(stat, StatOperation.ADD, 5))).value());
        }
        assertEquals(50, stats.stream().map(NumericStat::id).distinct().count());
        assertThrows(IllegalArgumentException.class, () -> registry.register("stat_0", 0, -1, 1));
    }
}
