    package net.lunewatch.rpg.dev;

    import java.util.function.Function;
    import java.util.function.Supplier;


    import net.lunewatch.rpg.RPGEngine;
    import net.lunewatch.rpg.dev.items.Testitem;
    import net.minecraft.core.registries.Registries;
    import net.minecraft.resources.ResourceKey;
    import net.minecraft.world.item.Item;
    import net.neoforged.neoforge.registries.DeferredItem;
    import net.neoforged.neoforge.registries.DeferredRegister;

    /**
     * All items. Every item goes through item(), so each new item is one line, and you can
     * add your own preset helpers (weapon(), consumable()...) that call it.
     *
     * <pre>
     * Plain item:
     *      public static final DeferredItem&lt;Item&gt; RUBY = simple("ruby");
     *
     * With properties (always a Supplier, see below):
     *      public static final DeferredItem&lt;Item&gt; POTION = simple("potion", () -> new Item.Properties().stacksTo(16));
     *
     * Custom item class:
     *      public static final DeferredItem&lt;MyItem&gt; WAND = item("wand", MyItem::new, Item.Properties::new);
     *
     * With default data components:
     *      public static final DeferredItem&lt;Item&gt; SWORD = item("sword", Item::new, () -> new Item.Properties()
     *              .stacksTo(1)
     *              .component(ModDataComponents.LEVEL.get(), new Level(1)));
     *
     * Block items are registered by ModBlocks, not here. Register this class via
     * ITEMS.register(modBus) in your mod constructor. For the creative tab, ITEMS.getEntries()
     * lists every registered item.
     * </pre>
     *
     * Why a Supplier for properties: component .get() calls only work after registration starts,
     * so properties must be built lazily or you get a crash on startup.
     */
    public final class ModItems {
        private ModItems() {}

        public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RPGEngine.MODID);
        // ---------------------------------------------

        public static final DeferredItem<Testitem> TEST_ITEM =
            item("test_item", Testitem::new, () -> new Item.Properties().stacksTo(1));

        // ---------------------------------------------

        /** Core helper. Sets the registry id on the properties, which items require. */
        public static <I extends Item> DeferredItem<I> item(
                String name, Function<Item.Properties, I> factory, Supplier<Item.Properties> props) {
            return ITEMS.register(name, id ->
                    factory.apply(props.get().setId(ResourceKey.create(Registries.ITEM, id))));
        }

        /** Plain item with default properties. */
        public static DeferredItem<Item> simple(String name) {
            return item(name, Item::new, Item.Properties::new);
        }

        /** Plain item with custom properties. */
        public static DeferredItem<Item> simple(String name, Supplier<Item.Properties> props) {
            return item(name, Item::new, props);
        }
    }