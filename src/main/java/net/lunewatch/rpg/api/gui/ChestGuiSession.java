package net.lunewatch.rpg.api.gui;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/**
 * One player's instance of a {@link ChestGui}.
 *
 * <p>All methods must be called on the server thread. Slots are zero-based,
 * ordered left to right and then top to bottom. Session changes do not modify
 * the definition or another player's session. Item stacks are copied, but
 * callbacks may capture consumer-owned mutable state.
 *
 * <p>Changes are synchronized by Minecraft's normal menu updates; call
 * {@link #refresh()} to send them immediately. A closed session cannot be
 * reopened. {@link #player()}, {@link #rows()}, and {@link #isOpen()} remain
 * available to an {@link ChestGui.Builder#onClose(Consumer) on-close callback}.
 */
public interface ChestGuiSession {
    /**
     * Gets this session's viewer, including after the session closes.
     *
     * @return the server-side player
     * @throws IllegalStateException if called off the server thread
     */
    ServerPlayer player();

    /**
     * Gets the number of chest rows.
     *
     * @return a value from 1 through 6
     * @throws IllegalStateException if called off the server thread
     */
    int rows();

    /**
     * Checks whether this is still the viewer's current, active menu.
     *
     * @return false if closed, replaced, disconnected, or removed
     * @throws IllegalStateException if called off the server thread
     */
    boolean isOpen();

    /**
     * Gets a copy of a displayed item. Mutating the copy does not update the GUI.
     *
     * @param slot zero-based chest slot
     * @return a copy of the item, or an empty stack for an empty slot
     * @throws IndexOutOfBoundsException if {@code slot} is outside the menu
     * @throws IllegalStateException if called off the server thread or the session is not open
     */
    ItemStack item(int slot);

    /**
     * Replaces a display item and its action. Previously queued clicks for
     * this slot are discarded, even if the same action is supplied again.
     *
     * @param slot zero-based chest slot
     * @param item item to display; copied by the session
     * @param action callback invoked for a supported click on this slot
     * @throws IndexOutOfBoundsException if {@code slot} is outside the menu
     * @throws NullPointerException if {@code item} or {@code action} is null
     * @throws IllegalStateException if called off the server thread or the session has closed
     * @see #refresh()
     */
    void set(int slot, ItemStack item, Consumer<ChestGuiClick> action);

    /**
     * Replaces a display item and action with a non-interactive decoration.
     *
     * @param slot zero-based chest slot
     * @param item item to display; copied by the session
     * @throws IndexOutOfBoundsException if {@code slot} is outside the menu
     * @throws NullPointerException if {@code item} is null
     * @throws IllegalStateException if called off the server thread or the session has closed
     * @see #refresh()
     */
    default void set(int slot, ItemStack item) {
        set(slot, item, click -> {});
    }

    /**
     * Clears a slot's item and action, invalidating any queued click on it.
     *
     * @param slot zero-based chest slot
     * @throws IndexOutOfBoundsException if {@code slot} is outside the menu
     * @throws IllegalStateException if called off the server thread or the session is not open
     * @see #refresh()
     */
    void clear(int slot);

    /**
     * Sends changed slots to the viewer immediately.
     *
     * @throws IllegalStateException if called off the server thread or the session is not open
     */
    void refresh();

    /**
     * Closes this GUI if it is still the viewer's current menu. Does nothing
     * if it has already closed or been replaced.
     *
     * @throws IllegalStateException if called off the server thread
     */
    void close();
}
