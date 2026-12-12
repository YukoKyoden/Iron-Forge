# The Vigorous Handshake — Settlement System 0.3.0 development build
Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
Server-authoritative settlements, territory protection, a shared Town Center vault, reusable wall blueprints, gradual construction, defensive structures and promotion raids. Install on both client and dedicated server.

## Settlement progression
- Outpost: radius 24, 4 members, 3 core buildings, 2 defense-structure slots, no required watchtower.
- Settlement: radius 40, 8 members, 6 core buildings, 4 defense-structure slots, 1 watchtower, 3 promotion-raid waves.
- Town: radius 56, 16 members, 9 core buildings, 6 defense-structure slots, 2 spaced watchtowers, 4 promotion-raid waves.
- Kingdom: radius 72, 32 members, 12 core buildings, 9 defense-structure slots, 3 spaced watchtowers, 5 promotion-raid waves.
- Watchtowers must be at least 16 blocks apart. A promotion checks building categories, tower count/spacing and claim overlap.
- One owned settlement per player; players may join multiple settlements but designate only one Home Settlement.

## Town Center and promotion raids
- The Settlement Core is the Town Center. Its persistent integrity is 100 at Outpost and increases by 50 per tier.
- Each promotion requires a successful Pillager-style PvE raid. `/settlement upgrade` commits the tier cost and starts a preparation period followed by increasingly difficult waves.
- Preparation time is 30 seconds plus 10 seconds per registered Watchtower.
- Raids spawn vanilla pillagers, vindicators and higher-tier champions (ravagers, witches and evokers) around the settlement in safe, already-loaded terrain.
- Raiders use vanilla navigation toward 24 ground-aware approach positions across three distances and all eight sides of the Town Center. Each approach uses its own terrain height, so slopes and valley floors are handled naturally. Spawn searches cover multiple rings outside the next-tier claim and inspect lower terrain surfaces. Mobs are collision-checked before and after insertion; route searches begin only after the mob has entered the world and completed a grounded tick. Reaching the core's assault radius damages Core Integrity. A zero-integrity Town Center loses the raid but is never destroyed as a block.
- Spawn diagnostics report loaded terrain, safe positions and route checks. End Rod particles mark accepted spawn points, Happy Villager particles mark Town Center approaches, and smoke/angry particles mark rejected candidates. Raiders follow actual block collision and pathfinding; they never teleport through walls. Open settlements require no walls or terraforming.
- Ballistas automatically damage nearby raid mobs; traps damage and slow nearby raid mobs. Defensive capacity is tier-limited.
- Promotion costs:
  - Settlement: 32 iron ingots, 32 stone bricks, 8 gold ingots and 15 XP levels.
  - Town: 16 diamonds, 32 gold ingots, 16 emeralds and 30 XP levels.
  - Kingdom: 32 diamonds, 32 emeralds, 4 netherite ingots and 50 XP levels.
- Costs are committed once and remain invested after a failed raid. Repair the Town Center with `/settlement core repair` (8 iron ingots + 3 XP levels restores up to 50 integrity) and retry.
- If a settlement has enclosing walls, place a Gatehouse Marker in the entrance. The marker is non-colliding and acts as a pathfinding entrance marker, not a destructible gate. The Wall Planner leaves a three-block-high opening around it; manually built walls must leave a matching opening. With no walls, raiders approach by natural paths. The system does not teleport mobs through walls or destroy ordinary player-built blocks. If no valid route exists, the wave will not spawn and the raid reports the missing approach.
- Promotion raids are manual and start when the owner runs `/settlement upgrade`. Bad Omen and random scheduled PvE raids are not enabled in this build.
- Successful promotions increase settlement raid-win prestige and award 15, 30 or 45 XP to online members in the settlement dimension.

