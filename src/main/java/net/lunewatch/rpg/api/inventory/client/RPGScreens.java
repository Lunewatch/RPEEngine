package net.lunewatch.rpg.api.inventory.client;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.lunewatch.rpg.api.inventory.RPGInventoryMenu;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Client-only registry of custom inventory screen factories.
 *
 * <p>Register a factory during physical-client initialization using the same
 * identifier as the definition's custom screen kind. This class must not be
 * referenced from code loaded exclusively on a dedicated server.
 */
public final class RPGScreens {
    /** Creates a custom screen for an opened inventory menu. */
    @FunctionalInterface
    public interface Factory {
        /**
         * Creates a screen for a client-side opening.
         * @param menu synchronized client menu
         * @param inventory viewer's inventory
         * @param title menu title
         * @return the custom container screen
         */
        AbstractContainerScreen<RPGInventoryMenu> create(RPGInventoryMenu menu, Inventory inventory, Component title);
    }

    private static final Map<Identifier, Factory> FACTORIES = new ConcurrentHashMap<>();

    private RPGScreens() {}

    /**
     * Registers a custom screen factory.
     * @param id screen identifier referenced by the definition
     * @param factory factory for client-side screens
     * @throws NullPointerException if either argument is null
     * @throws IllegalArgumentException if the identifier is already registered
     */
    public static void register(Identifier id, Factory factory) {
        if (FACTORIES.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(factory)) != null)
            throw new IllegalArgumentException("Duplicate inventory screen " + id);
    }

    /**
     * Creates the vanilla chest screen or the factory-registered custom screen.
     * @param menu client menu to display
     * @param inventory viewer's inventory
     * @param title menu title
     * @return the corresponding screen
     * @throws IllegalStateException if the custom screen is not registered
     */
    public static AbstractContainerScreen<RPGInventoryMenu> create(RPGInventoryMenu menu, Inventory inventory, Component title) {
        if (menu.screenKind().isChest()) return vanillaChest(menu, inventory, title);
        Factory factory = FACTORIES.get(menu.screenKind().id());
        if (factory == null) throw new IllegalStateException("Missing inventory screen " + menu.screenKind().id());
        return factory.create(menu, inventory, title);
    }

    @SuppressWarnings("unchecked")
    private static AbstractContainerScreen<RPGInventoryMenu> vanillaChest(
            RPGInventoryMenu menu, Inventory inventory, Component title) {
        // ContainerScreen only reads the ChestMenu API, which RPGInventoryMenu implements.
        return (AbstractContainerScreen<RPGInventoryMenu>) (AbstractContainerScreen<?>)
                new ContainerScreen(menu, inventory, title);
    }
}
