
# RPGEngine chest GUIs

Chest GUIs provide server-authoritative, vanilla chest-style menus. No menu
type, screen, packet, or client registration is needed. A definition can be
reused for multiple players; each opening has independent display items and
actions.

```java
import net.lunewatch.rpg.api.gui.ChestGui;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

ChestGui menu = ChestGui.builder(Component.literal("Travel"), 3)
        .fill(new ItemStack(Items.GRAY_STAINED_GLASS_PANE))
        .slot(13, new ItemStack(Items.COMPASS), click -> {
            if (click.input() == ContainerInput.PICKUP && click.button() == 0) {
                click.gui().close();
                // Invoke your mod's travel function with click.player().
            }
        })
        .slot(22, new ItemStack(Items.BARRIER), click -> click.gui().close())
        .onClose(gui -> {
            // Release any state your mod associated with this session.
        })
        .build();

// From the server thread, for a ServerPlayer:
menu.open(player).ifPresent(gui -> {
    // Customize this viewer's session without changing the definition.
    gui.set(11, new ItemStack(Items.EMERALD), click -> {
        // Call your mod's functions, update slots, or open another ChestGui.
        click.gui().set(11, new ItemStack(Items.DIAMOND));
        click.gui().refresh();
    });
    gui.refresh();
});
```

Rows range from 1 to 6, with nine zero-based slots per row. Items are copied
when configured and when read from a session; set a new item to change a slot.
Use normal item components for names, lore, models, and other visual details.
`fill` creates decorations, and later `slot` calls replace them. The
`ChestGuiSession` supports setting, clearing, reading and refreshing slots,
checking whether it is open, and closing it. Opening returns an empty
`Optional` if Minecraft refuses the menu.

All API calls and callbacks run on the server thread. Click callbacks receive
the player, slot, Minecraft `ContainerInput`, and raw button number; filter
these if an action should only respond to specific clicks. Drag/quick-craft
does not invoke actions. Spectators cannot invoke actions. Clicks and close
callbacks are queued until after Minecraft finishes processing the current
packet; a queued click is discarded if its menu closes, its slot is replaced,
or its viewer disconnects or becomes a spectator. A close callback runs once
when another menu replaces this one, or on logout or player cloning. It
receives a closed session and should not assume it is still the player's
current menu. To prevent unwanted menu replacement, check the player's current
menu before opening another menu from a close callback. Callbacks queued as the
server stops may not run.

GUI items are display-only and are never given to the player. The player
inventory and cursor are also read-only while the GUI is open; this is a menu
API, not an item storage or trading inventory. Client-side click prediction
is corrected by vanilla container synchronization. Use separate menus and
callbacks to implement navigation, pagination, confirmation, and other actions.

# RPGEngine numeric stats

The stat system derives numeric values from registered providers. Definitions
have one shared default, minimum, and maximum; the engine does not store a
separate base stat for each entity. The number of definitions is not fixed and
50 or more stats are supported. Non-numeric stats are not implemented.

## Defining and providing a stat

Register definitions and providers during common mod initialization, on both
physical sides. Numeric definitions require no consumer codec or attachment:

```java
import net.lunewatch.rpg.api.stat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

public final class MyStats {
    private static final StatRegistry STATS = new StatRegistry("mymod");
    public static final NumericStat STRENGTH =
            STATS.register("strength", 10, 0, 100);
    public static final NumericStat SECRET =
            STATS.register("secret", 0, -100, 100, NumericStat.Visibility.SERVER_ONLY);
    public static final Identifier LEVEL_PROVIDER =
            Identifier.fromNamespaceAndPath("mymod", "level");

    public static void registerProviders() {
        Stats.engine().registerProvider(LEVEL_PROVIDER, (entity, changes) -> {
            if (entity instanceof Player player) {
                int level = MyLevelData.get(player).level(); // your mod's data
                changes.add(STRENGTH, StatOperation.ADD, level * 2);
                changes.add(STRENGTH, StatTarget.MAX, StatOperation.ADD, level * 5);
            }
        });
    }
}
```

Call `MyStats.registerProviders()` once from the mod's common constructor,
after loading its stat definitions. IDs must be unique. Registration order does
not affect provider order: providers are visited by ascending priority, then
identifier. Providers run on the server and must be side-effect-free, must not
recursively query or invalidate the same entity's stats, and should not retain
the collector. Each invocation replaces all previous changes from that provider
for the entity. Invalid, non-finite, or unregistered changes fail the rebuild;
the previous snapshot is retained and the error identifies the provider.

