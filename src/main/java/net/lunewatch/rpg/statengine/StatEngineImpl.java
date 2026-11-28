package net.lunewatch.rpg.statengine;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import net.lunewatch.rpg.Config;
import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.StatEngine;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.StatTickContext;
import net.lunewatch.rpg.api.stat.StatType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;


public final class StatEngineImpl implements StatEngine {
    public static final StatEngineImpl INSTANCE = new StatEngineImpl();

    private final List<Function<StatTickContext, Boolean>> statTickFunctions = new CopyOnWriteArrayList<>();
    private final List<Function<Player, Boolean>> statResetFunctions = new CopyOnWriteArrayList<>();
    private final List<UUID> trackedPlayers = new ArrayList<>();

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
}