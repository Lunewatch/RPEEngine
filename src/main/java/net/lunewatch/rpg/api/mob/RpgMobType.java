package net.lunewatch.rpg.api.mob;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * A reusable configuration for wrapping a vanilla or modded living entity.
 * Register it with {@link RpgMobs#register} during common initialization.
 * Its stable identifier, current custom health and per-entity base stat
 * overrides are saved with each entity in an attachment; stat values are
 * resolved by the independent mob stat handler. See the package overview for
 * the full setup checklist.
 *
 * <p>Entity configuration callbacks run on the server when a wrapped entity
 * joins a level or an already-loaded entity is wrapped. They may run again
 * after an entity is reloaded and should not rely on one-time global state.
 */
public final class RpgMobType {
    private final Identifier id;
    private final EntityType<? extends LivingEntity> entityType;
    private final MobStat maxHealth;
    private final MobStat attackDamage;
    private final Map<MobStat, Double> baseStats;
    private final MobStatProvider stats;
    private final MobNameTag nameTag;
    private final boolean replaceGoals;
    private final Consumer<Mob> goals;
    private final Consumer<LivingEntity> setup;

    private RpgMobType(Builder builder) {
        id = builder.id;
        entityType = builder.entityType;
        maxHealth = builder.maxHealth;
        attackDamage = builder.attackDamage;
        baseStats = Map.copyOf(builder.baseStats);
        stats = builder.stats;
        nameTag = builder.nameTag;
        replaceGoals = builder.replaceGoals;
        goals = builder.goals;
        setup = builder.setup;
    }

    /**
     * Starts a definition for a particular entity type.
     * @param id stable, unique identifier saved with each wrapped entity
     * @param entityType vanilla or modded living entity type to wrap
     * @param maxHealth mob stat whose effective value is maximum health
     * @param attackDamage mob stat used as base damage for RPG attacks
     * @return a new builder
     * @throws IllegalArgumentException if the two stats have conflicting definitions
     */
    public static Builder builder(Identifier id, EntityType<? extends LivingEntity> entityType,
                                  MobStat maxHealth, MobStat attackDamage) {
        return new Builder(id, entityType, maxHealth, attackDamage);
    }

    /**
     * Gets the persistent identifier.
     * @return identifier for this definition
     */
    public Identifier id() { return id; }
    /**
     * Gets the accepted entity type.
     * @return the entity type for this definition
     */
    public EntityType<? extends LivingEntity> entityType() { return entityType; }
    /**
     * Gets the maximum-health stat.
     * @return maximum-health mob stat
     */
    public MobStat maxHealth() { return maxHealth; }
    /**
     * Gets the attack stat.
     * @return base attack-damage mob stat
     */
    public MobStat attackDamage() { return attackDamage; }

    /**
     * Emits this definition's dynamic stat contributions.
     * @param entity entity whose contributions are requested
     * @param changes collector for contributions
     */
    public void provideStats(LivingEntity entity, Consumer<MobStatChange> changes) {
        stats.provide(entity, changes);
    }

    /**
     * Gets the name tag builder.
     * @return tag builder, or null if the entity keeps its own name
     */
    public MobNameTag nameTag() { return nameTag; }

    /**
     * Gets immutable mob-only base values, including health and attack.
     * @return declared stat definitions and their base values
     */
    public Map<MobStat, Double> baseStats() { return baseStats; }

    /**
     * Applies the configured goals, and setup callback.
     * Normally invoked by {@link RpgMobs}, not by consumers directly.
     * @param entity entity to configure
     * @throws IllegalStateException if goals were configured for a non-mob entity
     */
    public void configure(LivingEntity entity) {
        if (replaceGoals || goals != null) {
            if (!(entity instanceof Mob mob)) {
                throw new IllegalStateException("AI goals require a Mob: " + id);
            }
            if (replaceGoals) {
                mob.goalSelector.removeAllGoals(goal -> true);
                mob.targetSelector.removeAllGoals(goal -> true);
            }
            if (goals != null) goals.accept(mob);
        }
        setup.accept(entity);
    }

    /** Builds a definition for registration during common initialization. */
    public static final class Builder {
        private final Identifier id;
        private final EntityType<? extends LivingEntity> entityType;
        private final MobStat maxHealth;
        private final MobStat attackDamage;
        private final Map<MobStat, Double> baseStats = new LinkedHashMap<>();
        private MobStatProvider stats = (entity, changes) -> {};
        private MobNameTag nameTag;
        private boolean replaceGoals;
        private Consumer<Mob> goals;
        private Consumer<LivingEntity> setup = entity -> {};

        private Builder(Identifier id, EntityType<? extends LivingEntity> entityType,
                        MobStat maxHealth, MobStat attackDamage) {
            this.id = Objects.requireNonNull(id, "id");
            this.entityType = Objects.requireNonNull(entityType, "entityType");
            this.maxHealth = Objects.requireNonNull(maxHealth, "maxHealth");
            this.attackDamage = Objects.requireNonNull(attackDamage, "attackDamage");
            declare(maxHealth);
            declare(attackDamage);
        }

        private void declare(MobStat stat) {
            Objects.requireNonNull(stat, "stat");
            for (MobStat existing : baseStats.keySet()) {
                if (existing.id().equals(stat.id()) && !existing.equals(stat)) {
                    throw new IllegalArgumentException("Conflicting mob stat " + stat.id());
                }
            }
            baseStats.putIfAbsent(stat, stat.defaultValue());
        }

        /**
         * Declares a mob stat and sets its base value before dynamic modifiers.
         * Calling again for the same stat replaces its base value.
         * @param stat mob-specific stat to configure
         * @param value finite starting value within the stat's initial bounds
         * @return this builder
         * @throws IllegalArgumentException if the value is invalid or an identifier conflicts
         */
        public Builder baseStat(MobStat stat, double value) {
            Objects.requireNonNull(stat, "stat");
            if (!Double.isFinite(value) || value < stat.min() || value > stat.max()) {
                throw new IllegalArgumentException("Invalid base value for " + stat.id());
            }
            declare(stat);
            baseStats.put(stat, value);
            return this;
        }

        /**
         * Sets the dynamic stat provider for this definition, replacing any previous one.
         * It is evaluated on every read, so input changes need no invalidation.
         * @param stats server-side, side-effect-free provider
         * @return this builder
         */
        public Builder stats(MobStatProvider stats) {
            this.stats = Objects.requireNonNull(stats, "stats");
            return this;
        }

        /**
         * Sets a static, always-visible name tag.
         * @param name Minecraft component, including any desired styling
         * @return this builder
         */
        public Builder name(Component name) {
            Objects.requireNonNull(name, "name");
            this.nameTag = (entity, health, max) -> name;
            return this;
        }

        /**
         * Sets a dynamic, always-visible name tag (for example a health bar),
         * refreshed whenever custom health changes.
         * @param nameTag tag builder, see {@link MobNameTag#healthBar}
         * @return this builder
         */
        public Builder nameTag(MobNameTag nameTag) {
            this.nameTag = Objects.requireNonNull(nameTag, "nameTag");
            return this;
        }

        /**
         * Configures mob goal and target selectors. This does not clear
         * brain-based or hard-coded AI; use {@link #setup} for custom handling.
         * @param replace whether to clear both selectors before invoking the callback
         * @param goals callback that installs goals on the server
         * @return this builder
         */
        public Builder goals(boolean replace, Consumer<Mob> goals) {
            this.replaceGoals = replace;
            this.goals = Objects.requireNonNull(goals, "goals");
            return this;
        }

        /**
         * Sets a callback invoked after goal configuration on each entity load.
         * Use it to configure custom entities or brain-based AI.
         * @param setup server-side entity setup callback
         * @return this builder
         */
        public Builder setup(Consumer<LivingEntity> setup) {
            this.setup = Objects.requireNonNull(setup, "setup");
            return this;
        }

        /**
         * Builds the definition.
         * @return immutable definition to register before spawning
         */
        public RpgMobType build() { return new RpgMobType(this); }
    }
}

