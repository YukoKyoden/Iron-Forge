# The Vigorous Handshake — Settlement System 0.2.0 development build
Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
Server-authoritative settlements, territory protection, gradual wall construction, defensive structures and promotion raids. Install on both client and dedicated server.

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

## Wall Planner
1. Craft a Builder's Wand.
2. Hold it in your main hand. Right-click a block for endpoint A; sneak-right-click another block for endpoint B.
3. Hold the desired wall block in your offhand.
4. Preview with `/settlement wall preview <palisade|stone|fortified> <height>`.
5. Start with `/settlement wall build <palisade|stone|fortified> <height>`.
6. Check `/settlement wall status`; use `/settlement wall resume` after clearing an obstruction, or `/settlement wall cancel` to cancel.
- Walls are straight segments between the two selected points, up to 96 blocks long and 2–8 blocks high.
- Palisade is plain; Stone adds crenellations; Fortified uses a more open battlement pattern.
- The selected offhand block's default state is used. Materials are counted and consumed from inventory before construction starts.
- Construction places one block every four server ticks (about five blocks per second), only in already-loaded chunks. It never force-loads chunks.
- Construction resumes automatically when chunks are loaded. A non-replaceable obstruction pauses the project; clear it and run `/settlement wall resume`.
- One active construction project per settlement, with a server-wide cap of eight concurrent projects. Each active project progresses independently. Cancelling does not refund unplaced materials in this build.
- Preview uses particles at the planned positions. The planner preserves a three-block-tall opening at registered Gatehouse Markers.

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
- `/settlement wall preview <style> <height>`, `/settlement wall build <style> <height>`, `/settlement wall status`, `/settlement wall resume`, `/settlement wall cancel`.
- `/settlement raids player <true|false>` and `/settlement raids scheduled <true|false>` — existing opt-in player raid settings.
- `/settlement raid <settlement-name>` — existing player-vs-player challenge mode.
- `/settlement disband` — remove your settlement.

## Development notes
- The existing player-vs-player challenge remains a separate legacy presence-based contest. Scheduled PvP vulnerability windows are not yet implemented; ordinary claims remain permanently protected in this build.
- This is a development build. Test on a copied world before use on the live SMP.
- Build with `gradle clean build`; the build runs settlement math assertions.
