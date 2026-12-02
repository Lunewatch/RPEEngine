# Provider-driven stat system: implementation plan

> **Historical plan:** implementation proceeded with the user's subsequent
> decisions. See [README.md](README.md) for the current API and behavior.
> In particular, only ADD, MULTIPLY, and ADDITIVE_MULTIPLY are supported;
> providers can adjust minimums and maximums; snapshots are full rather than
> delta updates; and reset has been removed.

The sections below record the original proposal and may differ from the
implemented system.

## Goal and scope

Replace the current attachment/binding-based stat API with a numeric stat system
that supports 40 or more stats and is straightforward for other mods to use.
Every effective value is derived from a registered stat definition and a list
of changes produced by registered providers. There is no separately stored
per-entity base value for every stat.

The project is still in 0.0.x, so this is a breaking replacement: remove the
old stat API rather than keeping compatibility wrappers or automatically
migrating its attachments. Other mods will need to update their code and handle
any old saved data they want to preserve. Do not delete world files.

This plan concerns numeric stats. Structured state such as current mana,
inventories, and skill trees remains owned and persisted by the consumer mod;
it can supply numeric changes through a provider. The existing health override
is a separate system and is not redesigned as part of this work.

## Proposed consumer API

Names and signatures below illustrate the intended ergonomics; final names can
follow the project's API conventions during implementation.

```java
// During mod initialization; namespace comes from the registry.
public static final NumericStat STRENGTH =
    MY_STATS.register("strength", 0.0, 0.0, 1000.0);

// Register once during initialization.
Stats.engine().registerProvider(MY_PROVIDER_ID, (entity, changes) -> {
    if (entity instanceof Player player) {
        int level = MyLevelData.get(player).level();
        changes.add(STRENGTH, Operation.ADD, level * 2.0);
    }
});

double strength = Stats.engine().get(player, STRENGTH);

// Call after a change to state read by this provider.
Stats.engine().invalidateProvider(player, MY_PROVIDER_ID);
```

Defining a numeric stat requires no consumer-written codec, attachment,
record, or setter. A stat definition holds its namespaced identifier, default
value, and optional bounds. The default is a single shared starting value for
the definition, not an additional per-entity stat. An additive-only stat can
use `0`; a factor-like stat can use `1`.

The provider interface emits changes into a collector rather than requiring an
allocated list on every call. Consumers can emit multiple changes for the same
stat. Provider IDs identify the owning source; optional sub-source IDs can
distinguish individual items or effects for diagnostics.

## Calculation contract

1. Start with the definition's default value.
2. Sum `ADD` changes and add them to the default.
3. Multiply by the product of `MULTIPLY` factors.
4. Multiply by `1 + sum(factor - 1)` for `ADDITIVE_MULTIPLY`.
5. Divide by the product of `DIVIDE` factors.
6. Divide by `1 + sum(factor - 1)` for `ADDITIVE_DIVIDE`.
7. Clamp the final result to the stat definition's bounds.

This preserves the existing operation names and intended factor conventions.
An empty set of changes returns the definition's default. Require finite
definition values and modifier amounts; reject nonpositive divisor factors,
nonpositive additive-divide pools, and any non-finite intermediate or final
result with a descriptive error. Validate bounds and duplicate IDs at
registration. Document whether other negative factors are permitted before
implementation; do not silently substitute values for invalid calculations.

Providers are evaluated in a stable order by priority and then provider ID;
changes within a provider retain their emitted order. Priority controls
collection order, not a separate override operation. Calculation order is
fixed as above, including the floating-point accumulation order.

## Ownership, cache, and updates

- The server is authoritative. Providers read current entity or mod state and
  must be deterministic, side-effect-free, and not recursively query the same
  stat sheet. Persistent or timed inputs belong to the providing mod; the
  engine does not save computed values as authoritative data.
- Maintain a transient per-entity cache of provider contributions and effective
  values. A first read computes a complete snapshot. Refreshing a provider
  replaces its entire prior contribution set, including changes it no longer
  emits. Recompute the union of affected stats; an all-provider invalidation
  rebuilds the whole snapshot.
- Expose explicit provider-level and entity-wide invalidation. Invalidation
  marks data dirty and the next read or scheduled server flush rebuilds it;
  repeated invalidations are coalesced. The flush is needed so subscribed
  clients receive updates even if no server code reads the stat.
- Provider authors must invalidate after changing their inputs. Time-varying
  effects must invalidate on their own schedule or expiry; changing data
  without invalidation can leave a stale value. Document this requirement and
  provide a full-refresh escape hatch, rather than assuming every change is
  detectable by the engine.
- Wire built-in equipment invalidation to the relevant NeoForge equipment
  events, including changes to stat data on an equipped stack. Verify the
  available event coverage for in-place stack/component changes; where events
  are insufficient, provide an explicit invalidation hook and document it.
