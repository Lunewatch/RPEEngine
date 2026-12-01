package net.lunewatch.rpg.api.event;

import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatValue;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

/**
 * Posted on the server after an initialized effective value or its bounds change.
 * The initial calculation and calculations with no change do not post this event.
 */
public final class StatChangeEvent extends Event {
    private final LivingEntity entity;
    private final NumericStat stat;
    private final StatValue oldState;
    private final StatValue newState;

    /**
     * Creates a notification for a committed effective-state change.
     * @param entity entity whose stat changed
     * @param stat changed definition
     * @param oldState previously calculated value and bounds
     * @param newState newly calculated value and bounds
     */
    public StatChangeEvent(LivingEntity entity, NumericStat stat, StatValue oldState, StatValue newState) {
        this.entity = entity;
        this.stat = stat;
        this.oldState = oldState;
        this.newState = newState;
    }

    /** @return the entity whose stat changed */
    public LivingEntity getEntity() { return entity; }
    /** @return the changed stat definition */
    public NumericStat getStat() { return stat; }
    /** @return the previous effective value and bounds */
    public StatValue getOldState() { return oldState; }
    /** @return the new effective value and bounds */
    public StatValue getNewState() { return newState; }
    /** @return the previous effective value */
    public double getOldValue() { return oldState.value(); }
    /** @return the new effective value */
    public double getNewValue() { return newState.value(); }
}
