package net.lunewatch.rpg.api.inventory;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * A display-only button with an icon and a server-side action.
 *
 * <p>Button slots cannot be used to store or pick up items. Actions are queued
 * after packet processing and receive the Minecraft input type. For actions
 * invoked through {@code clickMenuButton}, the input is
 * {@link ContainerInput#PICKUP}. A queued action is discarded if its menu is
 * no longer valid or open, or the viewer is a spectator.
 */
public final class MenuButton {
    private final Supplier<ItemStack> icon;
    private final BiConsumer<Player, ContainerInput> handler;

    /**
     * Creates a button with a snapshot of an already-created icon.
     * @param icon display stack, copied immediately
     * @param handler action receiving the viewer and input type
     * @throws NullPointerException if either argument is null
     */
    public MenuButton(ItemStack icon, BiConsumer<Player, ContainerInput> handler) {
        ItemStack snapshot = Objects.requireNonNull(icon, "icon").copy();
        this.icon = () -> snapshot;
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    private MenuButton(Supplier<ItemStack> icon, BiConsumer<Player, ContainerInput> handler) {
        this.icon = Objects.requireNonNull(icon, "icon");
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Creates a button with a fixed icon snapshot.
     * @param icon display stack, copied immediately
     * @param handler action receiving the viewer and input type
     * @return the button
     * @throws NullPointerException if either argument is null
     */
    public static MenuButton of(ItemStack icon, BiConsumer<Player, ContainerInput> handler) {
        return new MenuButton(icon, handler);
    }

    /**
     * Creates a button whose icon is supplied on demand. Use this form when
     * defining buttons during mod construction, before item components are bound.
     * The supplier may be called repeatedly on either logical side.
     *
     * @param icon supplier of a non-null display stack
     * @param handler action receiving the viewer and input type
     * @return the button
     * @throws NullPointerException if either argument is null
     */
    public static MenuButton of(Supplier<ItemStack> icon, BiConsumer<Player, ContainerInput> handler) {
        return new MenuButton(icon, handler);
    }

    /**
     * Obtains a copy of the current icon.
     * @return a copy of the supplied display stack
     * @throws NullPointerException if the icon supplier returns null
     */
    public ItemStack icon() {
        return Objects.requireNonNull(icon.get(), "button icon").copy();
    }

    /**
     * Returns the configured action.
     * @return the action
     */
    public BiConsumer<Player, ContainerInput> handler() {
        return handler;
    }
}
