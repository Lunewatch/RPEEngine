package net.lunewatch.rpg.api.event;

import net.lunewatch.rpg.api.stat.StatType;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fires when a stat is changed.
 */
public abstract class StatChangeEvent extends Event {
    private final Entity holder;
    private final StatType<?> stat;

    protected StatChangeEvent(Entity holder, StatType<?> stat) {
        this.holder = holder;
        this.stat = stat;
    }

    public Entity getHolder() { return holder; }
    public StatType<?> getStat() { return stat; }

    /**
     * Fires before a stat change is applied, if cancelled the change will not be applied.
     * The value can be modified by calling setNewValue() to change the value that will be applied.
     */
    public static class Pre extends StatChangeEvent implements ICancellableEvent {
        private final Object oldValue;
        private Object newValue;

        public Pre(Entity holder, StatType<?> stat, Object oldValue, Object newValue) {
            super(holder, stat);
            this.oldValue = oldValue;
            this.newValue = newValue;
        }

        public Object getOldValue() { return oldValue; }
        public Object getNewValue() { return newValue; }
        public void setNewValue(Object newValue) { this.newValue = newValue; }
    }

    /**
     * Fires after a stat change is applied, the change has already been applied at this point.
     */
    public static class Post extends StatChangeEvent {
        private final Object oldValue;
        private final Object newValue;

        public Post(Entity holder, StatType<?> stat, Object oldValue, Object newValue) {
            super(holder, stat);
            this.oldValue = oldValue;
            this.newValue = newValue;
        }

        public Object getOldValue() { return oldValue; }
        public Object getNewValue() { return newValue; }
    }
}