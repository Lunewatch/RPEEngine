package net.lunewatch.rpg.api.mob;

import java.util.Objects;

/**
 * A dynamic modification to a mob stat.
 * @param stat stat declared by the mob definition
 * @param operation operation applied to the stat
 * @param amount finite additive amount or multiplication factor
 */
public record MobStatChange(MobStat stat, MobStatOperation operation, double amount) {
    public MobStatChange {
        Objects.requireNonNull(stat, "stat");
        Objects.requireNonNull(operation, "operation");
        if (!Double.isFinite(amount)) throw new IllegalArgumentException("Invalid mob stat modifier: " + amount);
    }
}
