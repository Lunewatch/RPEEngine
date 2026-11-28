package net.lunewatch.rpg.statengine;

import net.lunewatch.rpg.RPGEngine;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.player.Player;


import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Function;

public class StatEngine {
    public ArrayList<UUID> trackedPlayers = new ArrayList<>();
    public ArrayList<Function<Player, Boolean>> statTickFunctions = new ArrayList<>();
    public ArrayList<Function<Player, Boolean>> statResetFunctions = new ArrayList<>();

    public StatEngine() {}


    public void tick(MinecraftServer server) {
        for (UUID playerUUID : this.trackedPlayers) {
            Player player = server.getPlayerList().getPlayer(playerUUID);
            if (player != null) {
                for (Function<Player, Boolean> tickFunction : this.statTickFunctions) {
                    tickFunction.apply(player);
                }
            } else {
                RPGEngine.LOGGER.warn("Player with UUID {} is tracked by the StatEngine but is not currently online.", playerUUID);
            }
        }
    }


    /**
     * Registers a tick handler with the StatEngine. This should be called during mod initialization, on the common side.
     *
     * If no stat handler is registered, the stat engine will not affect the stat
     * @param tickFunction The tick function to register
     */
    public void registerTickHandler(Function<Player, Boolean> tickFunction) {
        this.statTickFunctions.add(tickFunction);
    }

    /**
     * Registers a reset handler with the StatEngine. This should be called during mod initialization, on the common side.
     *
     * If no reset handler is registered, the stat engine will not be able to reset the stat
     * @param resetFunction The reset function to register
     */
    public void registerResetHandler(Function<Player, Boolean> resetFunction) {
        this.statResetFunctions.add(resetFunction);
    }


    /**
     * Resets the stats for a player.
     * @param player The player to reset the stats for
     */
    public void reset(Player player) {
        for (Function<Player, Boolean> resetFunction : this.statResetFunctions) {
            resetFunction.apply(player);
        }
    }

    public void attach(Player player) {
        if (this.trackedPlayers.contains(player.getUUID())) {
            RPGEngine.LOGGER.warn("Player {} is already tracked by the StatEngine! yet attach() fired.", player.getName().getString());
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
            RPGEngine.LOGGER.warn("Player {} is not tracked by the StatEngine! yet detach() fired.", player.getName().getString());
        }

        this.trackedPlayers.remove(player.getUUID());
        RPGEngine.LOGGER.info("StatEngine is no longer tracking {}", player.getName().getString());
    }


    public boolean initializePlayer(Player player) {
        EntityAttachments attachments = player.getAttachments();
        for (StatType<?> stat_type : StatRegistry.allStatTypes()) {
            stat_type.get(player); // this forces the attachment to be applied to the player if not already present
        }
        return true;
    }
}
