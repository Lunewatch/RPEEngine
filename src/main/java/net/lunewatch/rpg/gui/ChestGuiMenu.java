package net.lunewatch.rpg.gui;

import net.lunewatch.rpg.api.gui.ChestGuiClick;
import net.lunewatch.rpg.api.gui.ChestGuiSession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.function.Consumer;

/** Server-side implementation using the vanilla chest menu and client screen. */
public final class ChestGuiMenu extends ChestMenu implements ChestGuiSession {
    private final ServerPlayer viewer;
    private final ChestGuiActions actions;
    private final Consumer<ChestGuiSession> onClose;
    private boolean open = true;

    public ChestGuiMenu(int id, Inventory inventory, ServerPlayer viewer, int rows,
                        Consumer<ChestGuiSession> onClose) {
        super(menuType(rows), id, inventory, new SimpleContainer(rows * 9), rows);
        this.viewer = viewer;
        this.actions = new ChestGuiActions(rows * 9);
        this.onClose = onClose;
    }

    private static MenuType<?> menuType(int rows) {
        return switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            case 6 -> MenuType.GENERIC_9x6;
            default -> throw new IllegalArgumentException("Chest GUI rows must be between 1 and 6");
        };
    }

    @Override
    public ServerPlayer player() {
        checkThread();
        return viewer;
    }

    @Override
    public int rows() {
        checkThread();
        return getRowCount();
    }

    @Override
    public boolean isOpen() {
        checkThread();
        return open && !viewer.hasDisconnected() && !viewer.isRemoved() && viewer.containerMenu == this;
    }

    @Override
    public ItemStack item(int slot) {
        checkOpen();
        return getContainer().getItem(Objects.checkIndex(slot, actions.size())).copy();
    }

    @Override
    public void set(int slot, ItemStack item, Consumer<ChestGuiClick> action) {
        checkThread();
        if (!open) {
            throw new IllegalStateException("Chest GUI is closed");
        }
        Objects.checkIndex(slot, actions.size());
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(action, "action");
        getContainer().setItem(slot, item.copy());
        actions.set(slot, action);
    }

    @Override
    public void clear(int slot) {
        checkOpen();
        Objects.checkIndex(slot, actions.size());
        getContainer().setItem(slot, ItemStack.EMPTY);
        actions.clear(slot);
    }

    @Override
    public void refresh() {
        checkOpen();
        broadcastChanges();
    }

    @Override
    public void close() {
        checkThread();
        if (isOpen()) {
            viewer.closeContainer();
        }
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (player != viewer || !open || slot < 0 || slot >= actions.size()
                || input == ContainerInput.QUICK_CRAFT) {
            return;
        }
        ChestGuiActions.Button buttonAction = actions.get(slot);
        if (buttonAction != null) {
            // Opening or closing a menu during packet processing would redirect
            // Minecraft's remaining synchronization to the replacement menu.
            viewer.level().getServer().schedule(viewer.level().getServer().wrapRunnable(() -> {
                if (isOpen() && actions.isCurrent(slot, buttonAction)
                        && !viewer.isSpectator() && !viewer.hasDisconnected()) {
                    buttonAction.action().accept(new ChestGuiClick(this, viewer, slot, input, button));
                }
            }));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setSelectedBundleItemIndex(int slot, int selectedItemIndex) {
        // Display items and the player inventory are read-only while this menu is open.
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (open) {
            open = false;
            viewer.level().getServer().schedule(viewer.level().getServer().wrapRunnable(() -> onClose.accept(this)));
        }
    }

    private void checkThread() {
        if (!viewer.level().getServer().isSameThread()) {
            throw new IllegalStateException("Chest GUI sessions must be used on the server thread");
        }
    }

    private void checkOpen() {
        if (!isOpen()) {
            throw new IllegalStateException("Chest GUI is not open");
        }
    }
}
