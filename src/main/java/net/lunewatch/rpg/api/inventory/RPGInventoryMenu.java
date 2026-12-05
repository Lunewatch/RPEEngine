package net.lunewatch.rpg.api.inventory;

import net.lunewatch.rpg.registry.ModMenus;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Chest-compatible menu displaying one page of an entity's inventory.
 *
 * <p>Page numbers are zero-based. The first {@code rows * 9} menu slots form
 * the chest grid; the following 36 slots are the viewer's inventory. Slot
 * coordinates are available through the inherited {@link #slots} list.
 * The server owns storage and button actions; page, page count, and unlocked
 * slot count are synchronized to the client. Locked storage and grid slots
 * beyond the inventory capacity are displayed as gray stained glass panes and
 * cannot be interacted with through the menu.
 *
 * @see RPGInventoryDef
 */
public final class RPGInventoryMenu extends ChestMenu {
    /** Button-row column and menu-button ID for the previous page. */
    public static final int PREVIOUS_PAGE = 0;
    /** Button-row column and menu-button ID for the next page. */
    public static final int NEXT_PAGE = 8;
    /** Button-row column and menu-button ID for closing the menu. */
    public static final int CLOSE = 7;

    private final RPGInventoryDef definition;
    private final RPGInventory inventory;
    private final LivingEntity owner;
    private final int ownerId;
    private final ScreenKind screen;
    private final PageView view;
    private final DataSlot page = DataSlot.standalone();
    private final DataSlot pages = DataSlot.standalone();
    private final DataSlot unlockedLow;
    private final DataSlot unlockedHigh;

    /**
     * Creates a server-side menu. Normally callers use
     * {@link RPGInventoryDef#open(ServerPlayer, LivingEntity)} instead.
     * @param id container identifier assigned to the opening
     * @param playerInventory viewer's inventory
     * @param definition registered inventory definition
     * @param inventory owner's backing storage
     * @param owner entity that owns the backing storage
     * @param screen screen kind sent to the client
     */
    public RPGInventoryMenu(int id, Inventory playerInventory, RPGInventoryDef definition,
                            RPGInventory inventory, LivingEntity owner, ScreenKind screen) {
        this(id, playerInventory, definition, inventory, owner, owner.getId(), screen);
    }

    private RPGInventoryMenu(int id, Inventory playerInventory, RPGInventoryDef definition,
                             RPGInventory inventory, LivingEntity owner, int ownerId, ScreenKind screen) {
        this(id, playerInventory, definition, inventory, owner, ownerId, screen,
                new PageView(definition, inventory, playerInventory.player.level().isClientSide()));
    }

    private RPGInventoryMenu(int id, Inventory playerInventory, RPGInventoryDef definition,
                             RPGInventory inventory, LivingEntity owner, int ownerId, ScreenKind screen, PageView view) {
        super(ModMenus.INVENTORY.get(), id, playerInventory, view, definition.rows());
        this.definition = definition;
        this.inventory = inventory;
        this.owner = owner;
        this.ownerId = ownerId;
        this.screen = screen;
        this.view = view;
        view.menu = this;
        boolean client = playerInventory.player.level().isClientSide();
        unlockedLow = unlockedPart(client, inventory, definition.slots(), 0);
        unlockedHigh = unlockedPart(client, inventory, definition.slots(), 16);
        pages.set(definition.pageCount());
        addDataSlot(page);
        addDataSlot(pages);
        addDataSlot(unlockedLow);
        addDataSlot(unlockedHigh);
        for (int i = 0; i < slots.size(); i++) {
            Slot old = slots.get(i);
            SlotPosition position = definition.positions().getOrDefault(i, new SlotPosition(old.x, old.y));
            Slot replacement;
            if (i < definition.rows() * 9) {
                replacement = new ViewSlot(view, i, position.x(), position.y());
            } else {
                replacement = new Slot(old.container, old.getContainerSlot(), position.x(), position.y());
            }
            replacement.index = i;
            slots.set(i, replacement);
        }
    }

    /**
     * Constructs the client menu from server-supplied opening data.
     * @param id container identifier
     * @param inv client player's inventory
     * @param buf definition ID, owner entity ID, and screen kind
     * @return the client-side menu
     * @throws IllegalStateException if the definition is missing or its screen
     *         kind differs from the opening data
     */
    public static RPGInventoryMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        Identifier defId = Identifier.STREAM_CODEC.decode(buf);
        int ownerId = buf.readVarInt();
        ScreenKind screen = buf.readBoolean() ? ScreenKind.custom(Identifier.STREAM_CODEC.decode(buf)) : ScreenKind.CHEST;
        RPGInventoryDef def = RPGInventoryDef.find(defId)
                .orElseThrow(() -> new IllegalStateException("Unknown inventory definition " + defId));
        if (!def.screen().equals(screen)) throw new IllegalStateException("Inventory screen mismatch for " + defId);
        Entity entity = inv.player.level().getEntity(ownerId);
        LivingEntity owner = entity instanceof LivingEntity living ? living : null;
        return new RPGInventoryMenu(id, inv, def, new RPGInventory(def.pageSize(), stack -> true), owner, ownerId, screen);
    }

    /** @return the registered inventory definition */
    public RPGInventoryDef definition() { return definition; }
    /**
     * Returns the owner resolved when the menu was created.
     * @return the owner, or {@code null} on the client if it was not tracked
     */
    public LivingEntity owner() { return owner; }
    /** @return the owner's entity ID from the opening data */
    public int ownerId() { return ownerId; }
    /** @return the screen kind selected for this opening */
    public ScreenKind screenKind() { return screen; }
    /** @return the synchronized, zero-based current page */
    public int page() { return page.get(); }
    /** @return the synchronized number of pages */
    public int pageCount() { return pages.get(); }
    /** @return the synchronized number of unlocked storage slots */
    public int unlockedSlots() {
        return (unlockedHigh.get() & 0xffff) << 16 | (unlockedLow.get() & 0xffff);
    }

    private static DataSlot unlockedPart(boolean client, RPGInventory inventory, int initial, int shift) {
        return new DataSlot() {
            private int value = (short) (initial >>> shift);
            @Override public int get() {
                return client ? value : (short) (inventory.unlockedSlots() >>> shift);
            }
            @Override public void set(int value) { this.value = value; }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide()) return true;
        return player.isAlive() && owner != null && owner.isAlive() && !owner.isRemoved()
                && owner.level() == player.level()
                && (owner == player || owner.distanceToSqr(player) < 64);
    }

    private void setPage(int value) {
        if (value < 0 || value >= pageCount() || value == page()) return;
        resetQuickCraft();
        page.set(value);
        sendAllDataToRemote();
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (slot >= 0 && slot < definition.rows() * 9 && view.isButtonRow(slot)) {
            activateButton(player, slot % 9, input);
            return;
        }
        if (slot >= 0 && slot < definition.rows() * 9 && view.isLocked(slot)) return;
        super.clicked(slot, button, input, player);
    }

    /**
     * Handles a custom-screen button request using the button-row column as ID.
     * The server queues enabled actions; custom handlers receive
     * {@link ContainerInput#PICKUP} for this request.
     *
     * @param player requesting player
     * @param id button-row column, from 0 through 8
     * @return whether the button is configured and currently enabled
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id > 8 || definition.buttonRow() == null) return false;
        return activateButton(player, id, ContainerInput.PICKUP);
    }

    private boolean activateButton(Player player, int id, ContainerInput input) {
        boolean enabled = (id == PREVIOUS_PAGE && definition.hasPageButtons() && pageCount() > 1 && page() > 0)
                || (id == NEXT_PAGE && definition.hasPageButtons() && pageCount() > 1 && page() + 1 < pageCount())
                || (id == CLOSE && definition.hasCloseButton()) || definition.buttons().containsKey(id);
        if (!enabled) return false;
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.level().getServer().schedule(serverPlayer.level().getServer().wrapRunnable(() -> {
                if (serverPlayer.containerMenu != this || !stillValid(serverPlayer) || serverPlayer.isSpectator()) return;
                resetQuickCraft();
                if (id == PREVIOUS_PAGE && definition.hasPageButtons()) setPage(page() - 1);
                else if (id == NEXT_PAGE && definition.hasPageButtons()) setPage(page() + 1);
                else if (id == CLOSE && definition.hasCloseButton()) serverPlayer.closeContainer();
                else {
                    MenuButton custom = definition.buttons().get(id);
                    if (custom != null) custom.handler().accept(serverPlayer, input);
                }
            }));
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (player.level().isClientSide()) return ItemStack.EMPTY;
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int gridSize = definition.rows() * 9;
        if (index < gridSize) {
            if (!moveItemStackTo(stack, gridSize, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            ItemStack remaining = inventory.insert(stack);
            if (remaining.getCount() == stack.getCount()) return ItemStack.EMPTY;
            stack.setCount(remaining.getCount());
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof ViewSlot && !view.isContent(slot.getContainerSlot())) && super.canDragTo(slot);
    }

    private static final class ViewSlot extends Slot {
        private final PageView view;
        ViewSlot(PageView view, int slot, int x, int y) { super(view, slot, x, y); this.view = view; }
        @Override public boolean mayPlace(ItemStack stack) { return view.canPlaceItem(getContainerSlot(), stack); }
        @Override public boolean mayPickup(Player player) { return view.isContent(getContainerSlot()); }
    }

    private static final class PageView extends SimpleContainer {
        private final RPGInventoryDef def;
        private final RPGInventory inventory;
        private final SimpleContainer clientSlots;
        private RPGInventoryMenu menu;

        PageView(RPGInventoryDef def, RPGInventory inventory, boolean client) {
            super(def.rows() * 9);
            this.def = def;
            this.inventory = inventory;
            this.clientSlots = client ? new SimpleContainer(def.rows() * 9) : null;
        }

        boolean isButtonRow(int slot) {
            return def.buttonRow() != null && (def.buttonRow() == Row.TOP ? slot < 9 : slot >= (def.rows() - 1) * 9);
        }
        private int mapped(int slot) {
            if (isButtonRow(slot)) return -1;
            int index = slot - (def.buttonRow() == Row.TOP ? 9 : 0);
            return menu.page() * def.pageSize() + index;
        }
        boolean isLocked(int slot) {
            int index = mapped(slot);
            return index >= 0 && index >= menu.unlockedSlots();
        }
        boolean isContent(int slot) {
            int index = mapped(slot);
            return index >= 0 && index < def.slots() && index < menu.unlockedSlots();
        }

        @Override public ItemStack getItem(int slot) {
            if (isButtonRow(slot)) return buttonIcon(slot % 9);
            if (clientSlots != null) return clientSlots.getItem(slot);
            if (isLocked(slot)) return named(new ItemStack(Items.GRAY_STAINED_GLASS_PANE), "");
            return isContent(slot) ? inventory.getItem(mapped(slot)) : ItemStack.EMPTY;
        }
        @Override public ItemStack removeItem(int slot, int count) {
            if (clientSlots != null) return isContent(slot) ? clientSlots.removeItem(slot, count) : ItemStack.EMPTY;
            return isContent(slot) ? inventory.removeItem(mapped(slot), count) : ItemStack.EMPTY;
        }
        @Override public ItemStack removeItemNoUpdate(int slot) {
            if (clientSlots != null) return isContent(slot) ? clientSlots.removeItemNoUpdate(slot) : ItemStack.EMPTY;
            return isContent(slot) ? inventory.removeItemNoUpdate(mapped(slot)) : ItemStack.EMPTY;
        }
        @Override public void setItem(int slot, ItemStack stack) {
            if (isButtonRow(slot)) return;
            if (clientSlots != null) clientSlots.setItem(slot, stack);
            else if (isContent(slot)) inventory.setItem(mapped(slot), stack);
        }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return isContent(slot) && (clientSlots != null || inventory.canPlaceItem(mapped(slot), stack));
        }
        @Override public void setChanged() { if (inventory != null) inventory.setChanged(); }

        private ItemStack buttonIcon(int slot) {
            if (slot == CLOSE && def.hasCloseButton()) return named(new ItemStack(Items.BARRIER), "Close");
            if ((slot == PREVIOUS_PAGE || slot == NEXT_PAGE) && def.hasPageButtons()) {
                if (menu.pageCount() <= 1) return ItemStack.EMPTY;
                boolean enabled = slot == PREVIOUS_PAGE ? menu.page() > 0 : menu.page() + 1 < menu.pageCount();
                return named(new ItemStack(enabled ? Items.ARROW : Items.GRAY_DYE),
                        (slot == PREVIOUS_PAGE ? "Previous" : "Next") + " - Page " + (menu.page() + 1) + "/" + menu.pageCount());
            }
            MenuButton button = def.buttons().get(slot);
            return button == null ? ItemStack.EMPTY : button.icon();
        }

        private static ItemStack named(ItemStack stack, String name) {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            return stack;
        }
    }
}
