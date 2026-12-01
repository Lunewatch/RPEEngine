package net.lunewatch.rpg.statengine;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import net.lunewatch.rpg.Config;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.item.StatMod;
import net.lunewatch.rpg.api.stat.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;


public final class StatEngineImpl implements StatEngine {
    public static final StatEngineImpl INSTANCE = new StatEngineImpl();

    private final List<Function<StatTickContext, Boolean>> statTickFunctions = new CopyOnWriteArrayList<>();
    private final List<Function<Player, Boolean>> statResetFunctions = new CopyOnWriteArrayList<>();
    private final List<UUID> trackedPlayers = new ArrayList<>();

    private record ProviderEntry(Identifier id, int priority, StatProvider provider) {}
    private final List<ProviderEntry> statProviders = new CopyOnWriteArrayList<>();

    private record Binding<T>(Identifier stat, StatSetter<T> setter) {}
    private final Map<Identifier, List<Binding<?>>> bindings = new ConcurrentHashMap<>();
    private final Map<Identifier, StatType<?>> boundContainers = new ConcurrentHashMap<>();


    public boolean healthOverrideEnabled = false;

    private int tickInterval = 10;
    private int tickCounter = 0;

    private StatEngineImpl() {}

    // ------------------------------------------------------------------
    // Public API (StatEngine)
    // ------------------------------------------------------------------

    @Override
    public void registerTickHandler(Function<StatTickContext, Boolean> tickFunction) {
        this.statTickFunctions.add(tickFunction);
    }

    @Override
    public void registerResetHandler(Function<Player, Boolean> resetFunction) {
        this.statResetFunctions.add(resetFunction);
    }

    @Override
    public void reset(Player player) {
        for (Function<Player, Boolean> resetFunction : this.statResetFunctions) {
            resetFunction.apply(player);
        }
    }

    @Override
    public int getTickInterval() {
        return this.tickInterval;
    }

    @Override
    public void enableHealthOverride() {
        RPGEngine.LOGGER.info("Player health override enabled.");
        this.healthOverrideEnabled = true;
    }

    @Override
    public boolean isHealthOverrideEnabled() {
        return this.healthOverrideEnabled;
    }

    @Override
    public void updateOverrideHealth(Player player, float health) {
        if (!this.healthOverrideEnabled) {
            return;
        }
        player.setHealth(health);
    }


    @Override
    public synchronized void registerStatProvider(Identifier id, int priority, StatProvider provider) {
        statProviders.add(new ProviderEntry(id, priority, provider));
        statProviders.sort(Comparator.comparingInt(ProviderEntry::priority)
            .thenComparing(entry -> entry.id().toString()));
    }

    @Override
    public List<StatMod> collectMods(LivingEntity entity) {
        List<StatMod> out = new ArrayList<>();
        for (ProviderEntry entry : statProviders) {
            try {
                entry.provider().provide(entity,
                    mod -> out.add(mod.source() == null ? mod.withSource(entry.id()) : mod));
            } catch (RuntimeException e) {
                RPGEngine.LOGGER.error("Stat mod provider {} failed", entry.id(), e);
            }
        }
        return out;
    }

    @Override
    public List<StatMod> collectMods(LivingEntity entity, Identifier stat) {
        return collectMods(entity).stream().filter(mod -> mod.stat().equals(stat)).toList();
    }

    @Override
    public <T> void bindStat(StatType<T> container, Identifier stat, StatSetter<T> setter) {
        Identifier id = container.attachment().getId();
        boundContainers.put(id, container);
        bindings.computeIfAbsent(id, k -> new CopyOnWriteArrayList<>()).add(new Binding<>(stat, setter));
    }


    // ------------------------------------------------------------------
    // Internal
    // ------------------------------------------------------------------

    public void tick(MinecraftServer server) {
        if (tickCounter < tickInterval) {
            tickCounter++;
            return;
        }
        for (UUID playerUUID : this.trackedPlayers) {
            Player player = server.getPlayerList().getPlayer(playerUUID);
            if (player != null) {
                for (Function<StatTickContext, Boolean> tickFunction : this.statTickFunctions) {
                    tickFunction.apply(new StatTickContext(player, tickCounter));
                }
            } else {
                RPGEngine.LOGGER.warn("Player with UUID {} is tracked by the StatEngine but is not currently online.", playerUUID);
            }
        }
        tickCounter = 0;
    }

    public void loadAfterStart() {
        this.tickInterval = Config.STAT_ENGINE_TICK_INTERVAL.get();
        RPGEngine.LOGGER.info("StatEngine completed load");
    }

    public void attach(Player player) {
        if (this.trackedPlayers.contains(player.getUUID())) {
            RPGEngine.LOGGER.warn("Player {} is already tracked by the StatEngine, yet attach() fired!", player.getName().getString());
        }
        if (initializePlayer(player)) {
            this.trackedPlayers.add(player.getUUID());
            RPGEngine.LOGGER.info("StatEngine is tracking {}", player.getName().getString());
        } else {
            RPGEngine.LOGGER.warn("Failed to initialize player {} for StatEngine, not tracking", player.getName().getString());
        }
    }

    public void detach(Player player) {
        if (!this.trackedPlayers.contains(player.getUUID())) {
            RPGEngine.LOGGER.warn("Player {} is not tracked by the StatEngine, yet detach() fired!", player.getName().getString());
        }
        this.trackedPlayers.remove(player.getUUID());
        RPGEngine.LOGGER.info("StatEngine is no longer tracking {}", player.getName().getString());
    }

    public boolean initializePlayer(Player player) {
        for (StatType<?> statType : StatRegistry.allStatTypes()) {
            statType.get(player); // forces the attachment to be applied if not already present
        }
        return true;
    }


    @Override
    @SuppressWarnings("unchecked")
    public <T> T apply(LivingEntity entity, StatType<T> container) {
        T base = container.get(entity);
        List<Binding<?>> list = bindings.get(container.attachment().getId());
        if (list == null || list.isEmpty()) return base;

        List<StatMod> mods = collectMods(entity);
        RPGEngine.LOGGER.info("Applying {} mods to stat {} for entity {}", mods.size(), container.fullId(), entity.getName().getString());
        T result = base;
        for (Binding<?> raw : list) {
            Binding<T> binding = (Binding<T>) raw;
            double add = 0, multiply = 1, divide = 1;
            double additiveMultiply = 1, additiveDivide = 1;
            for (StatMod mod : mods) {
                if (!mod.stat().equals(binding.stat())) continue;
                switch (mod.operation()) {
                    case ADD -> add += mod.amount();
                    case MULTIPLY -> multiply *= mod.amount();
                    case ADDITIVE_MULTIPLY -> additiveMultiply += mod.amount() - 1;
                    case DIVIDE -> { if (mod.amount() != 0) divide *= mod.amount(); }
                    case ADDITIVE_DIVIDE -> additiveDivide += mod.amount() - 1;
                }
            }
            if (additiveDivide == 0) additiveDivide = 1;      // a pool of 0 would divide by zero, so ignore it
            double value = add * multiply * additiveMultiply / divide / additiveDivide;
            result = binding.setter().set(result, value);
            RPGEngine.LOGGER.info("Final value for stat {} is {}", container.fullId(), value);
        }
        return result;
    }

    @Override
    public void refresh(LivingEntity entity) {
        for (StatType<?> container : boundContainers.values()) apply(entity, container);
    }
}