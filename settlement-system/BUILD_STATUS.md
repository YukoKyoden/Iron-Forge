# Integrated survival systems development build
This branch is an isolated development line containing three independent Minecraft 1.21.1 NeoForge 21.1.268 projects:
- Hearth & Hunger 0.1.9 — existing lightweight hunger/meal mechanics.
- Hearth & Climate 0.1.11 — existing lightweight temperature, hydration, fatigue and daytime rest mechanics.
- The Vigorous Handshake: Settlement System 0.6.5 — territory protection, Town Center integrity, validated building registration, automatic watchtower/ballista scaffold construction, vault-funded ballista upgrades, Pillager-style promotion raids, defensive structures, the Town Center inventory console, locked 3D blueprint placement, gradual construction and custom block/item visuals.

## Settlement System 0.6.5
- Building registration blocks now have pending/active states. Only buildings meeting their nearby functional requirements count toward progression, home-settlement effects and defensive capacity.
- Living requires a bed and light source; Industry requires a furnace, workstation and storage; Defense requires storage and an armory feature; Gatehouse requires a door/fence gate; Trap requires a redstone trigger and mechanism.
- Required-feature removal deactivates a building; restoring the feature reactivates it. The Town Center Buildings tab reports pending needs.
- Watchtower and Ballista registration blocks now trigger slow, resource-reserved construction of a simple oak scaffold from the Town Center vault. The bottom marker remains the permanent registration anchor; players can customize and extend towers without invalidating the required base frame.
- Ballista base blocks open an upgrade console. Levels 1–4 increase horizontal range from 18 to 42 blocks and damage from 4 to 14. Costs are withdrawn from the Town Center vault. The client shows a cyan world-range ring while the upgrade panel is open and for one minute after it closes.
- Tower projects persist, can be paused/cancelled through existing construction controls, remove their generated tower blocks when the registration anchor is removed, and return unplaced reserved materials.
- Existing raid spawning/pathfinding, Town Center integrity, promotion progression, territory protection, vault storage, blueprint placement, and gradual construction remain intact.

No live SMP server files or worlds are modified by this branch. All changes are isolated to the development branch and must be tested on a copied world before use on the live SMP.
