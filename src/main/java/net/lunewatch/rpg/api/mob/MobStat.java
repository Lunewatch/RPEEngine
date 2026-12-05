package net.lunewatch.rpg.api.mob;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A numeric definition used only by RPG mobs. Mob stats do not require
 * registration in the player stat engine and are not synchronized to clients.
 *
 * @param id unique stat identifier within a mob definition
 * @param defaultValue finite default value within the bounds
 * @param min finite minimum
 * @param max finite maximum
 */
public record MobStat(Identifier id, double defaultValue, double min, double max) {
    public MobStat {
        Objects.requireNonNull(id, "id");
        if (!Double.isFinite(defaultValue) || !Double.isFinite(min) || !Double.isFinite(max)
                || min > max || defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("Invalid mob stat definition " + id);
        }
    }

    /**
     * Shorthand for {@link RpgMobs#stat}.
     * @param mob server-side RPG mob declaring this stat
     * @return the effective value
     */
    public double of(net.minecraft.world.entity.LivingEntity mob) {
        return RpgMobs.stat(mob, this);
    }
}
