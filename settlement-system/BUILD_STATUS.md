# Survival systems development build — 0.8.0
Development branch: `dev/hearth-survival-refresh`.
Source commit: `08c7d0234caba034e5550f9204900132517d166e`.
Target: Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
Projects retained in the integrated branch:
- Hearth & Hunger 0.1.9.
- Hearth & Climate 0.1.11.
- The Vigorous Handshake: Settlement System 0.8.0.

## Settlement System 0.8.0 implementation
- Six permanent kingdom tiers: Haven, Frontier, Ascent, Stronghold, Summit, Pinnacle.
- Dedicated Minecraft-native Kingdom Progression screen inspired by Apotheosis World Tiers.
- Six-tier selector with current/next/locked states, native Minecraft item/block artwork, and responsive panel layout for common GUI-scaled desktop resolutions.
- Detailed next-tier milestone checklist: validated buildings, watchtower spacing, successful raids, world achievements, territory expansion, and contributed upgrade materials.
- Current and next-tier implications: territory radius, member/building/defense capacity, raid waves, enemy health, elite/champion/invader chances, threat descriptions, equipment, loot, and unlocks.
- Town Center overview redesigned around current tier, next upgrade, milestone completion, core integrity, defense inventory, and raid actions.
- Start Raid button directly on the Town Center overview.
- Restored normal 54-slot shared Town Center inventory with deposits and withdrawals.
- Core inventory changes live-sync plank stock and treasury information to online settlement members.
- Watchtower and Ballista tower scaffolds cost exactly 64 planks each, withdrawn from the shared Town Center inventory. Any vanilla plank type is accepted; refunds preserve plank type.
- Tower completion refreshes progression/building data for online settlement members.
- Legacy automatic wall construction processing and the `/settlement wall` command interface removed. General blueprint-library functionality remains separate from wall construction.
- Six-tier Xaero boundary colors, validated settlement buildings, local hostile difficulty, equipment progression, elites/champions/invaders, loot, raids, Silver Coin economy, bounties and contracts retained.
- Network protocol version 7 for the expanded Town Center payload.

## Data and deployment safety
No live SMP server files, modpack export, or world data have been changed. This branch is a review/test build only. Test migration and gameplay on a copied world before deployment.

## Validation status
Detailed manual test plan: [TESTING_CHECKLIST_0.8.0.md](TESTING_CHECKLIST_0.8.0.md).
- GitHub Actions run **48996702073** (run #270) passed all three jobs: Settlement System, Hearth & Climate, and Hearth & Hunger.
- Settlement System logic tests passed and the NeoForge JAR verification step passed.
- Installable JAR: `settlement-system-0.8.0.jar` (369,460 bytes).
- SHA-256: `676de2ad621f4131784db5bbeb880a34f15876e148c19a2b760a478d30c42c2f`.
- In-game testing remains outstanding: verify the GUI in the actual client, shared inventory permissions/sync, 64-plank tower costs/refunds, raids, progression milestones, multiplayer updates, and copied-world migration.

## Known incomplete or intentionally deferred
- Third-party crafting recipes for Epic Knights, Simply Swords and cooking are described as tier capabilities but are not hard-locked by the recipe manager.
- Core repairs and non-tower construction still use their existing personal-inventory/project payment paths; the new shared-core plank economy applies to Watchtower and Ballista scaffold construction.
- Player shops remain manual coin-based player-run trades; automated shop blocks/menus are not included.
- The repository does not contain the CurseForge modpack manifest/export. Requested removals and dependency recommendations are documented separately and are not applied to the current pack.
- A dedicated survival-compatible large-scale building tool is deferred; the remaining blueprint library is not the new wall system.
- The 40–60 hour progression target remains a balancing target; no live-group playtest has been performed.
