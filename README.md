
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

# RPG inventories

Inventory definitions must be registered during common initialization on both
physical sides, and their attachment registry must be registered on the mod
event bus. Unlike `ChestGui`, these menus use a modded menu type and require
the mod on the client.

```java
import net.lunewatch.rpg.api.data.RPGData;
import net.lunewatch.rpg.api.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

var DATA = RPGData.registry("mymod"); // Register DATA on your mod event bus.
var BANK = RPGInventoryDef.builder(DATA, "bank")
        .slots(120).screen(ScreenKind.CHEST).rows(6)
        .buttonRow(Row.BOTTOM).pageButtons().closeButton()
        .button(4, MenuButton.of(() -> new ItemStack(Items.COMPASS), (player, click) -> {
            // Invoke your mod's inventory action.
        }))
        .onDeath(DeathPolicy.KEEP).respectKeepInventory()
        .build();

// On the server thread:
BANK.open(player);              // Or BANK.open(viewer, livingEntity).
ItemStack remaining = BANK.get(player).insert(stack);
BANK.setDeathPolicy(player, DeathPolicy.DROP);
BANK.setDeathPolicy(player, null); // Remove the override.
BANK.get(player).setUnlockedSlots(30);
```

`.slots` sets the storage capacity independently of the visible chest rows;
omitting it defaults to `rows * 9`. A button row requires at least two rows.
Button positions are zero-based within that row: page buttons use 0 and 8,
the close button uses 7, and other slots can be assigned with `.button`.
Use an icon supplier when building definitions during mod construction, before
item components are bound.
Page buttons disappear for a single page and are disabled at the boundaries.
Shift-click inserts into the entire inventory, including hidden pages.

Each owner's inventory persists its unlocked-slot count, which defaults to the
full capacity. `setUnlockedSlots(n)` unlocks the first `n` storage slots;
remaining slots display an unnamed gray stained glass pane and cannot be used
through the menu or `insert`. Unused grid positions beyond the inventory's
capacity show the same pane. Reducing the count does not delete existing
contents: they are hidden until unlocked again. Direct container access and
the `count` and `consume` helpers still include locked slots, so mods can
manage their contents explicitly.

`DROP` is the default death policy, `KEEP` retains contents for respawning
players, and `DESTROY` clears them. Overrides are per owner and definition.
`.respectKeepInventory()` treats `DROP` and `DESTROY` as `KEEP` for players
when the vanilla gamerule is enabled. Contents also survive dimension changes.
An open inventory closes when its owner dies, leaves the viewer's dimension, or
is at least eight blocks away. Definition filters are enforced on the server.

For custom screens, use `ScreenKind.custom(id)` in the definition and register
the same id with `RPGScreens.register(id, factory)` on the physical client.
Factories return an `AbstractContainerScreen<RPGInventoryMenu>`. Menu slot
coordinates can be overridden with `.slotPosition(menuSlot, x, y)`; the chest
grid comes first, followed by the 36 player slots. `menu.page()` is zero-based
and `menu.pageCount()` gives the synchronized count. Screens can send the
standard inventory-button packet using `menu.containerId` and the row's
button id (`RPGInventoryMenu.PREVIOUS_PAGE`, `NEXT_PAGE`, `CLOSE`, or a custom
button slot). Actions run on the server after packet processing.

# RPGEngine currencies

Register currency definitions during common mod initialization on both physical
sides. Each registered currency is available to every player with its registered
starting balance, including currencies registered after a player was saved.

```java
import net.lunewatch.rpg.api.currency.*;
import net.minecraft.resources.Identifier;

CurrencyRegistry currencies = new CurrencyRegistry("mymod");
currencies.register("gold", new Currency("Gold", "", " gold", 0.0));
// Negative balances are allowed; fractional balances are not.
currencies.register("tokens", new Currency("Tokens", "", " tokens", 10.0, true, true));

Identifier gold = Identifier.fromNamespaceAndPath("mymod", "gold");
// On the logical server's game thread:
PlayerCurrencyHandler.add(player, gold, 12.5);
PlayerCurrencyHandler.subtract(player, gold, 2.0);
PlayerCurrencyHandler.setValue(player, gold, 20.0);
double balance = PlayerCurrencyHandler.value(player, gold).orElseThrow();
```

