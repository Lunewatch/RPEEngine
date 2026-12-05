package net.lunewatch.rpg.api.mob;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.lunewatch.rpg.api.damage.DamageCalculator;
import net.lunewatch.rpg.api.health.HealthOverride;
import net.lunewatch.rpg.mob.MobAttachments;
import net.lunewatch.rpg.mob.MobCombat;
import net.lunewatch.rpg.mob.MobData;
import net.lunewatch.rpg.mob.MobStats;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Entry points for registered RPG mobs. Entity operations must run on the
 * logical server thread. Mob definitions must be registered during common
 * initialization and remain available when saved entities are reloaded.
 *
 * <p>RPG mob health is independent of vanilla attributes. By default only
 * damage attributed to another RPG mob affects the pool; additional incoming
 * sources can be allowed through {@link HealthOverride}.
 */
public final class RpgMobs {
    private static final Map<Identifier, RpgMobType> TYPES = new ConcurrentHashMap<>();
    private static final Map<LivingEntity, Boolean> CONFIGURED = new WeakHashMap<>();

    private RpgMobs() {}

    /**
     * Registers a definition during common initialization, before entities load.
     * @param type definition with a stable unique identifier
     * @throws IllegalArgumentException if the identifier is already registered
     */
    public static void register(RpgMobType type) {
        Objects.requireNonNull(type, "type");
        if (TYPES.putIfAbsent(type.id(), type) != null) {
            throw new IllegalArgumentException("Duplicate RPG mob type " + type.id());
        }
    }

    /**
     * Finds an entity's registered RPG definition.
     * @param entity living entity to inspect
     * @return the definition, or empty if the entity is not wrapped
     * @throws IllegalStateException if saved data refers to an unknown definition or wrong entity type
     */
    public static Optional<RpgMobType> type(LivingEntity entity) {
        return entity.getExistingData(MobAttachments.MOB).map(data -> requireType(entity, data));
    }

    private static RpgMobType requireType(LivingEntity entity, MobData data) {
        RpgMobType type = TYPES.get(data.type());
        if (type == null) throw new IllegalStateException("Unknown RPG mob type " + data.type());
        if (entity.getType() != type.entityType()) {
            throw new IllegalStateException("Wrong entity type for RPG mob " + data.type());
        }
        return type;
    }

    private static MobData data(LivingEntity entity) {
        server(entity);
        MobData data = entity.getExistingData(MobAttachments.MOB)
                .orElseThrow(() -> new IllegalArgumentException("Entity is not an RPG mob"));
        requireType(entity, data);
        return data;
    }

