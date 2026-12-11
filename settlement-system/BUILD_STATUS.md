# Integrated survival systems development build
This branch is an isolated development line containing three independent Minecraft 1.21.1 NeoForge 21.1.268 projects:
- Hearth & Hunger 0.1.9 — existing lightweight hunger/meal mechanics.
- Hearth & Climate 0.1.11 — existing lightweight temperature, hydration, fatigue and daytime rest mechanics.
- The Vigorous Handshake: Settlement System 0.2.0 — territory protection, Town Center integrity, watchtower progression requirements, Pillager-style promotion raids, defensive structures, and gradual wall construction.
The settlement build adds a Builder's Wand, wall preview/build/resume/cancel commands, material-consuming construction queues, raid waves, a raid boss bar, automatic ballista/trap defenses and persistent settlement state.
The GitHub Actions matrix builds each project and runs settlement logic assertions. No live SMP server files or worlds are modified by this branch.
