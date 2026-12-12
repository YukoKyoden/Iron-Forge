# 0.8.0 In-Game Test Checklist

Run on a copied SMP world with the same 0.8.0 JAR installed on both client and server. Back up the copy before testing.

## Town Center
- [ ] Open the Town Center and confirm the normal 54-slot Minecraft inventory opens from the Core Inventory button.
- [ ] Deposit and withdraw ordinary items; confirm the inventory is not read-only.
- [ ] Deposit oak, spruce, birch, or other vanilla planks and confirm the overview shows the combined plank count.
- [ ] Confirm inventory changes update the open Town Center display for online settlement members.
- [ ] Confirm the overview shows the current tier, next tier, milestone count, core integrity, tower count, cumulative plank investment, and 64-plank per-tower cost.
- [ ] Start a standard raid from the overview and confirm the raid starts only for a settlement manager when the core is healthy.

## Kingdom Progression
- [ ] Open Kingdom Progression from the Town Center.
- [ ] Confirm all six tiers appear with native Minecraft item/block icons.
- [ ] Confirm the current tier is marked NOW, the next tier NEXT, and future tiers LOCKED.
- [ ] Select the next tier and confirm its requirements list shows completed and incomplete milestones.
- [ ] Confirm requirements include validated building counts, watchtower spacing, successful raids, world objectives, territory expansion, and contributed upgrade materials.
- [ ] Confirm the next tier preview lists territory, member/building/defense capacity, raid waves, enemy health, elite/champion/invader chances, threat description, and unlocks.
- [ ] Select the current tier and confirm its current implications, equipment, loot, and unlocks are displayed.
- [ ] Confirm the promotion defense button appears only when the owner has completed all requirements and no raid is active.
- [ ] Confirm the Back button returns to Town Center and the screen refreshes from server data.

## Defense economy
- [ ] With 63 total vanilla planks in the Town Center, place a Watchtower marker; it should be rejected and no planks should be consumed.
- [ ] With 64 total vanilla planks in the Town Center, place a Watchtower marker; exactly 64 planks should be reserved and construction should begin.
- [ ] Repeat using mixed plank types; all vanilla plank types should count toward the same 64-plank cost.
- [ ] Confirm a second tower requires another 64 planks.
- [ ] Confirm a Ballista tower also requires 64 planks.
- [ ] Confirm the generated tower completes and validates as a Watchtower/Ballista.
- [ ] Test an obstruction, a pre-existing matching tower block, and cancelling a construction project; verify unused materials return to the Town Center or safely drop beside it if the inventory is full.
- [ ] Confirm the overview tower count and cumulative 64-plank investment update after a tower is registered.

## Multiplayer and safety
- [ ] Verify another settlement member sees updated core plank stock and progression data.
- [ ] Verify non-managers cannot start raids or place registered defense markers.
- [ ] Verify protocol 7 clients and servers connect together; mismatched old clients should not silently use the expanded packet.
- [ ] Confirm no live server files or world data were changed during this development update.
