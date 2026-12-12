# The Vigorous Handshake — Settlement System 0.6.6 development build
Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
Server-authoritative settlements with a combined Town Center inventory console, shared 54-slot vault, locked 3D blueprint placement, gradual construction, custom block models and pixel-art textures, raid HUD and in-world notifications. Install on both client and dedicated server.

## Visual polish (0.6.3)
- Reworked the marker material palette around dark oak, slate, aged copper and iron.
- Replaced the overly vivid living-marker green with a low-saturation moss/leaf texture.
- Rebuilt the Living marker as a raised timber planter with visible soil and several smaller foliage clusters instead of a single bright green block.
- Added consistent plinths, metal bands, corner reinforcement and small face plaques to the crate-style markers.
- Refined the Industry marker into a reinforced workshop/forge marker, the Defense marker into a shield-faced stone plinth, the Watchtower marker into a stone-and-timber lookout, the Gatehouse marker into a framed stone entrance, the Ballista marker into a clearer siege-engine silhouette, and the Trap marker into a low pressure-plate assembly.
- Kept the Settlement Core model and its slate/bronze/teal look unchanged; regenerated its teal crystal glow PNG with valid PNG checksums while preserving the same visual direction.
- Updated wood, moss, redstone and core-glow pixel-art textures for clearer material definition; added a soil texture for the Living planter.
- Validated all 11 bundled block PNGs and all 8 block-model JSON files; every model texture reference resolves.

## Compact tower design (0.6.5)
- Watchtower and Ballista towers now use the same deliberately simple 3x3 footprint and 5-block height.
- Four oak-fence corner posts rise four blocks from the permanent marker, with a small center plank support, a ladder, and a plain 3x3 top deck. The Ballista uses a target block in the center of the deck.
- The original Watchtower or Ballista registration block remains at the bottom. It is the tower's permanent identity and upgrade control; right-click the Ballista base block to open its upgrade console.
- Removing the base block removes the tower blocks created/owned by that registration. The system checks that the tower chunks are loaded first; unfinished projects refund unplaced materials to the Town Center vault. Additions outside the generated 3x3x5 footprint are left alone.
- Existing 0.6.4 towers are recognized and their old scaffold blocks are cleaned up when their registration block is removed.
- The Ballista upgrade screen shows horizontal attack radius and damage. A cyan circle shows the exact attack radius in the world while the screen is open and for one minute after closing it.
- Upgrade stats remain: Level 1 = 18 blocks / 4 damage; Level 2 = 26 / 7; Level 3 = 34 / 10; Level 4 = 42 / 14. Costs remain paid from the Town Center vault.

## Building registration and tower construction (0.6.5)
- Registration blocks no longer count immediately. They remain pending until the nearby building meets its required features; active counts are used for settlement progression and home-settlement benefits.
- Living: at least one bed and one light source within 4 blocks.
- Industry: at least one furnace, blast furnace or smoker; one crafting/workstation block; and one chest or barrel within 4 blocks.
- Defense: at least one chest or barrel and one armory feature (anvil, grindstone, smithing table, fletching table or target block) within 4 blocks.
- Gatehouse: at least one door or fence gate within 4 blocks.
- Trap: at least one pressure plate, tripwire hook or lever, plus one dispenser, dropper, piston, observer or TNT mechanism within 4 blocks.
- Right-click a registration block to inspect whether it is active and what is still missing. The Buildings tab in the Town Center lists pending registration requirements.
- Breaking a required feature marks the building pending again; restoring the missing feature reactivates it. A periodic loaded-chunk reconciliation catches changes made by commands, explosions and other mods.
- Place a Watchtower or Ballista registration block on clear ground inside your settlement. It automatically reserves materials from the Town Center vault and builds a very simple 3x3 tower, exactly 5 blocks high: four oak-fence corner posts, a center plank support, ladder and a 3x3 top deck. The Ballista uses a target block at the center of the deck.
- The marker at the bottom stays in place as the tower's permanent identity. Right-click the Ballista marker to upgrade it and view its attack radius. Players can build around the simple frame or extend above it; additions outside the required 3x3x5 frame do not change its stats.
- Watchtowers must remain at least 16 blocks apart. Completed watchtowers count toward promotion requirements and add 10 seconds of raid preparation time.
- Breaking a tower's registration block removes the tower blocks owned by that marker. If construction is still running, the project is cancelled, placed tower pieces are removed, and unplaced reserved materials are returned to the Town Center vault. Older 0.6.4 towers are also cleaned up when their marker is removed.

