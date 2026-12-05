package net.lunewatch.rpg.api.inventory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.lunewatch.rpg.api.data.RPGData;
import net.lunewatch.rpg.api.data.RPGDataKey;
import net.lunewatch.rpg.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Defines persistent, per-entity storage and its menu.
 *
 * <p>Build the same definitions during common mod initialization on both
 * physical sides, and register the supplied attachment register on the mod
 * event bus. The definition ID is the register's namespace and the builder's
 * name. Contents belong to each {@link LivingEntity}, not to the definition.
 *
 * <p>Menus require RPGEngine on the client. A button row is optional and
 * reduces the number of visible storage slots per page. Shift-clicking from
 * the player inventory inserts into unlocked storage slots across all pages.
 * Menu operations and attachment mutations belong on the server thread.
 *
 * <pre>{@code
 * RPGInventoryDef bank = RPGInventoryDef.builder(data, "bank")
 *         .slots(120).rows(6).screen(ScreenKind.CHEST)
 *         .buttonRow(Row.BOTTOM).pageButtons().closeButton()
 *         .onDeath(DeathPolicy.KEEP).respectKeepInventory()
 *         .build();
 * // Register data on the mod event bus, then on the server thread:
 * bank.open(player);
 * }</pre>
 *
 * @see RPGInventory
 * @see RPGInventoryMenu
 */
public final class RPGInventoryDef {
    private static final Map<Identifier, RPGInventoryDef> ALL = new LinkedHashMap<>();
    private static boolean initialized;

    private final Identifier id;
    private final RPGDataKey<RPGInventory> key;
    private final Component title;
    private final int rows;
    private final int size;
    private final ScreenKind screen;
    private final Row buttonRow;
    private final Map<Integer, MenuButton> buttons;
    private final Map<Integer, SlotPosition> positions;
    private final boolean pageButtons;
    private final boolean closeButton;
    private final DeathPolicy deathPolicy;
    private final boolean respectKeepInventory;

    private RPGInventoryDef(Builder b, RPGDataKey<RPGInventory> key, int size) {
        this.id = Identifier.fromNamespaceAndPath(b.reg.getNamespace(), b.name);
        this.key = key;
        this.title = b.title.copy();
        this.rows = b.rows;
        this.size = size;
        this.screen = b.screen;
        this.buttonRow = b.buttonRow;
        this.buttons = Map.copyOf(b.buttons);
        this.positions = Map.copyOf(b.positions);
        this.pageButtons = b.pageButtons;
        this.closeButton = b.closeButton;
        this.deathPolicy = b.deathPolicy;
        this.respectKeepInventory = b.respectKeepInventory;
    }

    /**
     * Creates a builder using the attachment register's namespace.
     *
     * @param reg attachment register, to be registered on the mod event bus
     * @param name attachment path and inventory definition path
     * @return a new builder
     * @throws NullPointerException if either argument is null
     */
    public static Builder builder(DeferredRegister<AttachmentType<?>> reg, String name) {
        return new Builder(reg, name);
    }

    /**
     * Finds a definition registered in this process.
     *
     * @param id namespaced definition identifier
     * @return the definition, or an empty optional if it is not registered
     * @throws NullPointerException if {@code id} is null
     */
    public static Optional<RPGInventoryDef> find(Identifier id) {
        return Optional.ofNullable(ALL.get(Objects.requireNonNull(id, "id")));
    }

    /** @return the registered namespaced identifier */
    public Identifier id() { return id; }
    /** @return the total storage capacity, independent of the visible page */
    public int slots() { return size; }
    /** @return the number of nine-slot menu rows, including any button row */
    public int rows() { return rows; }
    /** @return the configured screen kind */
    public ScreenKind screen() { return screen; }
    /** @return the button row position, or {@code null} if none is configured */
    public Row buttonRow() { return buttonRow; }
    /** @return an unmodifiable map of custom buttons keyed by button-row column */
    public Map<Integer, MenuButton> buttons() { return buttons; }
    /** @return an unmodifiable map of menu-slot indices to overridden coordinates */
    public Map<Integer, SlotPosition> positions() { return positions; }
    /** @return whether the built-in page buttons are configured */
    public boolean hasPageButtons() { return pageButtons; }
    /** @return whether the built-in close button is configured */
    public boolean hasCloseButton() { return closeButton; }
    /** @return the number of storage slots visible on a full page */
    public int pageSize() { return (rows - (buttonRow == null ? 0 : 1)) * 9; }
    /** @return the number of storage pages, including a partially filled last page */
    public int pageCount() { return 1 + (size - 1) / pageSize(); }