On the server thread, read and invalidate as follows:

```java
double strength = Stats.engine().get(player, MyStats.STRENGTH);
StatValue state = Stats.engine().getState(player, MyStats.STRENGTH);
double minimum = state.min();
double maximum = state.max();

// After changing data read by LEVEL_PROVIDER:
Stats.engine().invalidateProvider(player, MyStats.LEVEL_PROVIDER);
// Or invalidate all providers for this entity:
Stats.engine().invalidate(player);
```

Call invalidation after every input change, including timed-effect expiry.
Until invalidated, cached values can be stale. Changes are coalesced and
recomputed on the next server read or server tick. The built-in item provider
is registered automatically and supports all equipment slots on living
entities. Minecraft detects equipment and component changes during entity
ticks; if an immediate same-tick result is needed, or equipment is changed and
restored between ticks, explicitly invalidate `ItemStatProvider.ID`.

## Operations and dynamic bounds

Providers can target `VALUE` (the default), `MIN`, or `MAX`. Each target starts
at its definition value and uses the same fixed formula:

```text
(definition + sum(ADD)) * product(MULTIPLY) * (1 + sum(ADDITIVE_MULTIPLY - 1))
```

For example, additive multiplier factors `1.2` and `1.3` combine to `1.5`,
while ordinary multipliers combine to `1.56`. Negative and zero multipliers
are supported. The resulting value is clamped to the resolved bounds. All
inputs and results must be finite, and the resolved minimum must not exceed the
resolved maximum; invalid calculations fail rather than being silently
corrected. `StatChangeEvent` fires on the server after an initialized value or
its bounds change, not for the first snapshot or unchanged results.

Item modifiers can target bounds too:

```java
import net.lunewatch.rpg.api.item.ItemStatMods;
import net.lunewatch.rpg.api.item.StatMod;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

StatMod maxBonus = StatMod.of(MyStats.STRENGTH.id(),
        Component.literal("Strength"), 20).withTarget(StatTarget.MAX);
ItemStatMods.set(stack, ItemStatMods.worn(EquipmentSlot.CHEST, maxBonus));
```

For an already-equipped stack, invalidate `ItemStatProvider.ID` after this
change if the updated value is needed immediately.

## Clients, persistence, and migration

Stats default to `BOTH`: the server sends the effective value and resolved
bounds to the entity's tracking clients and, for players, the owner. Use
`SERVER_ONLY` for values that must not be sent to clients. On the client
thread, `getClient(entity, stat)` and `getClientState(entity, stat)` return
empty until a snapshot arrives, and are always empty for server-only stats.
Full snapshots are sent when values or bounds change; NeoForge synchronizes
existing attachments to new tracking clients. The cache and snapshots are
transient and are not saved.

For example, client UI code can distinguish an unavailable snapshot from a
valid value of zero:

```java
Stats.engine().getClientState(player, MyStats.STRENGTH).ifPresent(state -> {
    // Display state.value(), state.min(), and state.max().
});
```

Providers own their inputs. Mods must persist and synchronize their own
progression or structured state as appropriate, and invalidate their provider
when it changes. Numeric definitions require no codec; custom non-numeric data
may still need one for the consumer's own persistence or networking.

Installation information
=======

This template repository can be directly cloned to get you started with a new
mod. Simply create a new repository cloned from this one, by following the
instructions provided by [GitHub](https://docs.github.com/en/repositories/creating-and-managing-repositories/creating-a-repository-from-a-template).

Once you have your clone, simply open the repository in the IDE of your choice. The usual recommendation for an IDE is either IntelliJ IDEA or Eclipse.

If at any point you are missing libraries in your IDE, or you've run into problems you can
run `gradlew --refresh-dependencies` to refresh the local cache. `gradlew clean` to reset everything 
{this does not affect your code} and then start the process again.

Mapping Names:
============
By default, the MDK is configured to use the official mapping names from Mojang for methods and fields 
in the Minecraft codebase. These names are covered by a specific license. All modders should be aware of this
license. For the latest license text, refer to the mapping file itself, or the reference copy here:
https://github.com/NeoForged/NeoForm/blob/main/Mojang.md

Additional Resources: 
==========
Community Documentation: https://docs.neoforged.net/  
NeoForged Discord: https://discord.neoforged.net/
