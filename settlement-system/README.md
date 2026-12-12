# The Vigorous Handshake — Settlement System 0.7.0
Minecraft Java 1.21.1 · NeoForge 21.1.268 · Java 21.
A server-authoritative kingdom system built around vanilla Minecraft play: explore, gather, build, defend, unlock capabilities and expand. The six-tier system replaces the old four-tier, nine-raid-only progression. The target experience is balanced medieval fantasy, not an MMO.
**This is a review build on `dev/hearth-survival-refresh`. It has not been deployed to the live SMP or written into a live world.** Install the same JAR on clients and the dedicated server.
## Core loop
1. Explore and collect materials.
2. Register and construct real settlement buildings.
3. Contribute materials to the next kingdom project.
4. Defend the Town Center against a tier-scaled raid.
5. Complete world milestones and develop territory.
6. Advance the kingdom and face a stronger local world threat.
There are no kingdom XP levels, skill trees, food quotas or communal food accounting.
## Six permanent kingdom tiers
| Tier | Settlement form | Claim radius | Members | Building slots | Defense slots | Watchtowers | Raid waves |
|---|---|---:|---:|---:|---:|---:|---:|
| 1 — Haven | Outpost | 32 | 4 | 3 | 2 | 0 | 2 |
| 2 — Frontier | Village | 64 | 8 | 5 | 3 | 1 | 2 |
| 3 — Ascent | Established Town | 96 | 12 | 8 | 4 | 2 | 3 |
| 4 — Stronghold | Fortified Town | 128 | 16 | 12 | 6 | 3 | 3 |
| 5 — Summit | City | 192 | 24 | 18 | 8 | 4 | 4 |
| 6 — Pinnacle | Kingdom | 256 | 32 | 24 | 12 | 5 | 5 |
Watchtower spacing for the next promotion increases through 16, 24, 32, 40 and 48 blocks. Pinnacle is the maximum tier; there is no tier 7.
## Advancement requirements
Each promotion checks four categories: validated infrastructure, personal material contributions to the active upgrade project, military readiness, and recorded world achievements.
| Promotion | Infrastructure and defense | World milestone | Raid requirement |
|---|---|---|---|
| Haven → Frontier | Blacksmith, 1 watchtower | — | Promotion defense (1st total win) |
| Frontier → Ascent | Workshop, mine, farm, 2 spaced towers | 1 of Nether Fortress, Bastion or Ancient City | 1 preparation raid + promotion defense |
| Ascent → Stronghold | Barracks, 3 towers, ballista, gatehouse | Find a Nether Fortress | 1 preparation raid + promotion defense |
| Stronghold → Summit | 4 towers, 2 ballistas, 2 gatehouses, 1 upgraded ballista | Defeat Wither or contribute a Nether Star | 1 preparation raid + elite promotion defense |
| Summit → Pinnacle | Palace, 5 towers, 2 ballistas, 3 gatehouses, 2 upgraded ballistas | Ender Dragon + 2 of End City, Ancient City, Bastion | 2 preparation raids + final kingdom defense |
The promotion raid is never sufficient by itself. The successful-raid target is ten victories across the whole journey: 1 + 2 + 2 + 2 + 3. Failed raids grant no credit and do not remove an earned tier.
### Project materials
The Town Center shows the current project's material checklist. Any kingdom member can contribute missing materials directly from their personal inventory. The contribution ledger is scoped to the current target tier, saved permanently and retained if a promotion defense is lost. Contributions are not a shared warehouse. The owner alone starts the promotion and makes major kingdom decisions.
Material costs:
- Frontier: 16 iron ingots, 32 stone bricks, 8 oak logs.
- Ascent: 32 iron ingots, 16 copper ingots, 16 gold ingots, 32 stone bricks.
- Stronghold: 16 diamonds, 32 gold ingots, 16 emeralds, 16 obsidian.
- Summit: 24 diamonds, 32 gold ingots, 16 emeralds, 32 obsidian, and a Nether Star unless the Wither has been defeated.
- Pinnacle: 32 diamonds, 32 emeralds, 4 netherite ingots, 32 obsidian, 32 end stone bricks.
No XP-level payment is required for kingdom advancement. Repair costs for a damaged Town Center remain a separate existing repair mechanic.
## Building registration
The existing registration system remains and now validates additional structures before they count:
- Farm: farmland, a planted crop and lighting; registered Farms give nearby crops a modest growth bonus.
- Blacksmith: furnace/blast furnace, anvil, smithing table and storage.
- Mine: four stone/deepslate blocks, ladder or rail, and storage; registered Mines give nearby pickaxe mining a modest 15% speed bonus.
- Workshop: crafting table, stonecutter/loom/cartography table, and storage.
- Barracks: two beds, storage, and an armory/training feature (target, iron bars, chain or armory workstation).
- Palace: bell, bed, and four qualifying stone/quartz/andesite/gold blocks.
Existing Defense, Industry, Living, Watchtower, Gatehouse, Ballista and Trap registrations remain. Pending markers explain what is missing. Breaking a required feature makes the building pending again; restoring it reactivates it.
The existing blueprint preview/confirmation, gradual wall construction, permanent tower anchors, watchtower construction and ballista upgrade/range display are retained.
## Player-local world difficulty
Natural hostile mobs scale to the kingdom tier of the nearest non-spectator player within the configured radius (128 blocks by default). A player's Home Settlement tier follows them away from the settlement; distance from the Town Center does not lower their difficulty. A distant high-tier player cannot scale the entire server.
- Haven: vanilla mob health/equipment.
- Frontier: occasional leather/chainmail armor and iron weapons.
- Ascent: more iron equipment and stronger groups.
- Stronghold: iron equipment and occasional elite enemies.
- Summit: diamond equipment, champions and rare enchanted-style encounters.
- Pinnacle: stronger champions and rare invaders.
Vanilla mobs remain the foundation. Elites, Champions and Invaders are uncommon empowered vanilla mobs with one recognizable ability, colored names, announcements for Invaders, Silver Coin rewards and a very rare existing Simply Swords weapon drop at higher tiers. No affix, gem, socket or reforging system is added.
Nearby registered watchtowers, ballistas and traps can suppress some natural hostile spawns within the configured defensive radius. This only makes the immediate Town Center area safer; it does not lower the player's world tier.
### Server config
The generated `config/settlement_system-server.toml` controls:
- `enable_world_difficulty`
- `player_difficulty_radius` (default 128)
- `enable_elite_encounters`
- `enable_defense_aura`
- `defense_aura_radius` (default 48)
- `max_defense_spawn_suppression` (default 0.55)
- `kingdom_project_costs`: each material count for Frontier through Pinnacle (set an amount to 0 to remove that material; setting the Summit Nether Star amount to 0 makes Wither defeat mandatory).
## Territory, multiplayer and map
- One leader per kingdom; existing owner/steward/member permissions remain simple.
- Kingdom progress and world milestones are shared. Boss kills are credited to the killer's kingdom and nearby online members of that kingdom.
- Personal inventories and Silver Coins remain individual.
- Territory protection remains permanent. Non-member PvP against a kingdom member inside its claim is blocked except during that claim's active PvP raid window, when the registered attacking and defending members may fight. Block protection remains in place.
- The optional Xaero's World Map overlay draws claim boundaries, Town Center markers and tier-colored labels with Prosperity/Renown. It is not a second claim system and does not require Xaero on the server.
## Silver Coins, bounties and contracts
Silver Coin is a single physical currency item. It is used for player-to-player trades, bounties, contracts and manual player-run shops. There is no bank, exchange or denomination system. Coins never buy kingdom tiers.
Commands:
- `/settlement contract list`
- `/settlement contract accept iron_delivery`
- `/settlement contract accept pillager_hunt`
- `/settlement contract accept fortress_scout`
- `/settlement contract accept bastion_clear`
- `/settlement contract accept settlement_defense`
- `/settlement contract claim`
- `/settlement bounty place <target> <coins>`
- `/settlement bounty list`
Only one contract may be active per player. Contracts cover resource delivery, pillager hunts, exploration, Bastion loot and settlement defense. Bounties are paid from the issuer's personal Silver Coins and awarded to a player who kills the target.
## Legacy world migration
The old 0.6.x tiers migrate as follows: Outpost → Haven, Settlement → Frontier, Town → Stronghold, Kingdom → Pinnacle. Saved claim radii are preserved. Very old Kingdom claims without a saved radius are expanded only if overlap checks allow it. Existing paid promotion projects are migrated as credited project contributions so a previously paid upgrade is not charged twice. In-progress legacy raids receive a matching tier mapping.
The old 54-slot Town Center container is retained as a read-only recovery path for items stored by older worlds. New items cannot be deposited. Blueprint, tower, ballista construction and Town Center repairs now consume the player's personal inventory; unplaced construction materials return to the builder or drop at the Town Center. Kingdom upgrades use their own saved project-contribution ledger.
## Build and test
Run `./gradlew clean build` from this folder. The build also runs the pure Java settlement math assertions through `settlementMathTest`. GitHub Actions builds the Settlement System and the two Hearth modules. The full copied-world and multiplayer test plan is in [TESTING_CHECKLIST_0.7.0.md](TESTING_CHECKLIST_0.7.0.md).
The automated test covers six-tier values, legacy tier migration, raid totals, territory math, spacing and the no-XP promotion rule. It does not replace a copied-world multiplayer playtest.
## Known review items
- The 0.7.0 source adds tier capability descriptions and progression requirements, but does not hard-lock third-party Epic Knights, Simply Swords or cooking recipes at the recipe-manager level yet.
- The legacy 54-slot Town Center container is withdraw-only for items saved by older versions. New blueprint/tower/ballista construction uses personal inventories; upgrade contributions use a separate project ledger.
- Player-run shops use physical Silver Coins and manual trades; there is no automated shop GUI.
- The requested modpack removals are documented in `NEXT_MODPACK_UPDATE.md`; this repository does not contain the CurseForge export/manifest, so no mod has been removed from the live pack or server.
- In-game testing is still required for mob spawn behavior, raid waves, multiplayer contribution synchronization, Xaero overlays, building validation and world migration.
