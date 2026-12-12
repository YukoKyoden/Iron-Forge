# Integrated survival systems development build
This branch is an isolated development line containing three independent Minecraft 1.21.1 NeoForge 21.1.268 projects:
- Hearth & Hunger 0.1.9 — existing lightweight hunger/meal mechanics.
- Hearth & Climate 0.1.11 — existing lightweight temperature, hydration, fatigue and daytime rest mechanics.
- The Vigorous Handshake: Settlement System 0.6.3 — territory protection, Town Center integrity, watchtower progression requirements, Pillager-style promotion raids, defensive structures, a combined Town Center inventory console, locked 3D blueprint placement, slower gradual construction and custom block/item visuals.

The settlement system keeps the existing Builder's Wand, 54-slot Town Center Vault, full management screen, Blueprint Workshop, locked 3D placement hologram, gradual construction queue, raid HUD, styled notifications, material-reserving construction queues, raid waves, boss bar, automatic ballista/trap defenses and persistent settlement state.

The 0.6.3 visual pass refines all seven non-core marker models. The Living marker is now a timber planter with visible soil and low-saturation moss/leaf clusters instead of a bright green block. Crate-style markers receive consistent plinths, metal bands, corner reinforcement and face plaques. Industry, Defense, Watchtower, Gatehouse, Ballista and Trap markers have distinct, more readable silhouettes. The Town Center Core model remains unchanged. Wood, moss, redstone and teal core-glow pixel-art textures are updated and a new soil texture is added.

All 12 bundled block PNGs were decoded and CRC-checked. All 8 block-model JSON files parse, and every model texture reference resolves. The GitHub Actions matrix builds each project and runs settlement logic assertions. No live SMP server files or worlds are modified by this branch.
