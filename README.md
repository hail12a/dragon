# DragonsBlade

A custom SMP relic plugin for **Paper 1.21.11** (Java 21). There can only ever be **one** real Dragon Blade on the entire server — a Sharpness X, unbreakable netherite sword that grants dragon powers, forged on a summoning altar and fought over forever.

## Building

```bash
mvn clean package
```

The plugin jar is produced at `target/DragonsBlade-1.0.0.jar`. Drop it into your server's `plugins/` folder and restart.

Requirements: Java 21, Maven 3.6+, Paper **1.21.11** (the ride controls use Paper's `Player#getCurrentInput()` API, available since 1.21.2 — older servers will not work).

## The one true blade

- Every blade carries a UUID in its **PersistentDataContainer**; the server persists exactly one *canonical* UUID in `plugins/DragonsBlade/data.yml`.
- Only the item whose UUID matches the canonical one is "real". Whenever the blade is (re-)minted — by the altar, `/dragonsblade give` or `/dragonsblade respawn` — a fresh UUID is rolled and **every older copy (including NBT-perfect dupes) instantly becomes a powerless counterfeit**.
- The blade cannot be used as a crafting ingredient, its dropped item entity is invulnerable/glowing/never despawns, and if it is destroyed anyway (void, `/kill`) the loss is recorded, broadcast, and the altar reactivates.
- Existence and ownership are saved to `data.yml` immediately on every change, so they safely survive restarts and crashes.

## Dragon Altar

Build a **3×3 platform of Obsidian** with a **Lodestone** on top of the center block (both blocks configurable). Right-click the lodestone while carrying the full recipe (default, all configurable in `config.yml`):

| Material | Amount |
|---|---|
| Dragon Egg | 1 |
| Nether Star | 1 |
| Netherite Block | 2 |
| Echo Shard | 4 |
| Dragon Head | 1 |
| End Crystal | 2 |

The materials are consumed, a ritual animation plays (helix particles, sounds, lightning) and the blade drops on the altar. The altar **only works while no blade exists**.

## Abilities

| Control | Ability | Effect |
|---|---|---|
| Right-Click | **Dragon Breath** | Cone of dragon's breath: damages everything in the cone and leaves a lingering breath cloud at the impact point. |
| Sneak + Right-Click | **Dragon Roar** | Knocks back all nearby enemies; grants the wielder Strength & Resistance. |
| Swap Hands (F) | **Dragon Dash** | Launches you forward, damaging enemies you pass through (no fall damage). |
| Sneak + Swap Hands (F) | **Dragon Ride** | Summons a real, rideable Ender Dragon. Press again to dismiss it. |

All damage values, ranges, durations and cooldowns are configurable.

### Dragon riding

A real Ender Dragon is spawned and mounted; its vanilla AI is overridden (HOVER phase pinned + per-tick velocity):

- **W/A/S/D** — fly relative to where you look
- **Space** — ascend
- **Shift** — descend (dismounting is blocked while riding; press **F** to dismiss)

The dragon is invulnerable, destroys no blocks, lasts a configurable time, and is removed safely when the timer ends, you log out, die, or change worlds. Dragons orphaned by a crash are cleaned up on startup.

## Commands

Base command: `/dragonsblade` (aliases `/db`, `/dblade`)

| Command | Permission | Description |
|---|---|---|
| `/dragonsblade give <player>` | `dragonsblade.give` | Gives the real Dragon Blade (invalidates all older copies). |
| `/dragonsblade altar` | `dragonsblade.admin` | Instantly builds a completed altar on the block you look at. |
| `/dragonsblade test` | `dragonsblade.test` | Debug info: blade existence/owner, active dragons, your cooldowns, altar status. |
| `/dragonsblade respawn` | `dragonsblade.admin` | Restores the blade if it was lost. |
| `/dragonsblade reload` | `dragonsblade.reload` | Reloads `config.yml`. |

## Permissions

| Permission | Default | Description |
|---|---|---|
| `dragonsblade.admin` | op | Everything below. |
| `dragonsblade.use` | true | Use blade abilities and activate the altar. |
| `dragonsblade.give` | op | `/dragonsblade give` |
| `dragonsblade.test` | op | `/dragonsblade test` |
| `dragonsblade.reload` | op | `/dragonsblade reload` |

## Configuration

Everything lives in `config.yml`: altar structure blocks and recipe, per-ability cooldowns/damage/durations, all messages (legacy `&` colors, empty string disables a message), all sounds (namespaced keys, `none` disables) and all particles (Bukkit `Particle` names). See the comments in the file.

## Project layout

```
src/main/java/com/dragonsblade/
├── DragonsBladePlugin.java      # bootstrap & wiring
├── abilities/                   # Ability base + breath / roar / dash / ride
├── altar/                       # AltarManager (structure, recipe, ritual)
├── commands/                    # /dragonsblade executor + tab completion
├── dragon/                      # DragonRideManager + per-tick flight controller
├── items/                       # DragonBladeItem factory & PDC identity
├── listeners/                   # blade use, altar clicks, dragon safety, dupe protection
├── managers/                    # blade persistence, cooldowns, config access, abilities
└── utils/                       # message & particle helpers
```