By default balances must be finite and nonnegative; the two optional flags are
`allowNegative` and `wholeOnly`. Mutations reject invalid amounts, unknown
currencies, and client-side calls. Amounts and balances are Java `double` values,
so decimal arithmetic is subject to floating-point rounding; they are not a
fixed-point monetary representation. `value` returns empty for unregistered
currencies and on the client until the owner's snapshot arrives. Balances are
saved, survive death, and synchronize only to their owning player. Register the
same definitions on client and server, and do not change a currency's rules in
ways that invalidate existing balances without migrating them.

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

# RPG mobs

RPG mobs wrap existing vanilla or modded living entities, including your own
entity types. Register each definition on both physical sides during mod
initialization, using stable, unique IDs. Define the health and attack stats
with ranges large enough for your game; vanilla health and attack attributes
are not the RPG values.

```java
import net.lunewatch.rpg.api.mob.MobNameTag;
import net.lunewatch.rpg.api.mob.RpgMobType;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.lunewatch.rpg.api.mob.MobStat;
import net.lunewatch.rpg.api.mob.MobStatChange;
import net.lunewatch.rpg.api.mob.MobStatOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;

MobStat maxHealth = new MobStat(Identifier.fromNamespaceAndPath("mymod", "mob_health"), 20, 0, 1.0e100);
MobStat attack = new MobStat(Identifier.fromNamespaceAndPath("mymod", "mob_attack"), 1, 0, 1.0e100);
MobStat armor = new MobStat(Identifier.fromNamespaceAndPath("mymod", "mob_armor"), 0, 0, 1.0e100);

RpgMobType guardian = RpgMobType.builder(
        Identifier.fromNamespaceAndPath("mymod", "guardian"),
        EntityType.ZOMBIE, maxHealth, attack)
    .baseStat(maxHealth, 1000)
    .baseStat(attack, 25)
    .baseStat(armor, 10)
    .stats((entity, changes) -> {
        if (entity.isOnFire()) {
            changes.accept(new MobStatChange(attack, MobStatOperation.MULTIPLY, 1.5));
        }
    })
    .nameTag(MobNameTag.healthBar(Component.literal("Guardian"), 10)) // always visible, refreshes with health
    .goals(true, mob -> {
        mob.goalSelector.addGoal(2, new RandomStrollGoal(mob, 1.0));
        // Add your attack and target goals here.
    })
    .build();
RpgMobs.register(guardian);

// On the server thread:
// Per-entity stats live in the mob attachment: override template bases at spawn or later.
// RpgMobs.spawn(level, pos, guardian, Map.of(HEALTH, 80.0));  RpgMobs.setBaseStat(mob, HEALTH, 80);
RpgMobs.spawn(level, pos, guardian).ifPresent(mob -> {
    double current = RpgMobs.health(mob);
    double mobArmor = RpgMobs.stat(mob, armor);
    RpgMobs.heal(mob, 50);
});
// Or attach a registered type to an existing matching living entity:
RpgMobs.wrap(existingZombie, guardian);
```

`MobStat` definitions and `baseStat` values belong to the separate mob stat
handler; they do not register with or use the player stat engine. `baseStat`
also declares any extra stat on that mob type. `stats(...)` supplies per-entity
modifiers; persist its inputs in your own attachment if needed. The provider
runs on every mob stat read, so no invalidation is required. Its callback must
be side-effect-free, cannot retain the collector, and cannot recursively query
the same mob's stats. Player stat providers and item modifiers do not affect
mob stats. The formula is `(base + sum(ADD)) * product(MULTIPLY) *
(1 + sum(ADDITIVE_MULTIPLY - 1))`, clamped to the stat's fixed bounds.
The effective health stat must remain positive.
Current health and the type ID are persisted independently as doubles. A
reduced maximum clamps current health on the next health read, damage, or heal;
an increased maximum does not automatically heal. Definitions must remain
registered across reloads, or loading the affected mobs fails explicitly.

The pool is used regardless of the player `HealthOverride` setting. Vanilla
health is only used as a lifecycle marker, set to zero on a lethal hit so
Minecraft handles death, loot, and death protection. Direct calls to
`setHealth`, entity-specific damage overrides that bypass NeoForge's incoming
damage event, and other mods that replace the damage/death pipeline can bypass
this integration. The pool is server-only; synchronize a separate display if
clients need the numeric value. Vanilla healing is redirected to the pool;
use `RpgMobs.heal` for double precision.