## Ballista upgrades
- Right-click the Ballista registration block at the bottom of the tower to open its upgrade console. Upgrades are paid from the Town Center vault.
- The range preview displays a cyan circle in the world and the current range/damage in the upgrade panel.
- Level 1: 18-block horizontal range, 4 damage.
- Level 2: 26-block horizontal range, 7 damage. Cost: 16 iron ingots + 8 copper ingots.
- Level 3: 34-block horizontal range, 10 damage. Cost: 24 iron ingots + 8 gold ingots.
- Level 4: 42-block horizontal range, 14 damage. Cost: 16 gold ingots + 4 diamonds.
- Ballista attacks retain the existing 30-tick firing interval. Upgrades improve range and damage, not fire rate.

## Kingdom scale, raids and prosperity (0.6.6)
- Outpost: 32-block radius, 4 members, 3 building slots, 2 defensive-structure slots, 0 required watchtowers and 2 raid waves.
- Settlement: 64-block radius, 8 members, 6 building slots, 4 defensive-structure slots, 1 required watchtower and 3 raid waves.
- Town: 128-block radius, 16 members, 12 building slots, 8 defensive-structure slots, 3 required watchtowers and 4 raid waves.
- Kingdom: 256-block radius, 32 members, 24 building slots, 12 defensive-structure slots, 5 required watchtowers and 5 raid waves.
- Required watchtower spacing increases with the next tier: 16 blocks for Settlement, 32 for Town and 48 for Kingdom.
- Existing Outpost, Settlement and Town claims keep their legacy radii (24/40/56) when first loaded on 0.6.6; a successful promotion expands them to the new tier radius only after overlap validation. Legacy Kingdoms safely expand from 72 to 256 blocks only when the larger claim does not overlap any other settlement; otherwise their original radius is preserved. New Outposts start at 32 blocks.
- One owned settlement per player; players may join multiple settlements but designate only one Home Settlement.

### Raid progression and renown
- Owners and stewards can start an ordinary PvE raid from the Town Center Raids tab or with `/settlement raid start`. Ordinary raids have 2/3/4/5 waves based on the current tier.
- Each successful ordinary raid advances the current tier's promotion record. Nine successful raids complete the tier's ordinary raid requirement. Further ordinary raids pause until the building, tower, territory and vault requirements are ready; the next raid is the promotion challenge.
- The promotion raid uses the next tier's wave count. On victory, the settlement advances, its territory expands safely, and its per-tier raid counter resets. A failed raid does not advance the counter.
- Promotion materials are withdrawn from the Town Center vault; the owner also pays the existing XP-level cost. Payment is committed once and remains invested if the promotion raid is lost. Repair the Town Center with `/settlement core repair` and retry.
- Lifetime raid victories build Renown (Newcomer → Known → Respected → Renowned → Legendary). Prosperity reflects tier, active buildings, defensive structures and a weighted value of the Town Center vault. These are ratings, not a second currency.
- Ordinary claims remain permanently protected. Player-vs-player challenge settings remain separate from the new player-triggered PvE raid system.

### Xaero's World Map
- When Xaero's World Map is installed on the client, an optional integration draws settlement borders and Town Center markers on the map. Labels include tier, Prosperity and Renown.
- The server remains authoritative for ownership and claim radius. Xaero is not required on the dedicated server or for players who do not use the map.
- Map borders use the same saved claim radius as territory protection; they are not a second claim system.

