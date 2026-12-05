package net.lunewatch.rpg.api.inventory;

/** What happens to an inventory when its owner dies. */
public enum DeathPolicy {
    /** Remove all contents and add them to the owner's death drops. */
    DROP,
    /** Preserve contents when a player respawns. */
    KEEP,
    /** Remove all contents without adding death drops. */
    DESTROY
}
