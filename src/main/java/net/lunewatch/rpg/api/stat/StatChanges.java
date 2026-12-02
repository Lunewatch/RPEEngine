package net.lunewatch.rpg.api.stat;

import net.minecraft.resources.Identifier;

/** Collector used by a {@link StatProvider} to emit its current contributions. */
@FunctionalInterface
public interface StatChanges {
    /**
     * Adds a change to the current provider's contribution set.
     * @param change contribution targeting a registered stat
     */
    void add(StatChange change);

    /**
     * Adds a change to a stat's value.
     * @param stat target definition
     * @param operation operation applied to the value
     * @param amount finite additive amount or multiplication factor
     */
    default void add(NumericStat stat, StatOperation operation, double amount) {
        add(new StatChange(stat, operation, amount));
    }

    /**
     * Adds a change to a stat's value by identifier.
     * @param stat target stat identifier
     * @param operation operation applied to the value
     * @param amount finite additive amount or multiplication factor
     */
    default void add(Identifier stat, StatOperation operation, double amount) {
        add(new StatChange(stat, operation, amount));
    }

    /**
     * Adds a change to a stat's value or bounds.
     * @param stat target definition
     * @param target value or bound to modify
     * @param operation operation applied to the target
     * @param amount finite additive amount or multiplication factor
     */
    default void add(NumericStat stat, StatTarget target, StatOperation operation, double amount) {
        add(new StatChange(stat, target, operation, amount));
    }

    /**
     * Adds a change to a stat's value or bounds by identifier.
     * @param stat target stat identifier
     * @param target value or bound to modify
     * @param operation operation applied to the target
     * @param amount finite additive amount or multiplication factor
     */
    default void add(Identifier stat, StatTarget target, StatOperation operation, double amount) {
        add(new StatChange(stat, target, operation, amount));
    }
}
