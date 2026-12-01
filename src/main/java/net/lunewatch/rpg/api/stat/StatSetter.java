package net.lunewatch.rpg.api.stat;

/**
 * Writes one numeric stat into a stat container value, e.g. one field of a record. Used when
 * binding a stat to the engine (see StatEngine.bindStat).
 *
 * <pre>
 * (stats, value) -> stats.withStrength((int) Math.round(value))
 * </pre>
 *
 * Must return a new value and never mutate current. Do any rounding or clamping here.
 */
@FunctionalInterface
public interface StatSetter<T> {
    T set(T current, double value);
}