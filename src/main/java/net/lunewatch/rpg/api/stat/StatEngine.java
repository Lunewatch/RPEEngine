package net.lunewatch.rpg.api.stat;

import java.util.OptionalDouble;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * Access to server-authoritative numeric stats and their client snapshots.
 * Register providers and definitions on both physical sides during initialization.
 * Entity operations must run on the appropriate logical-side game thread.
 */
public interface StatEngine {
    /**
     * Registers a provider before entities are loaded. Providers run in ascending
     * priority order, then by identifier.
     *
     * @param id unique provider identifier
     * @param priority provider ordering priority
     * @param provider source of changes for an entity
     * @throws IllegalArgumentException if the identifier is already registered
     * @throws IllegalStateException if entities have already been loaded
     */
    void registerProvider(Identifier id, int priority, StatProvider provider);

    /**
     * Registers a provider with priority zero.
     * @param id unique provider identifier
     * @param provider source of changes for an entity
     * @throws IllegalArgumentException if the identifier is already registered
     * @throws IllegalStateException if entities have already been loaded
     */
    default void registerProvider(Identifier id, StatProvider provider) {
        registerProvider(id, 0, provider);
    }

    /**
     * Returns the effective value on the logical server, recalculating dirty
     * contributions first.
     * @param entity entity whose stat is read
     * @param stat registered numeric definition
     * @return effective value clamped to the resolved bounds
     * @throws IllegalArgumentException if called on the client or the stat is unregistered
     * @throws IllegalStateException if a provider fails or calculation is recursive
     */
    double get(LivingEntity entity, NumericStat stat);

    /**
     * Returns the effective value and resolved bounds on the logical server,
     * recalculating dirty contributions first.
     * @param entity entity whose stat is read
     * @param stat registered numeric definition
     * @return effective value and provider-adjusted bounds
     * @throws IllegalArgumentException if called on the client, the stat is unregistered,
     *         or the calculated result is invalid
     * @throws IllegalStateException if a provider fails or calculation is recursive
     */
    StatValue getState(LivingEntity entity, NumericStat stat);

    /**
     * Reads the latest synchronized value on the logical client.
     * @param entity client entity whose stat is read
     * @param stat registered numeric definition
     * @return the value, or empty before synchronization or for a server-only stat
     * @throws IllegalArgumentException if called on the server or the stat is unregistered
     */
    OptionalDouble getClient(LivingEntity entity, NumericStat stat);

    /**
     * Reads the latest synchronized value and bounds on the logical client.
     * @param entity client entity whose stat is read
     * @param stat registered numeric definition
     * @return the snapshot, or empty before synchronization or for a server-only stat
     * @throws IllegalArgumentException if called on the server or the stat is unregistered
     */
    Optional<StatValue> getClientState(LivingEntity entity, NumericStat stat);

    /**
     * Marks a provider's contributions dirty for a server entity. Call this after
     * changing any state read by the provider; recalculation occurs on the next
     * server read or tick.
     * @param entity entity whose contributions changed
     * @param provider registered provider identifier
     * @throws IllegalArgumentException if called on the client or the provider is unknown
     * @throws IllegalStateException if called during calculation for this entity
     */
    void invalidateProvider(LivingEntity entity, Identifier provider);

    /**
     * Marks all provider contributions dirty for a server entity.
     * @param entity entity to recalculate
     * @throws IllegalArgumentException if called on the client
     * @throws IllegalStateException if called during calculation for this entity
     */
    void invalidate(LivingEntity entity);
}
