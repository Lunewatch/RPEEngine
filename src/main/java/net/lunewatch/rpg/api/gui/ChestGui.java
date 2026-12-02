package net.lunewatch.rpg.api.gui;

import net.lunewatch.rpg.gui.ChestGuiMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A reusable definition for a server-authoritative, chest-style menu.
 *
 * <p>Menus use the vanilla chest screen; consumers do not need to register a
 * screen, menu type, or network packet. Each opening creates an independent
 * {@link ChestGuiSession}. Displayed items, the player inventory, and the
 * cursor are read-only while the menu is open: this is a menu API, not an
 * item storage or trading inventory.
 *
 * <p>For example, a consumer mod can create a menu once and open it from a
 * server-side command or another action:
 *
 * <pre>{@code
 * private static final ChestGui MENU =
 *         ChestGui.builder(Component.literal("Travel"), 3)
 *                 .fill(new ItemStack(Items.GRAY_STAINED_GLASS_PANE))
 *                 .slot(13, new ItemStack(Items.COMPASS), click -> {
 *                     if (click.input() == ContainerInput.PICKUP && click.button() == 0) {
 *                         click.gui().close();
 *                         travelToSpawn(click.player()); // Consumer-defined function
 *                     }
 *                 })
 *                 .slot(22, new ItemStack(Items.BARRIER), click -> click.gui().close())
 *                 .build();
 *
 * // On the server thread, with a ServerPlayer:
 * MENU.open(player).ifPresent(gui -> {
 *     gui.set(11, new ItemStack(Items.EMERALD), click -> {
 *         click.gui().set(11, new ItemStack(Items.DIAMOND));
 *         click.gui().refresh();
 *     });
 *     gui.refresh();
 * });
 * }</pre>
 *
 * <p>The example uses {@code Component}, {@code ItemStack}, {@code Items},
 * {@code ContainerInput}, and {@code ChestGui}. Item components can be used
 * to customize names, lore, models, and other visual properties.
 *
 * <p>Click and close callbacks are queued on the server thread after the
 * current packet or close operation finishes. A queued click is discarded if
 * the session is no longer open, the slot has been replaced or cleared, or
 * the viewer has disconnected or become a spectator. Quick-craft dragging
 * does not invoke slot actions. Callback objects are shared by sessions, so
 * mutable state captured by a definition's callback is shared too; use a
 * session-specific callback for per-viewer state.
 *
 * @see ChestGuiSession
 * @see ChestGuiClick
 */
public final class ChestGui {
    private final Component title;
    private final int rows;
    private final Entry[] entries;
    private final Consumer<ChestGuiSession> onClose;

    private ChestGui(Builder builder) {
        title = builder.title.copy();
        rows = builder.rows;
        entries = builder.entries.clone();
        onClose = builder.onClose;
    }

    /**
     * Creates a builder for a menu with nine slots per row.
     *
     * @param title title shown above the chest slots; copied by the builder
     * @param rows number of rows, from 1 through 6
     * @return a new builder
     * @throws NullPointerException if {@code title} is null
     * @throws IllegalArgumentException if {@code rows} is outside 1 through 6
     */
    public static Builder builder(Component title, int rows) {
        return new Builder(title, rows);
    }