## Blueprint wall construction
- Open the Settlement Core to access its 54-slot shared Town Center Vault. Settlement members can access the shared storage; settlement managers can launch construction projects from it.
- Build a short sample wall section using any registered vanilla or modded blocks. Decorative block states, facing, stair/slab shapes, and other block-state properties are captured.
- Hold the Builder's Wand and right-click one corner of the sample, then sneak-right-click the opposite corner. Run `/settlement blueprint save <name>`.
- Capture dimensions are limited to 16 blocks on each axis and 2,048 captured blocks. A settlement can store up to 24 blueprints.
- Block-entity blocks (including containers) are excluded in this first version. This prevents copying inventories or duplicating stored items.
- After saving, select the route start and end with the Builder's Wand. Run `/settlement wall blueprint preview <name>` to project the repeating sample along the route.
- The route aligns the sample's long axis to the nearest cardinal direction. Terrain height is sampled at each target column so the wall follows hills and valleys. Use multiple projects to make corners and winding routes.
- Run `/settlement wall blueprint build <name>` to reserve exact block-item quantities from the Town Center Vault and begin gradual construction.
- Construction never force-loads chunks, never clears non-replaceable blocks, and pauses on obstructions or missing chunks. Clear an obstruction and use `/settlement wall resume`.
- Cancelling returns all unplaced reserved materials to the Town Center Vault. If the vault is full, overflow drops beside the Town Center.
- Commands: `/settlement blueprint save <name>`, `/settlement blueprint list`, `/settlement blueprint delete <name>`, `/settlement wall blueprint preview <name>`, `/settlement wall blueprint build <name>`, `/settlement wall status`, `/settlement wall resume`, `/settlement wall cancel`.
- The previous straight-line wall planner remains available for compatibility.

## Defensive structures
- Watchtower: counts toward tier requirements and adds 10 seconds of raid preparation time.
- Gatehouse Marker: designates an entrance opening for the Wall Planner.
- Ballista: automated ranged defense during promotion raids.
- Raid Trap: short-range damage and slowness during promotion raids.
- These structures use dedicated capacity separate from the Defense, Industry and Living building requirements.

## Territory protection and roles
- Claims are dimension-aware circular territories and overlapping claims are rejected.
- Non-members cannot place or break blocks, open containers/doors or interact with entities inside a claim. Members can build and interact.
- Owners and stewards manage registered settlement structures. Explosions cannot destroy blocks inside a claim, and mob griefing is disabled inside claims.
- Admins (permission level 2+) bypass interaction and placement restrictions.
- Core and marker blocks are registered in SavedData. Core Integrity, promotion payment state, construction projects and raid state persist through restarts.
- Home Settlement benefits do not stack across memberships. Living buildings grant regeneration and Industry buildings grant haste only while inside the designated Home Settlement.

## Commands
- `/settlement info` — tier, territory, members, building counts, watchtowers and Town Center integrity.
- `/settlement list` — your memberships.
- `/settlement rename <name>` — rename the settlement you own.
- `/settlement invite <online-player>` — add a member.
- `/settlement leave` — leave a membership (owners must disband).
- `/settlement home set` / `/settlement home info` — set or view your Home Settlement.
- `/settlement upgrade` — commit the tier cost and start the promotion raid.
- `/settlement core repair` — repair Town Center integrity.
- `/settlement blueprint save <name>`, `/settlement blueprint list`, `/settlement blueprint delete <name>`.
- `/settlement wall blueprint preview <name>`, `/settlement wall blueprint build <name>`.
- Legacy straight-wall commands remain: `/settlement wall preview <style> <height>`, `/settlement wall build <style> <height>`, `/settlement wall status`, `/settlement wall resume`, `/settlement wall cancel`.
- `/settlement raids player <true|false>` and `/settlement raids scheduled <true|false>` — existing opt-in player raid settings.
- `/settlement raid <settlement-name>` — existing player-vs-player challenge mode.
- `/settlement disband` — remove your settlement.

## Development notes
- The existing player-vs-player challenge remains a separate legacy presence-based contest. Scheduled PvP vulnerability windows are not yet implemented; ordinary claims remain permanently protected in this build.
- This is a development build. Test on a copied world before use on the live SMP.
- Build with `gradle clean build`; the build runs settlement math assertions.
