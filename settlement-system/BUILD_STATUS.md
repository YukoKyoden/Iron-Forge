# Integrated survival systems development build
This branch is an isolated development line containing three independent Minecraft 1.21.1 NeoForge 21.1.268 projects:
- Hearth & Hunger 0.1.9 — existing lightweight hunger/meal mechanics.
- Hearth & Climate 0.1.11 — existing lightweight temperature, hydration, fatigue and daytime rest mechanics.
- The Vigorous Handshake: Settlement System 0.5.0 — territory protection, Town Center integrity, watchtower progression requirements, Pillager-style promotion raids, defensive structures, and a shared Town Center vault, a client-side Blueprint Workshop with 3D placement previews, and gradual construction.
The settlement build adds a Builder's Wand, a 54-slot Town Center Vault, a unified Town Center management screen, tabbed overview/vault/buildings/raids/members panels, an improved Blueprint Workshop, client-rendered 3D structure previews, rotation and one-click placement, placement HUD, raid HUD, styled notifications, material-reserving construction queues, raid waves, a raid boss bar, automatic ballista/trap defenses and persistent settlement state.
The GitHub Actions matrix builds each project and runs settlement logic assertions. No live SMP server files or worlds are modified by this branch.