    /**
     * Gets the owner's attachment, creating an empty inventory if necessary.
     *
     * @param owner entity whose storage is accessed
     * @return the owner's mutable inventory
     */
    public RPGInventory get(LivingEntity owner) { return owner.getData(key.type()); }

    /**
     * Checks for an existing attachment without creating one.
     *
     * @param owner entity to inspect
     * @return whether the entity has this inventory attachment
     */
    public boolean has(LivingEntity owner) { return owner.hasData(key.type()); }

    /**
     * Resolves the owner's override or this definition's default policy.
     *
     * <p>This reports the configured policy, before the optional vanilla
     * {@code keepInventory} gamerule is applied at death.
     *
     * @param owner entity whose policy is resolved
     * @return the configured policy
     */
    public DeathPolicy deathPolicy(LivingEntity owner) {
        return owner.getExistingData(ModAttachments.INVENTORY_POLICIES)
                .map(p -> p.values().getOrDefault(id, deathPolicy)).orElse(deathPolicy);
    }

    /**
     * Sets or removes a persistent per-owner override on the logical server.
     *
     * @param owner entity whose policy is changed
     * @param policy override, or {@code null} to restore the definition default
     * @throws NullPointerException if {@code owner} is null
     * @throws IllegalArgumentException if called on the client
     */
    public void setDeathPolicy(LivingEntity owner, DeathPolicy policy) {
        Objects.requireNonNull(owner, "owner");
        if (owner.level().isClientSide()) throw new IllegalArgumentException("Death policy must be set on the server");
        owner.setData(ModAttachments.INVENTORY_POLICIES,
                owner.getData(ModAttachments.INVENTORY_POLICIES).with(id, policy));
    }

    private DeathPolicy effectivePolicy(LivingEntity owner) {
        DeathPolicy policy = deathPolicy(owner);
        if (respectKeepInventory && owner instanceof Player && owner.level() instanceof ServerLevel level
                && level.getGameRules().get(GameRules.KEEP_INVENTORY)) return DeathPolicy.KEEP;
        return policy;
    }

    /**
     * Opens the player's own inventory on the server thread.
     *
     * @param player viewer and owner
     * @see #open(ServerPlayer, LivingEntity)
     */
    public void open(ServerPlayer player) { open(player, player); }

