package net.lunewatch.rpg.api.gui;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;

/**
 * A server-authoritative click on a chest GUI slot.
 *
 * <p>The meaning of {@code button} depends on {@code input}. For
 * {@link ContainerInput#PICKUP}, 0 is left-click and 1 is right-click.
 * Other inputs include shift-click, hotbar swapping, dropping, and
 * double-clicking; consumers should explicitly filter inputs when needed.
 * Quick-craft dragging does not invoke actions.
 *
 * <p>Actions run on the server thread after packet processing. They may update
 * the session, call consumer functions, close it, or open another menu.
 *
 * @param gui the session that received the click
 * @param player the server-side viewer
 * @param slot zero-based chest slot, left to right and then top to bottom
 * @param input Minecraft's input type
 * @param button raw button number associated with the input
 */
public record ChestGuiClick(ChestGuiSession gui, ServerPlayer player, int slot,
                            ContainerInput input, int button) {
}
