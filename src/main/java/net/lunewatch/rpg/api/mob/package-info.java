/**
 * RPG mobs: vanilla or modded entities that use their own custom health pool
 * and mob-only stats instead of vanilla attributes. Mob stats are separate
 * from the player stat engine.
 *
 * <h2>Building an RPG mob</h2>
 * <ol>
 *   <li><b>Declare stats</b> as {@link net.lunewatch.rpg.api.mob.MobStat} constants
 *       (id, default, min, max). Every type needs one for maximum health and one
 *       for attack damage; add others freely.</li>
 *   <li><b>Define a type once</b> with {@link net.lunewatch.rpg.api.mob.RpgMobType#builder}:
 *       <ul>
 *         <li>{@code baseStat(stat, value)}: template base values</li>
 *         <li>{@code stats(provider)}: dynamic modifiers ({@link net.lunewatch.rpg.api.mob.MobStatChange}),
 *             evaluated on every read, e.g. buffs while on fire</li>
 *         <li>{@code nameTag(...)} / {@code name(...)}: always-visible name or health bar
 *             ({@link net.lunewatch.rpg.api.mob.MobNameTag})</li>
 *         <li>{@code goals(replace, ...)}: AI; use {@link net.lunewatch.rpg.api.mob.RpgMeleeAttackGoal}
 *             for melee that uses the attack stat and damage provider</li>
 *         <li>{@code setup(...)}: anything else, e.g. brain-based AI</li>
 *       </ul></li>
 *   <li><b>Register it</b> with {@link net.lunewatch.rpg.api.mob.RpgMobs#register} during
 *       common initialization, on both sides, so saved mobs resolve after reload.</li>
 *   <li><b>Spawn</b> with {@link net.lunewatch.rpg.api.mob.RpgMobs#spawn}, optionally with
 *       per-entity base stat overrides, or wrap an existing entity with
 *       {@link net.lunewatch.rpg.api.mob.RpgMobs#wrap}.</li>
 *   <li><b>Damage provider</b>: register one with
 *       {@link net.lunewatch.rpg.api.damage.DamageCalculator#registerProvider}. Mob attacks
 *       use attack stat, then provider.</li>
 *   <li><b>Player health</b> (only if players should take RPG damage): use
 *       {@link net.lunewatch.rpg.api.health.PlayerHealthPool#install} or register your own
 *       {@link net.lunewatch.rpg.api.health.PlayerDamageHandler} and call
 *       {@link net.lunewatch.rpg.api.health.HealthOverride#enable}.</li>
 * </ol>
 *
 * <h2>Runtime behavior</h2>
 * <ul>
 *   <li>Per-entity state (type, current health, base stat overrides) is saved in an attachment.</li>
 *   <li>Read stats with {@link net.lunewatch.rpg.api.mob.MobStat#of} or
 *       {@link net.lunewatch.rpg.api.mob.RpgMobs#stat}; health with
 *       {@link net.lunewatch.rpg.api.mob.RpgMobs#health}.</li>
 *   <li>Incoming damage: only RPG-mob attacks hurt mob and player pools by default; allow other
 *       sources with {@link net.lunewatch.rpg.api.health.HealthOverride#registerAdditionalDamageSources}.
 *       I-frames are removed for mob pools.</li>
 *   <li>Vanilla health is only a lifecycle marker; death, loot and drops use vanilla handling.</li>
 *   <li>Attack players with {@link net.lunewatch.rpg.api.mob.RpgMobs#attackPlayer} (or
 *       {@code attack} for any target); callers own range and cooldown.</li>
 * </ul>
 * All entity operations must run on the logical server thread.
 */
package net.lunewatch.rpg.api.mob;