    /**
     * Opens an entity's inventory for a viewer on the server thread.
     *
     * <p>The owner must be alive and in the viewer's level. Another owner must
     * be less than eight blocks away. The menu becomes invalid if the viewer
     * or owner dies, the owner is removed, changes level, or moves out of range.
     *
     * @param viewer player opening the menu
     * @param owner entity whose inventory is displayed
     * @throws NullPointerException if either argument is null
     * @throws IllegalStateException if called off the server thread
     * @throws IllegalArgumentException if the owner is dead, in another level,
     *         or out of range
     */
    public void open(ServerPlayer viewer, LivingEntity owner) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(owner, "owner");
        if (!viewer.level().getServer().isSameThread()) throw new IllegalStateException("Open on the server thread");
        if (!owner.isAlive() || owner.level() != viewer.level()
                || (owner != viewer && owner.distanceToSqr(viewer) >= 64)) {
            throw new IllegalArgumentException("Inventory owner is dead, in another dimension, or out of range");
        }
        viewer.openMenu(new SimpleMenuProvider(
                (containerId, inv, player) -> new RPGInventoryMenu(containerId, inv, this, get(owner), owner, screen),
                title.copy()), buf -> {
                    Identifier.STREAM_CODEC.encode(buf, id);
                    buf.writeVarInt(owner.getId());
                    buf.writeBoolean(!screen.isChest());
                    if (!screen.isChest()) Identifier.STREAM_CODEC.encode(buf, screen.id());
                });
    }

    private static synchronized void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener(RPGInventoryDef::onDeath);
        NeoForge.EVENT_BUS.addListener(RPGInventoryDef::onDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RPGInventoryDef::onClone);
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity owner = event.getEntity();
        if (owner.level().isClientSide()) return;
        for (ServerPlayer viewer : owner.level().getServer().getPlayerList().getPlayers()) {
            if (viewer.containerMenu instanceof RPGInventoryMenu menu
                    && (menu.owner() == owner || viewer == owner)) viewer.closeContainer();
        }
    }

    private static void onDrops(LivingDropsEvent event) {
        LivingEntity owner = event.getEntity();
        if (owner.level().isClientSide()) return;
        for (RPGInventoryDef def : ALL.values()) {
            if (!def.has(owner)) continue;
            DeathPolicy policy = def.effectivePolicy(owner);
            if (policy == DeathPolicy.KEEP) continue;
            RPGInventory inventory = def.get(owner);
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.removeItemNoUpdate(i);
                if (policy == DeathPolicy.DROP && !stack.isEmpty()) {
                    event.getDrops().add(new ItemEntity(owner.level(), owner.getX(), owner.getY(), owner.getZ(), stack));
                }
            }
            inventory.setChanged();
        }
    }

    private static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        for (RPGInventoryDef def : ALL.values()) {
            if (def.effectivePolicy(event.getOriginal()) != DeathPolicy.KEEP && def.has(event.getEntity())) {
                def.get(event.getEntity()).clearContent();
            }
        }
    }

    /**
     * Configures and registers one definition. Defaults are one row, nine
     * storage slots, the chest screen, no buttons, and {@link DeathPolicy#DROP}.
     */
    public static final class Builder {
        private final DeferredRegister<AttachmentType<?>> reg;
        private final String name;
        private int rows = 1;
        private int slots = -1;
        private Component title;
        private Predicate<ItemStack> filter = stack -> true;
        private ScreenKind screen = ScreenKind.CHEST;
        private Row buttonRow;
        private final Map<Integer, MenuButton> buttons = new LinkedHashMap<>();
        private final Map<Integer, SlotPosition> positions = new LinkedHashMap<>();
        private boolean pageButtons;
        private boolean closeButton;
        private DeathPolicy deathPolicy = DeathPolicy.DROP;
        private boolean respectKeepInventory;

        private Builder(DeferredRegister<AttachmentType<?>> reg, String name) {
            this.reg = Objects.requireNonNull(reg, "reg");
            this.name = Objects.requireNonNull(name, "name");
            this.title = Component.literal(name);
        }

        /**
         * Sets the displayed chest-grid height.
         * @param rows number of rows, from 1 through 6
         * @return this builder
         * @throws IllegalArgumentException if the value is outside the range
         */
        public Builder rows(int rows) {
            if (rows < 1 || rows > 6) throw new IllegalArgumentException("rows must be 1..6");
            this.rows = rows;
            return this;
        }
        /**
         * Sets storage capacity independently of the visible rows.
         * @param slots positive total slot count
         * @return this builder
         * @throws IllegalArgumentException if the value is not positive
         */
        public Builder slots(int slots) {
            if (slots < 1) throw new IllegalArgumentException("slots must be positive");
            this.slots = slots;
            return this;
        }
        /** @param title menu title, copied when built
         * @return this builder
         * @throws NullPointerException if {@code title} is null */
        public Builder title(Component title) { this.title = Objects.requireNonNull(title); return this; }
        /**
         * Sets the predicate used by menu placement and {@link RPGInventory#insert(ItemStack)}.
         * Direct container mutations do not enforce it.
         * @param filter predicate accepting permitted stacks
         * @return this builder
         * @throws NullPointerException if {@code filter} is null
         */
        public Builder filter(Predicate<ItemStack> filter) { this.filter = Objects.requireNonNull(filter); return this; }
        /** @param screen chest or registered custom screen kind
         * @return this builder
         * @throws NullPointerException if {@code screen} is null */
        public Builder screen(ScreenKind screen) { this.screen = Objects.requireNonNull(screen); return this; }
        /**
         * Reserves a display-only row; at least two rows are required.
         * @param row position of the button row
         * @return this builder
         * @throws NullPointerException if {@code row} is null
         */
        public Builder buttonRow(Row row) { this.buttonRow = Objects.requireNonNull(row); return this; }
        /**
         * Adds a custom display-only button.
         * @param slot zero-based column in the button row, from 0 through 8
         * @param button icon and handler
         * @return this builder
         * @throws IllegalArgumentException if the column is invalid or already assigned
         * @throws NullPointerException if {@code button} is null
         */
        public Builder button(int slot, MenuButton button) {
            if (slot < 0 || slot > 8) throw new IllegalArgumentException("button slot must be 0..8");
            if (buttons.putIfAbsent(slot, Objects.requireNonNull(button)) != null)
                throw new IllegalArgumentException("Duplicate button slot " + slot);
            return this;
        }
        /**
         * Enables previous and next buttons at columns 0 and 8. They are hidden
         * for a single page and disabled at the corresponding boundary.
         * @return this builder
         */
        public Builder pageButtons() { pageButtons = true; return this; }
        /**
         * Overrides a menu slot's coordinates relative to the screen origin.
         * Grid slots come first, followed by the 36 player inventory slots.
         * @param slot zero-based menu slot index
         * @param x horizontal coordinate
         * @param y vertical coordinate
         * @return this builder
         * @throws IllegalArgumentException if {@code slot} is negative
         */
        public Builder slotPosition(int slot, int x, int y) {
            if (slot < 0) throw new IllegalArgumentException("slot must be nonnegative");
            positions.put(slot, new SlotPosition(x, y));
            return this;
        }
        /**
         * Enables the built-in close button at column 7.
         * @return this builder
         */
        public Builder closeButton() { closeButton = true; return this; }
        /**
         * Sets the default policy, used when an owner has no override.
         * @param policy default death policy
         * @return this builder
         * @throws NullPointerException if {@code policy} is null
         */
        public Builder onDeath(DeathPolicy policy) { deathPolicy = Objects.requireNonNull(policy); return this; }
        /** @return this builder after setting the default policy to {@link DeathPolicy#KEEP} */
        public Builder keepOnDeath() { return onDeath(DeathPolicy.KEEP); }
        /**
         * Makes player deaths retain contents when the vanilla
         * {@code keepInventory} gamerule is enabled.
         * @return this builder
         */
        public Builder respectKeepInventory() { respectKeepInventory = true; return this; }

        /**
         * Sets the default number of unlocked slots for new owners. The default is all slots unlocked.
         * @param count number of unlocked slots, from 0 through {@link #slots()}
         * @return this builder
         * @throws IllegalArgumentException if the count is negative or exceeds the total slot count
         */
        public Builder defaultUnlockedSlots(int count) {
            if (count < 0 || count > slots) throw new IllegalArgumentException("default unlocked slots must be 0.." + slots);
            return this;
        }

        /**
         * Builds and registers the definition and its persistent attachment.
         * If no capacity was specified, it defaults to {@code rows * 9}.
         *
         * @return the registered definition
         * @throws IllegalStateException if button rows, button positions, or
         *         slot coordinates are inconsistent
         * @throws IllegalArgumentException if the definition ID is invalid or
         *         duplicate, or the page count exceeds the synchronization limit
         */
        public RPGInventoryDef build() {
            int size = slots == -1 ? rows * 9 : slots;
            if (buttonRow == null && (pageButtons || closeButton || !buttons.isEmpty()))
                throw new IllegalStateException("Buttons require a button row");
            if (buttonRow != null && rows < 2) throw new IllegalStateException("Button row requires at least two rows");
            if (pageButtons && (buttons.containsKey(0) || buttons.containsKey(8)))
                throw new IllegalStateException("Page buttons use slots 0 and 8");
            if (closeButton && buttons.containsKey(7)) throw new IllegalStateException("Close button uses slot 7");
            if (positions.keySet().stream().anyMatch(slot -> slot >= rows * 9 + 36))
                throw new IllegalStateException("Slot position is outside the menu");
            int pageSize = (rows - (buttonRow == null ? 0 : 1)) * 9;
            if (1L + (size - 1L) / pageSize > Short.MAX_VALUE)
                throw new IllegalArgumentException("Too many pages for menu data synchronization");
            Identifier id = Identifier.fromNamespaceAndPath(reg.getNamespace(), name);
            if (ALL.containsKey(id)) throw new IllegalArgumentException("Duplicate inventory definition " + id);
            Predicate<ItemStack> f = filter;
            RPGDataKey<RPGInventory> key = RPGData.createSerializable(reg, name,
                    () -> new RPGInventory(size, f), AttachmentType.Builder::copyOnDeath);
            RPGInventoryDef def = new RPGInventoryDef(this, key, size);
            ALL.put(id, def);
            init();
            return def;
        }
    }
}