    private static void server(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel)) {
            throw new IllegalArgumentException("RPG mobs require the logical server");
        }
    }

    /**
     * Wraps an existing matching living entity and initializes its pool to the
     * effective maximum. Loaded entities are configured immediately.
     * @param entity non-player server entity to wrap
     * @param type registered definition matching the entity's type
     * @throws IllegalArgumentException if called on the client, the entity or definition is invalid
     * @throws IllegalStateException if the entity is already wrapped or health calculation fails
     */
    public static void wrap(LivingEntity entity, RpgMobType type) {
        wrap(entity, type, Map.of());
    }

    /**
     * Wraps an entity with per-entity base stat values replacing the template's.
     * @param entity non-player server entity to wrap
     * @param type registered definition matching the entity's type
     * @param overrides0 base values by stat, each declared by the type and within bounds
     * @throws IllegalArgumentException if an override is unknown or out of bounds
     */
    public static void wrap(LivingEntity entity, RpgMobType type, Map<MobStat, Double> overrides0) {
        Objects.requireNonNull(type, "type");
        Map<Identifier, Double> overrides = checkedOverrides(type, overrides0);
        server(entity);
        Objects.requireNonNull(type, "type");
        if (entity instanceof Player) throw new IllegalArgumentException("Players cannot be RPG mobs");
        if (TYPES.get(type.id()) != type) throw new IllegalArgumentException("RPG mob type is not registered: " + type.id());
        if (entity.getType() != type.entityType()) throw new IllegalArgumentException("Entity type does not match " + type.id());
        if (entity.getExistingData(MobAttachments.MOB).isPresent()) throw new IllegalStateException("Entity is already an RPG mob");
        entity.setData(MobAttachments.MOB, new MobData(type.id(), 0, overrides));
        try {
            double max = maxHealth(entity);
            store(entity, new MobData(type.id(), max, overrides));
            if (entity.isAddedToLevel()) configure(entity);
        } catch (RuntimeException exception) {
            entity.removeData(MobAttachments.MOB);
            throw exception;
        }
    }

    /**
     * Creates, initializes, wraps, and adds an entity with command spawn reason.
     * @param level server level to spawn in
     * @param pos block position used by Minecraft's entity creation
     * @param type registered mob definition
     * @return the spawned entity, or empty if creation or level insertion fails
     */
    public static Optional<LivingEntity> spawn(ServerLevel level, BlockPos pos, RpgMobType type) {
        return spawn(level, pos, type, EntitySpawnReason.COMMAND);
    }

    /**
     * Creates, initializes, wraps, and adds an entity with a specified spawn reason.
     * @param level server level to spawn in
     * @param pos block position used by Minecraft's entity creation
     * @param type registered mob definition
     * @param reason Minecraft spawn reason passed to entity initialization
     * @return the spawned entity, or empty if creation or level insertion fails
     */
    public static Optional<LivingEntity> spawn(ServerLevel level, BlockPos pos, RpgMobType type, EntitySpawnReason reason) {
        return spawn(level, pos, type, reason, Map.of());
    }

    /**
     * Spawns with per-entity base stat values, e.g. {@code Map.of(HEALTH, 80.0)} for an elite.
     * @param level server level to spawn in
     * @param pos block position
     * @param type registered mob definition
     * @param overrides base values replacing the template's
     * @return the spawned entity, or empty if creation or level insertion fails
     */
    public static Optional<LivingEntity> spawn(ServerLevel level, BlockPos pos, RpgMobType type, Map<MobStat, Double> overrides) {
        return spawn(level, pos, type, EntitySpawnReason.COMMAND, overrides);
    }

    /**
     * Spawns with a spawn reason and per-entity base stat values.
     * @param level server level to spawn in
     * @param pos block position
     * @param type registered mob definition
     * @param reason Minecraft spawn reason
     * @param overrides base values replacing the template's
     * @return the spawned entity, or empty if creation or level insertion fails
     */
    public static Optional<LivingEntity> spawn(ServerLevel level, BlockPos pos, RpgMobType type, EntitySpawnReason reason,
                                               Map<MobStat, Double> overrides) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(overrides, "overrides");
        LivingEntity entity = type.entityType().create(level, null, pos, reason, false, false);
        if (entity == null) return Optional.empty();
        wrap(entity, type, overrides);
        if (!level.addFreshEntity(entity)) return Optional.empty();
        entity.getPassengers().forEach(level::addFreshEntityWithPassengers);
        return Optional.of(entity);
    }

    /**
     * Applies the definition's configuration once per entity instance.
     * Called automatically when an entity joins a level.
     * @param entity server entity to configure, if wrapped
     */
    public static void configure(LivingEntity entity) {
        server(entity);
        Optional<RpgMobType> type = type(entity);
        if (type.isPresent() && !CONFIGURED.containsKey(entity)) {
            type.get().configure(entity);
            CONFIGURED.put(entity, Boolean.TRUE);
            refreshNameTag(entity);
        }
    }

    /**
     * Resolves the wrapped entity's effective maximum-health stat.
     * @param entity server-side RPG mob
     * @return finite, positive maximum health
     * @throws IllegalStateException if the effective maximum is not positive
     */
    public static double maxHealth(LivingEntity entity) {
        MobData data = data(entity);
        RpgMobType type = requireType(entity, data);
        double max = MobStats.get(entity, type, data, type.maxHealth());
        if (!Double.isFinite(max) || max <= 0) throw new IllegalStateException("Invalid maximum health for " + data.type() + ": " + max);
        return max;
    }

    /**
     * Resolves a stat declared by the mob type, evaluating its current modifiers.
     * Values are not cached or affected by player stat providers.
     * @param entity server-side RPG mob
     * @param stat mob-specific definition
     * @return effective value clamped to the definition's bounds
     * @throws IllegalArgumentException if the mob does not declare the stat
     */
    public static double stat(LivingEntity entity, MobStat stat) {
        MobData data = data(entity);
        return MobStats.get(entity, requireType(entity, data), data, stat);
    }

    /**
     * Reads current health and clamps it if the effective maximum decreased.
     * A living entity restored by vanilla death protection is given up to one
     * point of custom health on the next read.
     * @param entity server-side RPG mob
     * @return current custom health
     */
    public static double health(LivingEntity entity) {
        MobData data = data(entity);
        double max = maxHealth(entity);
        double health = Math.min(data.health(), max);
        // Vanilla death protection can restore the lifecycle health after a lethal hit.
        if (health == 0 && entity.isAlive()) health = Math.min(1, max);
        if (health != data.health()) store(entity, data.withHealth(health));
        return health;
    }

    /**
     * Heals a living RPG mob up to its effective maximum.
     * @param entity server-side RPG mob
     * @param amount finite, nonnegative amount
     * @throws IllegalArgumentException if the amount is invalid
     */
    public static void heal(LivingEntity entity, double amount) {
        if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid healing: " + amount);
        MobData data = data(entity);
        double health = health(entity);
        if (health <= 0 || !entity.isAlive()) return;
        double max = maxHealth(entity);
        store(entity, data.withHealth(health + Math.min(amount, max - health)));
    }

    /**
     * Attacks with the mob's effective attack stat and registered damage provider.
     * @param attacker server-side RPG mob
     * @param target living entity in the same level
     */
    public static void attack(LivingEntity attacker, LivingEntity target) {
        attack(attacker, target, attacker.damageSources().mobAttack(attacker));
    }

    /**
     * Attacks with a custom source. An overridden server player is routed to
     * {@link #attackPlayer}; other targets go through Minecraft damage handling.
     * @param attacker server-side RPG mob
     * @param target living entity in the same level
     * @param source damage source whose causing entity is the attacker
     */
    public static void attack(LivingEntity attacker, LivingEntity target, DamageSource source) {
        data(attacker);
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(source, "source");
        if (source.getEntity() != attacker) throw new IllegalArgumentException("Damage source must belong to attacker");
        if (target.level() != attacker.level()) throw new IllegalArgumentException("Entities must be in the same level");
        if (target instanceof ServerPlayer player && HealthOverride.isEnabled()) {
            attackPlayer(attacker, player, source);
            return;
        }
        target.hurtServer((ServerLevel) attacker.level(), source, 1.0F);
    }

    /**
     * Attacks a server player with the mob's effective attack stat and damage
     * provider. With the health override enabled, this bypasses incoming-damage
     * events and vanilla cooldowns; callers own range and attack timing.
     * @param attacker server-side RPG mob
     * @param player target in the same level
     * @return whether damage was delivered, or vanilla's damage result if the override is disabled
     */
    public static boolean attackPlayer(LivingEntity attacker, ServerPlayer player) {
        return attackPlayer(attacker, player, attacker.damageSources().mobAttack(attacker));
    }

    /**
     * Attacks a player using a source attributed to this RPG mob.
     * With the health override enabled, checks target invulnerability, then
     * delivers provider-calculated damage directly to the player handler.
     * @param attacker server-side RPG mob
     * @param player target in the same level
     * @param source damage source whose causing entity is the attacker
     * @return whether damage was delivered, or vanilla's damage result if the override is disabled
     * @throws IllegalArgumentException if the source or levels do not match
     */
    public static boolean attackPlayer(LivingEntity attacker, ServerPlayer player, DamageSource source) {
        MobData mobData = data(attacker);
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(source, "source");
        if (source.getEntity() != attacker) throw new IllegalArgumentException("Damage source must belong to attacker");
        if (player.level() != attacker.level()) throw new IllegalArgumentException("Entities must be in the same level");
        ServerLevel level = (ServerLevel) attacker.level();
        if (!attacker.isAlive() || !player.isAlive() || player.isInvulnerableTo(level, source)
                || player.getAbilities().invulnerable && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (!HealthOverride.isEnabled()) return player.hurtServer(level, source, 1.0F);
        double damage = MobCombat.outgoingDamage(attacker, player);
        return HealthOverride.applyDamage(player, source, damage);
    }

    /**
     * Subtracts custom health and sets vanilla lifecycle health to zero when
     * lethal. Used by the incoming damage integration; direct callers are
     * responsible for the rest of the death and damage pipeline.
     * @param entity server-side RPG mob
     * @param amount finite, nonnegative damage
     */
    public static void damagePool(LivingEntity entity, double amount) {
        if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid damage: " + amount);
        MobData data = data(entity);
        double remaining = Math.max(0, health(entity) - amount);
        store(entity, data.withHealth(remaining));
        if (remaining == 0) entity.setHealth(0);
    }

    /**
     * Sets one entity's base value for a stat, then refreshes its name tag.
     * @param entity server-side RPG mob
     * @param stat stat declared by the mob type
     * @param value finite value within the stat's bounds
     */
    public static void setBaseStat(LivingEntity entity, MobStat stat, double value) {
        MobData data = data(entity);
        Map<Identifier, Double> merged = new java.util.HashMap<>(data.stats());
        merged.putAll(checkedOverrides(requireType(entity, data), Map.of(stat, value)));
        store(entity, data.withStats(merged));
    }

    /**
     * Rebuilds the entity's name tag from its type's {@link MobNameTag}, if any.
     * Called automatically on health changes; call it after changing inputs of a custom tag.
     * @param entity server-side RPG mob
     */
    public static void refreshNameTag(LivingEntity entity) {
        MobData data = data(entity);
        RpgMobType type = requireType(entity, data);
        if (type.nameTag() == null) return;
        double max = maxHealth(entity);
        entity.setCustomName(type.nameTag().build(entity, Math.min(data.health(), max), max));
        entity.setCustomNameVisible(true);
    }

    private static void store(LivingEntity entity, MobData data) {
        entity.setData(MobAttachments.MOB, data);
        if (CONFIGURED.containsKey(entity) || !entity.isAddedToLevel()) refreshNameTag(entity);
    }

    private static Map<Identifier, Double> checkedOverrides(RpgMobType type, Map<MobStat, Double> overrides) {
        Objects.requireNonNull(type, "type");
        Map<Identifier, Double> result = new java.util.HashMap<>();
        overrides.forEach((stat, value) -> {
            if (!type.baseStats().containsKey(stat)) throw new IllegalArgumentException("Unknown mob stat " + stat.id() + " for " + type.id());
            if (value == null || !Double.isFinite(value) || value < stat.min() || value > stat.max()) {
                throw new IllegalArgumentException("Invalid base value for " + stat.id());
            }
            result.put(stat.id(), value);
        });
        return result;
    }
}

