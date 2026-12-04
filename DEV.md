To seperate apis:

pub interface in api.**
<name>Impl in subpackage
user facing types in api.**

## Playable RPG mob example

Run a development client or server (without `-PnoDev`), enter survival mode,
and use `/rpgdev hunter` to spawn a husk that follows and attacks nearby
players. It has 300 custom health and deals 25 custom damage per attack
(37.5 while on fire, demonstrating a dynamic mob stat modifier).
The development player pool starts at 200 health, and the vanilla health bar
shows the same percentage. Use `/rpgdev health` to inspect the pool and
`/rpgdev heal` to refill it.

`DevMobExample` demonstrates the consumer-owned player pool, damage handler,
healing listener, stat definitions, mob configuration, and attack goal.
The example enables the global player health override in development, so all
accepted player damage is handled by this pool. Non-RPG damage sources,
including player attacks against the hunter, are ignored by default. It is
intentionally in-memory: the
exact pool is not persisted across reconnects or server restarts, and a
respawn starts a new pool. Production consumers must implement their own
persistence and death/healing policies.