    /**
     * Opens a new session for a player, replacing their current menu.
     *
     * <p>Call this on the server thread. Spectators can see the menu but
     * cannot invoke its actions.
     *
     * @param player the server-side viewer
     * @return the new session, or an empty optional if Minecraft refused to open it
     * @throws NullPointerException if {@code player} is null
     * @throws IllegalStateException if called off the server thread or the
     *         player is disconnected or removed
     */
    public Optional<ChestGuiSession> open(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        if (!player.level().getServer().isSameThread()) {
            throw new IllegalStateException("Chest GUIs must be opened on the server thread");
        }
        if (player.hasDisconnected() || player.isRemoved()) {
            throw new IllegalStateException("Cannot open a chest GUI for a disconnected or removed player");
        }
        ChestGuiMenu[] created = new ChestGuiMenu[1];
        var result = player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> {
            ChestGuiMenu menu = new ChestGuiMenu(id, inventory, player, rows, onClose);
            for (int slot = 0; slot < entries.length; slot++) {
                Entry entry = entries[slot];
                if (entry != null) {
                    menu.set(slot, entry.item, entry.action);
                }
            }
            created[0] = menu;
            return menu;
        }, title.copy()));
        return result.isPresent() ? Optional.of(created[0]) : Optional.empty();
    }

    private record Entry(ItemStack item, Consumer<ChestGuiClick> action) {
        private Entry {
            item = item.copy();
        }
    }

    /**
     * Configures a reusable menu definition. Slots are zero-based, ordered
     * left to right and then top to bottom. Later calls to {@link #slot(int,
     * ItemStack)} or {@link #fill(ItemStack)} replace earlier slot settings.
     *
     * <p>A builder may be reused after {@link #build()}; later changes do not
     * change previously built definitions.
     */
    public static final class Builder {
        private final Component title;
        private final int rows;
        private final Entry[] entries;
        private Consumer<ChestGuiSession> onClose = gui -> {};

        private Builder(Component title, int rows) {
            this.title = Objects.requireNonNull(title, "title").copy();
            if (rows < 1 || rows > 6) {
                throw new IllegalArgumentException("Chest GUI rows must be between 1 and 6");
            }
            this.rows = rows;
            this.entries = new Entry[rows * 9];
        }

        /**
         * Sets a display item and an action for a slot.
         *
         * <p>The item is copied. The action receives the input type and raw
         * button number, and should filter them if only particular clicks
         * should trigger the consumer's behavior.
         *
         * @param slot zero-based chest slot
         * @param item item to display
         * @param action callback invoked for a supported click on this slot
         * @return this builder
         * @throws IndexOutOfBoundsException if {@code slot} is outside the menu
         * @throws NullPointerException if {@code item} or {@code action} is null
         * @see ChestGuiClick
         */
        public Builder slot(int slot, ItemStack item, Consumer<ChestGuiClick> action) {
            Objects.checkIndex(slot, entries.length);
            entries[slot] = new Entry(Objects.requireNonNull(item, "item"),
                    Objects.requireNonNull(action, "action"));
            return this;
        }

        /**
         * Sets a non-interactive decoration in a slot, replacing its prior action.
         *
         * @param slot zero-based chest slot
         * @param item item to display; copied by the builder
         * @return this builder
         * @throws IndexOutOfBoundsException if {@code slot} is outside the menu
         * @throws NullPointerException if {@code item} is null
         */
        public Builder slot(int slot, ItemStack item) {
            return slot(slot, item, click -> {});
        }

        /**
         * Fills all slots with independently copied decorations, replacing
         * existing items and actions.
         *
         * @param item item to display in every slot
         * @return this builder
         * @throws NullPointerException if {@code item} is null
         */
        public Builder fill(ItemStack item) {
            Objects.requireNonNull(item, "item");
            for (int slot = 0; slot < entries.length; slot++) {
                slot(slot, item);
            }
            return this;
        }

        /**
         * Sets the callback invoked once after a session closes.
         *
         * <p>Closing includes replacement by another menu, logout, and
         * player respawn. The callback receives a closed session and is
         * queued on the server thread; it may not run if the server stops.
         * Check the viewer's current menu before opening another menu from
         * this callback, as a replacement may already be open.
         *
         * @param action callback for each session's close
         * @return this builder
         * @throws NullPointerException if {@code action} is null
         */
        public Builder onClose(Consumer<ChestGuiSession> action) {
            onClose = Objects.requireNonNull(action, "action");
            return this;
        }

        /**
         * Builds a reusable definition from the current configuration.
         *
         * @return a new chest GUI definition
         */
        public ChestGui build() {
            return new ChestGui(this);
        }
    }
}