- Cache by entity lifetime, not a permanent global UUID-to-value map. Handle
  login, logout, death/respawn, entity removal, dimension transitions, and
  server shutdown without retaining stale entities or duplicate listeners.
  Support non-player `LivingEntity` instances as well as players.
- Guard against reentrant recalculation and provider failures. Surface provider
  ID and entity context in errors; do not publish a partially rebuilt cache as
  a successful snapshot.

## Networking and persistence

- Sync effective numeric values from the authoritative server to clients using
  one engine-owned identifier-to-number encoding, not a codec per stat.
  Consumers do not need to register individual attachment codecs.
- Define visibility explicitly: send entity stat snapshots to the entity's
  tracking clients, including the owning player. Send a complete snapshot on
  initial tracking/login and changed values after a flush. Clear client caches
  on entity removal, world disconnect, or dimension change. Use entity
  identity and lifecycle checks so late packets cannot populate a replacement
  entity's cache.
- Client reads use the latest server snapshot; they do not independently run
  providers. Before the first snapshot, expose an explicit unavailable state
  rather than silently presenting a default as authoritative. Specify the
  public client read API accordingly.
- Do not persist the derived cache. Persistent changes, progression, and
  temporary-effect lifetime are stored by their owning providers or existing
  item components. The engine's generic network encoding is not a persistence
  mechanism for provider data.
- Validate unknown stat IDs, packet sizes, finite numbers, and registration
  mismatches. Do not silently drop malformed or unrecognized data; document
  the behavior when client and server definitions differ.

## Existing code migration

1. Replace `StatRegistry`, `StatType`, `StatSetter`, binding, `apply`, and the
   current `refresh` contract with numeric definitions, provider registration,
   effective-value reads, and invalidation. Remove the old API rather than
   retaining aliases.
2. Replace attachment-oriented `StatChangeEvent` with an effective-value change
   notification that reports the entity, stat, old value, and new value after a
   successful committed recalculation. Define initial-snapshot and no-change
   behavior. Do not permit a listener to mutate cached values behind providers.
3. Migrate `ItemStatMods`, `StatMod`, and the item provider to the new change
   model. Cover every supported equipment slot, including offhand and chest;
   work for non-player living entities. Register the built-in provider in
   production, remove debug messages, and decide the item component's saved
   format explicitly rather than assuming old item data can be decoded.
4. Replace the dev test attachment and tick-based binding example with a
   codec-free numeric stat, equipment modifier, and a second provider showing
   invalidation. Update the development command to read the effective value.
5. Remove or replace obsolete stat tick/reset handlers and the reset command.
   A generic reset cannot erase state owned by arbitrary providers; any reset
   capability must be explicitly supplied by those owners. Remove the
   stat-specific tick-interval configuration if nothing else uses it.
6. Keep health override behavior separate from this migration. Its current
   damage-cancellation behavior requires a custom damage handler; do not
   automatically enable it as a side effect of numeric stat registration.
7. Update consumer documentation with registration, modifiers, invalidation,
   client reads, persistence ownership, threading, and breaking-change notes.

## Implementation and verification phases

1. **Definitions and calculation:** implement registration, validation, change
   collection, and deterministic calculation as independently testable logic.
2. **Provider cache and lifecycle:** implement snapshot replacement,
   invalidation, coalescing, failure handling, and entity/server cleanup.
3. **Equipment integration:** migrate item modifiers and cover all supported
   slots, entities, and equipment/data-change paths.
4. **Synchronization:** implement full snapshots, deltas, late tracking,
   unavailable client reads, disconnect cleanup, and validation.
5. **Replace existing API and examples:** remove obsolete classes and call
   sites, migrate commands/dev examples, and document the new consumer API.
6. **Verify:** run targeted automated tests and relevant Gradle build/check
   tasks. Add NeoForge integration or game tests where pure unit tests cannot
   verify entity lifecycle, equipment events, or networking.

Minimum coverage:

- Zero changes, defaults, bounds, every operation and combination, multiple
  sources, invalid numbers/divisors, duplicate IDs, and deterministic ordering.
- At least 40 registered stats with multiple providers; verify one provider
  rebuild replaces removed contributions and invalidates only affected results.
- Changed equipment, offhand/chest, non-player entities, component updates,
  provider failures, and explicit invalidation of time-dependent inputs.
- Login, late tracking, respawn, dimension changes, logout, server restart,
  client snapshots/deltas, unknown IDs, and reads before the first snapshot.
- An example consumer registers and uses a numeric stat without supplying a
  codec; separately verify provider-owned persistent data survives reload.

## Decisions to confirm before implementation

- Confirm this complete breaking replacement and the proposed calculation
  formula, including the existing additive multiply/divide operations.
- Confirm tracking-client visibility for effective stats; some consumers may
  require owner-only or server-only values instead.
- Confirm whether negative multiplier factors should be supported or rejected.
- Confirm whether removing the existing generic reset command is acceptable,
  or whether providers should have an optional explicit reset contract.
