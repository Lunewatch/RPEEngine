package net.lunewatch.rpg.statengine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Optional;
import java.util.Set;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.event.StatChangeEvent;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatChange;
import net.lunewatch.rpg.api.stat.StatEngine;
import net.lunewatch.rpg.api.stat.StatProvider;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.StatValue;
import net.lunewatch.rpg.registry.ModAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;

public final class StatEngineImpl implements StatEngine {
    public static final StatEngineImpl INSTANCE = new StatEngineImpl();

    private record ProviderEntry(Identifier id, int priority, StatProvider provider) {}

    private static final class EntityState {
        private final Map<Identifier, List<StatChange>> contributions = new HashMap<>();
        private final Set<Identifier> dirty = new HashSet<>();
        private Map<Identifier, StatValue> values = Map.of();
        private boolean initialized;
        private boolean calculating;
    }

    private final List<ProviderEntry> providers = new ArrayList<>();
    private final Map<LivingEntity, EntityState> states = new IdentityHashMap<>();

    private StatEngineImpl() {}

    @Override
    public synchronized void registerProvider(Identifier id, int priority, StatProvider provider) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(provider, "provider");
        if (providers.stream().anyMatch(entry -> entry.id().equals(id))) {
            throw new IllegalArgumentException("Duplicate stat provider " + id);
        }
        if (!states.isEmpty()) {
            throw new IllegalStateException("Stat providers must be registered before entities are loaded");
        }
        providers.add(new ProviderEntry(id, priority, provider));
        providers.sort(Comparator.comparingInt(ProviderEntry::priority).thenComparing(entry -> entry.id().toString()));
    }

    @Override
    public double get(LivingEntity entity, NumericStat stat) {
        return getState(entity, stat).value();
    }

    @Override
    public StatValue getState(LivingEntity entity, NumericStat stat) {
        requireServer(entity);
        requireRegistered(stat);
        EntityState state = state(entity);
        calculate(entity, state);
        return state.values.get(stat.id());
    }

    @Override
    public OptionalDouble getClient(LivingEntity entity, NumericStat stat) {
        Optional<StatValue> state = getClientState(entity, stat);
        return state.isPresent() ? OptionalDouble.of(state.get().value()) : OptionalDouble.empty();
    }

    @Override
    public Optional<StatValue> getClientState(LivingEntity entity, NumericStat stat) {
        if (!entity.level().isClientSide()) throw new IllegalArgumentException("getClient requires a client entity");
        requireRegistered(stat);
        if (stat.visibility() == NumericStat.Visibility.SERVER_ONLY) return Optional.empty();
        StatSnapshot snapshot = entity.getExistingData(ModAttachments.SNAPSHOT).orElse(null);
        if (snapshot == null) return Optional.empty();
        return Optional.ofNullable(snapshot.values().get(stat.id()));
    }

    @Override
    public void invalidateProvider(LivingEntity entity, Identifier provider) {
        requireServer(entity);
        if (providers.stream().noneMatch(entry -> entry.id().equals(provider))) {
            throw new IllegalArgumentException("Unknown stat provider " + provider);
        }
        EntityState state = state(entity);
        if (state.calculating) throw new IllegalStateException("Cannot invalidate during stat calculation");
        state.dirty.add(provider);
    }

    @Override
    public void invalidate(LivingEntity entity) {
        requireServer(entity);
        EntityState state = state(entity);
        if (state.calculating) throw new IllegalStateException("Cannot invalidate during stat calculation");
        providers.forEach(entry -> state.dirty.add(entry.id()));
    }

    public void attach(LivingEntity entity) {
        if (!entity.level().isClientSide()) state(entity);
    }

    public void detach(LivingEntity entity) {
        states.remove(entity);
    }

    public void stop() {
        states.clear();
    }

    public void flush(MinecraftServer server) {
        for (var entry : new ArrayList<>(states.entrySet())) {
            LivingEntity entity = entry.getKey();
            EntityState state = entry.getValue();
            if (entity.level().getServer() != server) continue;
            if (entity.isRemoved() || !entity.isAddedToLevel()) {
                states.remove(entity);
                continue;
            }
            if (!state.initialized || !state.dirty.isEmpty() || state.values.size() != StatRegistry.all().size()) {
                try {
                    calculate(entity, state);
                } catch (RuntimeException e) {
                    RPGEngine.LOGGER.error("Failed to refresh stats for entity {}", entity.getUUID(), e);
                }
            }
        }
    }

    private EntityState state(LivingEntity entity) {
        return states.computeIfAbsent(entity, ignored -> {
            EntityState created = new EntityState();
            providers.forEach(entry -> created.dirty.add(entry.id()));
            return created;
        });
    }

    private void calculate(LivingEntity entity, EntityState state) {
        if (state.calculating) throw new IllegalStateException("Recursive stat calculation for " + entity.getUUID());
        if (state.initialized && state.dirty.isEmpty() && state.values.size() == StatRegistry.all().size()) return;
        state.calculating = true;
        Map<Identifier, StatValue> old = state.values;
        boolean wasInitialized = state.initialized;
        try {
            List<NumericStat> definitions = StatRegistry.all();
            Map<Identifier, List<StatChange>> next = new HashMap<>(state.contributions);
            Set<Identifier> affected = new HashSet<>();
            if (!state.initialized || state.values.size() != definitions.size()) {
                definitions.forEach(stat -> affected.add(stat.id()));
            }
            for (ProviderEntry entry : providers) {
                if (!state.dirty.contains(entry.id())) continue;
                next.getOrDefault(entry.id(), List.of()).forEach(change -> affected.add(change.stat()));
                List<StatChange> changes = new ArrayList<>();
                try {
                    entry.provider().provide(entity, change -> {
                        Objects.requireNonNull(change, "provider change");
                        if (StatRegistry.find(change.stat()).isEmpty()) {
                            throw new IllegalArgumentException("Unknown stat " + change.stat());
                        }
                        changes.add(change);
                        affected.add(change.stat());
                    });
                } catch (RuntimeException e) {
                    throw new IllegalStateException("Stat provider " + entry.id() + " failed for " + entity.getUUID(), e);
                }
                next.put(entry.id(), List.copyOf(changes));
            }
            Map<Identifier, List<StatChange>> byStat = new HashMap<>();
            for (ProviderEntry provider : providers) {
                for (StatChange change : next.getOrDefault(provider.id(), List.of())) {
                    if (affected.contains(change.stat())) {
                        byStat.computeIfAbsent(change.stat(), ignored -> new ArrayList<>()).add(change);
                    }
                }
            }
            Map<Identifier, StatValue> values = new HashMap<>(old);
            for (NumericStat stat : definitions) {
                if (affected.contains(stat.id())) {
                    values.put(stat.id(), StatCalculation.calculate(stat, byStat.getOrDefault(stat.id(), List.of())));
                }
            }
            state.contributions.clear();
            state.contributions.putAll(next);
            state.values = Map.copyOf(values);
            state.initialized = true;
            state.dirty.clear();
            Map<Identifier, StatValue> synced = new HashMap<>();
            for (NumericStat stat : definitions) {
                if (stat.visibility() == NumericStat.Visibility.BOTH) synced.put(stat.id(), values.get(stat.id()));
            }
            StatSnapshot snapshot = new StatSnapshot(synced);
            if (!entity.getExistingData(ModAttachments.SNAPSHOT).map(snapshot::equals).orElse(false)) {
                entity.setData(ModAttachments.SNAPSHOT, snapshot);
            }
        } finally {
            state.calculating = false;
        }
        if (wasInitialized) {
            for (NumericStat stat : StatRegistry.all()) {
                StatValue previous = old.get(stat.id());
                StatValue current = state.values.get(stat.id());
                if (previous != null && !previous.equals(current)) {
                    NeoForge.EVENT_BUS.post(new StatChangeEvent(entity, stat, previous, current));
                }
            }
        }
    }

    private static void requireServer(LivingEntity entity) {
        if (entity.level().isClientSide()) throw new IllegalArgumentException("Stat operation requires a server entity");
    }

    private static void requireRegistered(NumericStat stat) {
        if (!StatRegistry.find(stat.id()).filter(stat::equals).isPresent()) {
            throw new IllegalArgumentException("Unregistered stat " + stat.id());
        }
    }
}