`goals(true, ...)` clears both vanilla goal selectors and installs your goals;
`false` adds to them. The callback runs when the entity is wrapped or loaded,
so keep it repeatable. Some mobs use brain behaviors or hard-coded AI instead of
goal selectors: use `setup(entity -> ...)` to configure their brain or custom
AI explicitly. A custom name is optional, accepts a full Minecraft `Component`,
and its visibility is configurable.

Register a global `DamageCalculator` provider during initialization. Its
current default multiplies the base damage by four. For damage attributed to an RPG
mob, the provider receives its effective attack stat, the attacker, and the
target; the returned finite, nonnegative double is applied to an RPG mob pool
or delivered to the player health override. The provider also applies to
projectiles and other damage whose causing entity is the RPG mob, not just
melee. Use `RpgMobs.attack(attacker, target)` in custom goals, or pass a
`DamageSource` attributed to the attacker for special attacks. For players,
`RpgMobs.attackPlayer(attacker, player)` returns whether damage was delivered
and calls the provider once. With the player health override enabled it
delivers damage directly, bypassing vanilla's incoming-damage event and
cooldown; it checks player invulnerability but consumers must implement any
additional attack validation or cooldowns. Vanilla mob
attacks that reach the incoming-damage event are routed through the same
provider. Vanilla damage invulnerability frames do not limit hits to RPG mob
pools. Minecraft's invulnerability checks, source immunities, and mod event
cancellation still apply to attacks through the incoming-damage event.

By default, both RPG mob pools and overridden player health ignore incoming
damage unless its causing entity is an RPG mob. This includes vanilla player
attacks, falls, fire, and environmental damage. Consumers can explicitly allow
additional incoming sources with
`HealthOverride.registerAdditionalDamageSources((target, source) -> ...)`;
such sources use the incoming vanilla damage amount rather than the mob damage
provider. This filter applies to both pools, even if the player override is off.

When `HealthOverride.enable()` is active, register a
`HealthOverride.registerDamageHandler((player, source, damage) -> ...)` callback
to apply the calculated double to your player pool. If no handler is registered,
the legacy `StatDamageEvent.onDamage` is posted instead; use `getExactDamage()`
for double precision. The older `getDamage()` returns a float and can overflow.
Without that override,
player and other non-RPG targets use vanilla damage handling and its float
range; values above that range are rejected. This API does not create a player
health pool. `HealthOverride.syncHealthBar(player, current, maximum)` maps a
consumer-owned pool to the vanilla health bar; the consumer remains responsible
for handling death and damage cooldowns.

## Complete mob and player health example

The following consumer-side example defines a husk that finds and attacks
survival players. Call `ExampleRpgMobs.register()` once from your mod's common
constructor on both physical sides. Call `spawn(level, pos)` on the server
thread, for example from your command or ability. Supply your own registered
`EntityType` in place of `EntityType.HUSK` to wrap a modded mob. The damage
provider and player health handler are process-wide; registering either replaces
the previous one, so coordinate registration with other mods. RPGEngine's own
development entry point also registers these; use the production library build
when trying this example in a consuming mod.

