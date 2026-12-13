# 0.8.0 — Town Center Command & World Tier UI

## Added
- A dedicated Minecraft-native Kingdom Progression screen inspired by Apotheosis World Tiers.
- A six-tier selector showing the current kingdom level, next level, locked future tiers, and tier-specific implications.
- A live milestone checklist for the next promotion, including infrastructure counts, watchtower spacing, raid victories, world objectives, territory expansion, and contributed upgrade materials.
- Tier implications for territory radius, member/building/defense capacity, raid waves, hostile health, elite/champion/invader chances, equipment, loot, and unlocks.
- Town Center overview now highlights the current tier, next upgrade, milestone completion, core integrity, defense stock, and raid controls.
- A Start Raid action directly on the Town Center overview.
- Live shared-core plank stock display.

## Changed
- Watchtower and ballista scaffold construction costs exactly 64 planks per tower.
- Any vanilla plank type is accepted; materials are withdrawn from the shared Town Center inventory.
- Cancelling or skipping already-present tower blocks returns unused plank materials to the Town Center, preserving their original wood types.
- Core inventory changes refresh the Town Center's stock and treasury display for online settlement members.
- Network protocol version bumped to 7 for the expanded Town Center data payload.

## Art and presentation
- Tier icons use native Minecraft item/block artwork.
- Panels, selection markers, requirement rows, status colors, and progress details use the settlement system's pixel-style Minecraft GUI treatment.

## Validation
- GitHub Actions builds and logic tests must pass for all three survival modules.
- In-game UI, shared inventory behavior, tower construction, and copied-world safety still require manual testing before live deployment.
