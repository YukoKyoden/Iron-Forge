# Survival systems development build — 0.7.0 review
Development branch: `dev/hearth-survival-refresh`.
Target: Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
Projects retained in the integrated branch:
- Hearth & Hunger 0.1.9.
- Hearth & Climate 0.1.11.
- The Vigorous Handshake: Settlement System 0.7.0.
## Settlement System 0.7.0 implementation
- Six permanent tiers: Haven, Frontier, Ascent, Stronghold, Summit, Pinnacle.
- Saved-data migration from the four legacy tiers and safe claim-radius handling.
- Four-category advancement checks: validated buildings, direct project material contributions, military readiness and recorded world milestones.
- Ten successful raids distributed across the five promotions; the final raid at each tier is the promotion defense.
- New validated Farm, Blacksmith, Mine, Workshop, Barracks and Palace registration markers; Farms improve nearby crop growth and Mines improve nearby pickaxe mining speed.
- Existing Watchtower, Gatehouse, Ballista, Trap, wall blueprint and tower construction systems retained.
- Per-player local hostile difficulty, equipment progression, rare elites/champions/invaders, loot drops and a configurable immediate-defense spawn-suppression aura.
- Town Center Project and Threat tabs, tier unlock summary, live requirement checklist and contribution controls.
- Six-tier Xaero boundary colors and existing settlement identity/Prosperity/Renown labels.
- Permanent territory protection with PvP combat allowed only during the active raid window between participating kingdoms.
- Physical Silver Coin, personal bounties and simple contracts.
- Server-side config for world difficulty, spawn radius, elite encounters, defensive aura and kingdom material costs.
## Data and deployment safety
No live SMP server files, modpack export or world data have been changed. The branch is a review build only. Migration code is included but must be tested on a copied world before any deployment.
## Validation status
Detailed manual test plan: [TESTING_CHECKLIST_0.7.0.md](TESTING_CHECKLIST_0.7.0.md).
- Source review and implementation complete for the 0.7.0 scope.
- GitHub Actions run **48979122096** passed all three jobs (Settlement System, Hearth & Climate, Hearth & Hunger). Settlement System logic tests and NeoForge JAR verification passed. The successful source build is commit `7a86978213272474d08e54fa7a52183bd47a3bc7`; the current branch tip after that build contains documentation-only updates.
- Installable JAR produced: `settlement-system-0.7.0.jar` (326,447 bytes; SHA-256 `b20d92d61aee24e0d2027b3b34a2fda05b212a08a023f345c69b118074f1ae46`).
- In-game tests not yet performed: fresh world startup, copied-world migration, all six promotion paths, all marker validation cases, multi-kingdom raid combat windows, mixed-tier spawn locality, elite/loot drops, player contracts/bounties, Xaero overlay and client/server sync.
## Known incomplete or intentionally deferred
- Third-party crafting recipes for Epic Knights, Simply Swords and cooking are described as tier capabilities but are not hard-locked by the recipe manager.
- The legacy 54-slot Town Center container is withdraw-only for old saved items. New blueprint/tower/ballista construction and Town Center repairs consume personal inventory materials; kingdom advancement uses its own project ledger.
- Player shops are manual coin-based player-run trades; automated shop blocks/menus are not included.
- The repository does not contain the CurseForge modpack manifest/export. Requested removals and dependency recommendations are documented separately and are not applied to the current pack.
- The 40–60 hour progression target is a balancing target; no live-group playtest has been performed.