## Town Center and promotion raids
- The Settlement Core is the Town Center. Its persistent integrity is 100 at Outpost and increases by 50 per tier.
- Each promotion requires a successful Pillager-style PvE raid. `/settlement upgrade` commits the tier cost and starts a preparation period followed by increasingly difficult waves.
- Preparation time is 30 seconds plus 10 seconds per registered Watchtower.
- Raids spawn vanilla pillagers, vindicators and higher-tier champions (ravagers, witches and evokers) around the settlement in safe, already-loaded terrain.
- Raiders use vanilla navigation toward 24 ground-aware approach positions across three distances and all eight sides of the Town Center. Each approach uses its own terrain height, so slopes and valley floors are handled naturally. Spawn searches cover multiple rings outside the next-tier claim and inspect lower terrain surfaces. Mobs are collision-checked before and after insertion; route searches begin only after the mob has entered the world and completed a grounded tick. Reaching the core's assault radius damages Core Integrity. A zero-integrity Town Center loses the raid but is never destroyed as a block.
- Spawn diagnostics report loaded terrain, safe positions and route checks. End Rod particles mark accepted spawn points, Happy Villager particles mark Town Center approaches, and smoke/angry particles mark rejected candidates. Raiders follow actual block collision and pathfinding; they never teleport through walls. Open settlements require no walls or terraforming.
- Completed Ballista towers automatically damage raid mobs within their upgraded horizontal range; traps damage and slow nearby raid mobs. Defensive capacity is tier-limited.
- Promotion costs:
  - Settlement: 32 iron ingots, 32 stone bricks, 8 gold ingots from the Town Center vault and 15 XP levels.
  - Town: 16 diamonds, 32 gold ingots, 16 emeralds from the vault and 30 XP levels.
  - Kingdom: 32 diamonds, 32 emeralds, 4 netherite ingots from the vault and 50 XP levels.
- Costs are committed once and remain invested after a failed promotion raid. Repair the Town Center with `/settlement core repair` (8 iron ingots + 3 XP levels restores up to 50 integrity) and retry.
- If a settlement has enclosing walls, place a Gatehouse Marker in the entrance. The marker is non-colliding and acts as a pathfinding entrance marker, not a destructible gate. The Wall Planner leaves a three-block-high opening around it; manually built walls must leave a matching opening. With no walls, raiders approach by natural paths. The system does not teleport mobs through walls or destroy ordinary player-built blocks. If no valid route exists, the wave will not spawn and the raid reports the missing approach.
- Ordinary PvE raids are manually triggered by owners or stewards. The owner starts the special promotion raid with `/settlement upgrade` after nine successful raids and after all infrastructure and vault requirements are met. Bad Omen and random scheduled PvE raids are not enabled in this build.
- Successful promotions increase settlement raid-win prestige and award 15, 30 or 45 XP to online members in the settlement dimension.

## Settlement interface
- Right-click the Town Center to open the combined inventory console: the persistent 54-slot vault stays in the center, navigation controls sit on the left, and settlement details/actions sit on the right. Press **M** to open the full management screen while inside a settlement or in the same dimension as your Home Settlement.
- The Town Center panel includes Overview, Vault, Buildings, Raids and Members tabs. It shows tier, territory, core integrity, member capacity, building counts, defense capacity, raid progress, lifetime Renown, Prosperity and construction status.
- Owners can rename the settlement, invite/remove members, promote or demote stewards, set the Home Settlement, manage raid opt-ins, repair the core, start ordinary raids and start promotion raids. Stewards can invite members, manage construction and start ordinary raids. Member permissions are checked on the server.
- The central chest inventory is the Town Center Vault. Vault access requires standing near the Town Center. Management, Blueprint Workshop and Ballista screens use Minecraft-style beveled frames, native buttons, item icons, pixel fonts and familiar vanilla colors.
- The Buildings tab displays category counts, watchtower progress and active construction controls. The Raids tab displays promotion requirements and raid settings. The Members tab provides member and role management.
- The Blueprint Workshop is available from the Town Center or with **B**. It displays blueprint dimensions and block counts, supports name filtering, rename/delete, and opens the 3D placement hologram.
- The placement hologram follows your crosshair until you right-click once to lock it in place. Inspect it, then right-click again or press **Enter** to confirm construction. Left-click unlocks it for repositioning; **R** rotates and **X** cancels. No blocks are committed until the second confirmation.
- Active raids display a compact HUD with wave/preparation state, remaining enemies and Town Center integrity. Settlement notifications use a restrained vanilla-style toast panel as well as chat.
- Blueprint construction now places one block every 10 server ticks (about 2 blocks per second), including the legacy wall queue, so large builds grow gradually instead of appearing almost instantly.
- The Settlement Core, Defense, Industry, Living, Watchtower, Gatehouse, Ballista and Trap markers use custom 3D block models and original 16×16 Minecraft-style textures. The Builder's Wand also has a custom pixel-art item texture.
- Keybinds can be changed in Options → Controls → Settlement System. Defaults: **M** management, **B** Blueprint Workshop, **R** rotate, **Enter** confirm locked blueprint, **X** cancel.