```java
import java.util.Map;
import java.util.WeakHashMap;
import net.lunewatch.rpg.api.damage.DamageCalculator;
import net.lunewatch.rpg.api.health.HealthOverride;
import net.lunewatch.rpg.api.mob.MobNameTag;
import net.lunewatch.rpg.api.mob.RpgMobType;
import net.lunewatch.rpg.api.mob.RpgMobs;
import net.lunewatch.rpg.api.mob.MobStat;
import net.lunewatch.rpg.api.stat.NumericStat;
import net.lunewatch.rpg.api.stat.StatRegistry;
import net.lunewatch.rpg.api.stat.Stats;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

public final class ExampleRpgMobs {
    private static final StatRegistry STATS = new StatRegistry("mymod");
    private static final NumericStat PLAYER_MAX =
            STATS.register("player_max_health", 200, 1, 1.0e9);
    private static final MobStat MOB_MAX = new MobStat(
            Identifier.fromNamespaceAndPath("mymod", "mob_max_health"), 100, 1, 1.0e9);
    private static final MobStat ATTACK = new MobStat(
            Identifier.fromNamespaceAndPath("mymod", "mob_attack"), 10, 0, 1.0e9);

    // Illustrative only: replace with your persisted player data in production.
    private static final Map<ServerPlayer, Double> HEALTH = new WeakHashMap<>();

    public static final RpgMobType HUNTER = RpgMobType.builder(
            Identifier.fromNamespaceAndPath("mymod", "hunter"),
            EntityType.HUSK, MOB_MAX, ATTACK)
        .baseStat(MOB_MAX, 300)
        .baseStat(ATTACK, 25)
        .nameTag(MobNameTag.healthBar(Component.literal("Hunter"), 10))
        .goals(true, mob -> {
            PathfinderMob hunter = (PathfinderMob) mob; // HUSK is a PathfinderMob.
            hunter.targetSelector.addGoal(1,
                    new NearestAttackableTargetGoal<>(hunter, Player.class, true));
            hunter.goalSelector.addGoal(1, new MeleeAttackGoal(hunter, 1.2, true) {
                @Override
                protected void checkAndPerformAttack(LivingEntity target) {
                    if (target instanceof ServerPlayer player && canPerformAttack(target)) {
                        resetAttackCooldown();
                        mob.swing(InteractionHand.MAIN_HAND);
                        RpgMobs.attackPlayer(mob, player);
                    }
                }
            });
        })
        .build();

    private ExampleRpgMobs() {}

    public static void register() {
        RpgMobs.register(HUNTER);
        // Explicitly select a formula; this replaces the global provider.
        DamageCalculator.registerProvider((attacker, target, base) -> base);
        HealthOverride.registerDamageHandler(ExampleRpgMobs::damagePlayer);
        HealthOverride.enable();
    }

    public static void spawn(ServerLevel level, BlockPos pos) {
        RpgMobs.spawn(level, pos, HUNTER).ifPresent(mob -> {
            double current = RpgMobs.health(mob);
            double maximum = RpgMobs.maxHealth(mob);
            // Store or display current / maximum if desired.
        });
    }

    private static double maxHealth(ServerPlayer player) {
        return Stats.engine().get(player, PLAYER_MAX);
    }

    private static double health(ServerPlayer player, double maximum) {
        return Math.min(maximum, HEALTH.computeIfAbsent(player,
                p -> maximum * (p.getHealth() / p.getMaxHealth())));
    }

    private static void damagePlayer(ServerPlayer player, DamageSource source, double damage) {
        double maximum = maxHealth(player);
        double remaining = Math.max(0, health(player, maximum) - damage);
        HEALTH.put(player, remaining);
        player.getCombatTracker().recordDamage(source, (float) Math.min(damage, Float.MAX_VALUE));
        if (source.getEntity() instanceof LivingEntity attacker) {
            player.setLastHurtByMob(attacker);
        }
        HealthOverride.syncHealthBar(player, remaining, maximum);
        if (remaining == 0) player.die(source);
    }

    public static void healPlayer(ServerPlayer player, double amount) {
        if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid healing");
        double maximum = maxHealth(player);
        double current = health(player, maximum);
        if (current <= 0 || !player.isAlive()) return;
        double healed = current + Math.min(amount, maximum - current);
        HEALTH.put(player, healed);
        HealthOverride.syncHealthBar(player, healed, maximum);
    }
}
```

The example's pool is not persisted; reconnecting or respawning creates a new
entry. A real consumer should persist player health, handle respawn and
maximum-stat changes, and decide whether to redirect vanilla healing via
`LivingHealEvent`. It should also implement its own damage cooldowns, death
protection, and any source-specific policy it needs. `syncHealthBar` only
updates vanilla health; it does not apply damage or manage death.

To let player attacks damage RPG mobs while still ignoring environmental
damage, add this during initialization:

```java
HealthOverride.registerAdditionalDamageSources((target, source) ->
        RpgMobs.type(target).isPresent() && source.getEntity() instanceof Player);
```

This filter affects both custom pool types. It uses incoming vanilla damage,
not the RPG mob damage provider. For per-mob dynamic stats, add a `.stats(...)`
provider to the definition and store its inputs in your own attachment. The repository's
`dev/DevMobExample.java` provides another working example and `/rpgdev hunter`
spawns it in a development environment.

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
