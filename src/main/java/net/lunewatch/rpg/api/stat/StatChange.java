package net.lunewatch.rpg.api.stat;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A provider contribution. The amount is a factor for multiplication operations.
 * @param stat identifier of the numeric stat
 * @param target value or bound to modify
 * @param operation operation applied to the target
 * @param amount finite additive amount or multiplication factor
 */
public record StatChange(Identifier stat, StatTarget target, StatOperation operation, double amount) {
    /**
     * Validates a provider contribution.
     * @param stat identifier of the numeric stat
     * @param target value or bound to modify
     * @param operation operation applied to the target
     * @param amount finite additive amount or multiplication factor
     * @throws IllegalArgumentException if the amount is not finite
     * @throws NullPointerException if the stat, target, or operation is null
     */
    public StatChange {
        Objects.requireNonNull(stat, "stat");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(operation, "operation");
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("Non-finite modifier for stat " + stat);
        }
    }

    /**
     * Creates a value contribution using a definition.
     * @param stat target stat
     * @param operation operation applied to the value
     * @param amount finite additive amount or multiplication factor
     */
    public StatChange(NumericStat stat, StatOperation operation, double amount) {
        this(stat.id(), StatTarget.VALUE, operation, amount);
    }

    /**
     * Creates a value contribution using an identifier.
     * @param stat target stat identifier
     * @param operation operation applied to the value
     * @param amount finite additive amount or multiplication factor
     */
    public StatChange(Identifier stat, StatOperation operation, double amount) {
        this(stat, StatTarget.VALUE, operation, amount);
    }

    /**
     * Creates a contribution to a stat's value or bounds.
     * @param stat target stat
     * @param target value or bound to modify
     * @param operation operation applied to the target
     * @param amount finite additive amount or multiplication factor
     */
    public StatChange(NumericStat stat, StatTarget target, StatOperation operation, double amount) {
        this(stat.id(), target, operation, amount);
    }
}