## Defensive structures
- Watchtower: place the registration block to construct the open scaffold; the completed frame counts toward tier requirements and adds 10 seconds of raid preparation time.
- Gatehouse Marker: registers only when a door or fence gate is nearby and designates an entrance for raid pathfinding.
- Ballista Tower: place the registration block to construct a tower scaffold with a top mount; upgrade its range and damage from the base block using Town Center vault materials.
- Raid Trap: registers only when a redstone trigger and mechanism are nearby; it damages and slows nearby promotion-raid mobs.
- These structures use dedicated capacity separate from the Defense, Industry and Living building requirements.

## Territory protection and roles
- Claims are dimension-aware circular territories and overlapping claims are rejected.
- Non-members cannot place or break blocks, open containers/doors or interact with entities inside a claim. Members can build and interact.
- Owners and stewards manage registered settlement structures. Explosions cannot destroy blocks inside a claim, and mob griefing is disabled inside claims.
- Admins (permission level 2+) bypass interaction and placement restrictions.
- Core and marker blocks are registered in SavedData. Core Integrity, promotion payment state, construction projects and raid state persist through restarts.
- Home Settlement benefits do not stack across memberships. Living buildings grant regeneration and Industry buildings grant haste only while inside the designated Home Settlement.

## Commands
- `/settlement help` — quick-start guide and keybinds.
- All major management actions are also available through the Town Center interface.
- `/settlement info` — tier, territory, members, building counts, watchtowers and Town Center integrity.
- `/settlement list` — your memberships.
- `/settlement rename <name>` — rename the settlement you own.
- `/settlement invite <online-player>` — add a member.
- `/settlement leave` — leave a membership (owners must disband).
- `/settlement home set` / `/settlement home info` — set or view your Home Settlement.
- `/settlement raid start` — start an ordinary settlement-defense raid (owner or steward).
- `/settlement upgrade` — after nine victories and infrastructure checks, pay from the Town Center vault and start the promotion raid.
- `/settlement core repair` — repair Town Center integrity.
- `/settlement blueprint save <name>`, `/settlement blueprint list`, `/settlement blueprint delete <name>`.
- `/settlement wall status`, `/settlement wall resume`, `/settlement wall cancel` — inspect and manage gradual construction.
- `/settlement raids player <true|false>` and `/settlement raids scheduled <true|false>` — existing opt-in player raid settings.
- `/settlement raid <settlement-name>` — existing player-vs-player challenge mode.
- `/settlement disband` — remove your settlement.

## Development notes
- The existing player-vs-player challenge remains a separate legacy presence-based contest. Scheduled PvP vulnerability windows are not yet implemented; ordinary claims remain permanently protected in this build.
- Xaero map integration is optional and client-only. Test with Xaero's World Map 1.21.1 installed and without it to confirm standalone behavior.
- This is a development build. Test on a copied world before use on the live SMP.
- Build with `gradle clean build`; the build runs settlement math assertions.
