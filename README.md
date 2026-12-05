# WarzoneControl

A performance-focused Paper plugin for the WorldGuard regions `sword`, `spawn`, and `wzzz`.

## Requirements

- Minecraft / Paper 26.3 (or a compatible Paper 26.3 fork)
- Java 25
- WorldGuard 7.0.21
- Maven 3.9+

WorldGuard is a hard dependency. Install a WorldGuard build compatible with Minecraft 26.3 before installing this plugin.

## Features

### Temporary blocks in `sword`

| Placed block | Lifetime |
|---|---:|
| Cobweb | 30 seconds |
| Water source placed with a bucket/dispenser | 20 seconds |
| Every other placed block | 60 seconds |

- No cobweb cooldown.
- Water can be placed directly into a cobweb's block space. The bucket handler registers both possible placement cells around a clicked cobweb; only the cell that actually becomes water is removed at expiry.
- Every placement has an independent expiry. Re-registering the same coordinate invalidates the previous queue entry.
- Expired blocks are removed only when the current material still matches the material originally registered.

### Water boundaries

Water flow is cancelled when a flow step crosses either boundary in either direction:

- `sword` <-> `spawn`
- `sword` <-> `wzzz`

Water may flow normally elsewhere. Water sources placed in `sword` receive a 20-second expiry.

### Lava

Lava bucket placement and dispenser placement are blocked when the target is inside `sword` or `wzzz`. A direct block-place event is also checked as a defensive fallback.

### Disabled items

- Every material whose name contains `MACE` or `SPEAR` is removed from player inventory and ender chests, blocked from inventory movement/pickup/drop/crafting, and caught by a single configurable inventory sweep.
- Wind Charges cannot be used by players, launched as projectiles, or dispensed.

## Performance design

- One central repeating expiry task; **no per-block scheduled tasks**.
- Expirations are stored in a min-heap (`PriorityQueue`) with an active-entry map for O(1) replacement/invalidation and O(log n) insertion/removal.
- The cleanup loop only processes entries that are due and caps work per scheduler run to avoid expiry bursts causing a single-tick spike.
- Unloaded chunks are never force-loaded for cleanup; due entries are retried until the chunk is loaded.
- WorldGuard point queries use its `RegionQuery` cache.
- No asynchronous Bukkit/Paper world, block, entity, or inventory operations. These APIs are not safe to mutate asynchronously. There is no background task that would add overhead without a thread-safe workload.
- A single inventory sweep (default once per second) catches forbidden weapons injected by commands or other plugins. Event handlers handle normal acquisition immediately.

## Configuration

`src/main/resources/config.yml` contains region IDs, lifetimes, scan intervals, and restriction toggles. Region IDs are case-insensitive.

```yaml
regions:
  sword: sword
  spawn: spawn
  wzzz: wzzz

durations:
  cobweb: 30
  water: 20
  other-blocks: 60
```

## Build

From the project root, using JDK 25:

```bash
mvn -U clean package
```

The plugin jar is created at:

```text
target/WarzoneControl-1.0.0.jar
```

Install that jar and the compatible WorldGuard plugin in the server's `plugins/` directory, then restart.

## GitHub Actions

The included workflow builds the project on pushes and pull requests using Temurin Java 25 and uploads the jar as a workflow artifact. GitHub Actions can build the project even if Maven is not installed locally.

## Operational notes

- Expiry records are in memory. A server/plugin restart clears the active timer queue; temporary blocks that existed before the restart are not recovered by this first version.
- The expiry service does not load chunks. If a due block is in an unloaded chunk, it is removed shortly after that chunk is next loaded.
- The 20-second water timer applies to water source blocks placed by player buckets or dispensers in `sword`. Flowing water is constrained by the boundary listener and naturally updates when its source is removed; individual flowing cells are not given separate timers.
- The code targets the Paper 26.3 API and WorldGuard 7.0.21. The source has not been compiled or tested against your exact server fork in this environment; use the included GitHub Actions build before installing it on the live server.


## Version 1.0.1 changes

- In `sword`, players can break only blocks tracked as player-placed in `sword`
  whose expiry deadline has not passed.
- Natural/pre-existing blocks and expired placed blocks cannot be broken in `sword`.
- Water flows normally within `sword`; flow is cancelled only when crossing
  between `sword` and `spawn`, or between `sword` and `wzzz`, in either direction.
\n\n## Operator bypass\n\nPlayers with Bukkit operator status (`/op`) bypass WarzoneControl restrictions, including sword block-break protection, placement restrictions/expiry tracking, and player inventory item restrictions. Water can flow freely within sword; flow into `spawn` or `wzzz` is blocked. Expiring blocks are removed without applying physics updates.\n

## Water-flow correction in 1.0.3

Water-flow events are handled even when another listener has already cancelled them. Flow is explicitly allowed when either endpoint is in `sword`, unless either endpoint is inside `spawn` or `wzzz`; those protected regions block water movement within, into, and out of them.


## Water-flow correction in 1.0.4

The water-flow listener now runs at `MONITOR` with `ignoreCancelled = false`, so it sees cancellations made by WorldGuard earlier. It cancels only when the destination block is inside `spawn` or `wzzz`; water may flow out of those regions. When movement touches `sword` and the destination is not protected, it clears earlier cancellation so water can flow through sword.


### 1.0.6 water-flow boundary behaviour

Water is allowed to flow within both `sword` and `wzzz`. Because `sword` is nested inside `wzzz` and has the higher priority, locations inside `sword` are treated as `sword` rather than as the surrounding `wzzz` area. Flow is stopped only when it leaves `sword` into the surrounding `wzzz` area, or when it enters `spawn`. The boundary checks are directional: water can flow away from those regions.
