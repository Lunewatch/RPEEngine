package net.lunewatch.rpg.api.stat;

import net.minecraft.world.entity.player.Player;

/**
 * Context for a stat tick.
 */
public record StatTickContext(
    Player player,
    int tickCount
) {}

