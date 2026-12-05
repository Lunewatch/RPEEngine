package net.lunewatch.rpg.api.inventory;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * Identifies a vanilla chest screen or a registered custom screen.
 *
 * @param id custom screen identifier, or {@code null} for the chest screen
 */
public record ScreenKind(Identifier id) {
    /** Uses Minecraft's chest screen. */
    public static final ScreenKind CHEST = new ScreenKind(null);

    /**
     * Selects a custom screen registered on the physical client.
     * @param id identifier registered with the client screen registry
     * @return the custom screen kind
     * @throws NullPointerException if {@code id} is null
     */
    public static ScreenKind custom(Identifier id) {
        return new ScreenKind(Objects.requireNonNull(id, "id"));
    }

    /** @return whether this kind selects the vanilla chest screen */
    public boolean isChest() {
        return id == null;
    }
}
