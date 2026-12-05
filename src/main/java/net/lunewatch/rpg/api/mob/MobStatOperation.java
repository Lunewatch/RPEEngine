package net.lunewatch.rpg.api.mob;

/** Operations applied to a mob stat's base value. Multiplication amounts are factors. */
public enum MobStatOperation {
    /** Adds the amount to the base before multiplication. */
    ADD,
    /** Multiplies by the amount; factors multiply together. */
    MULTIPLY,
    /** Adds the factor's excess over one to the combined additive multiplier. */
    ADDITIVE_MULTIPLY
}
