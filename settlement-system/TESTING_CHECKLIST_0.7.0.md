# Settlement System 0.7.0 — In-game test checklist
**Target:** Minecraft Java 1.21.1 · NeoForge 21.1.268 · Java 21.
**Important:** Run this on a copied world and a copied client profile. Do not test migration on the live SMP world.
## 0. Test setup
- [ ] Back up the world, player data, server configs and existing mods folder.
- [ ] Install the same 0.7.0 JAR on the test server and every test client.
- [ ] Start the server and clients; confirm no missing dependency, registry, texture, model or mixin errors.
- [ ] Confirm `config/settlement_system-server.toml` is generated and the world-difficulty, defense and kingdom-cost sections load.
- [ ] Confirm the old Hearth & Hunger and Hearth & Climate mods still start and sync.
## 1. Existing-world migration
- [ ] Load a copy containing one settlement of each legacy tier.
- [ ] Verify Outpost → Haven, Settlement → Frontier, Town → Stronghold and Kingdom → Pinnacle.
- [ ] Verify claim centers, saved radii, names, leaders, members, buildings, health and Prosperity/Renown are preserved.
- [ ] Verify existing in-progress raids receive the intended tier mapping and can finish.
- [ ] Verify existing paid promotion materials are not charged a second time.
- [ ] Open Legacy Supplies as leader/steward; withdraw old items successfully.
- [ ] Verify players cannot deposit new items into Legacy Supplies, including via hoppers.
- [ ] Verify no new build, repair or kingdom-upgrade flow uses Legacy Supplies.
## 2. New settlement and multiplayer membership
- [ ] Create a fresh Town Center and set a kingdom name.
- [ ] Confirm the claim is protected and its center/boundary appear on Xaero's map.
- [ ] Invite a second player; verify they join and the member list updates for everyone online.
- [ ] Verify Leader, Officer/Steward and Member permissions: only the leader promotes/renames; officers can manage allowed structures; members can contribute and participate.
- [ ] Join with a player who already has Nether/End advancements and verify eligible milestones sync into the kingdom.
- [ ] Verify personal Silver Coins and inventories are not shared.
## 3. Building registration and function
For each marker, test a valid structure, a missing requirement, and restoration after a required block is replaced.
- [ ] Farm: farmland, crop and lighting validate; removing one makes it pending; restoring it reactivates it.
- [ ] Farm function: crops within 24 blocks of an active Farm receive the intended modest growth bonus; crops farther away do not. No food/crop totals are tracked.
- [ ] Blacksmith: furnace/blast furnace, anvil, smithing table and storage validate.
- [ ] Mine: stone/deepslate, ladder/rail and storage validate.
- [ ] Mine function: pickaxe-mineable blocks within 24 blocks of an active Mine receive the 15% mining-speed bonus; outside the radius they do not.
- [ ] Workshop: crafting table, workstation and storage validate.
- [ ] Barracks: two beds, storage and armory/training feature validate.
- [ ] Palace: bell, bed and required decorative/material blocks validate.
- [ ] Watchtower, Ballista, Gatehouse, Trap and other existing defense registrations still work.
- [ ] Breaking a required block makes the building pending; replacing it reactivates the building.
- [ ] Verify missing-requirement messages identify the missing structure features.
## 4. Blueprint and construction escrow
- [ ] Place a wall blueprint and inspect the preview before confirmation.
- [ ] Confirm the blueprint and verify construction advances over time.
- [ ] Confirm tower and ballista tower anchors build the intended structures.
- [ ] Verify blueprint/tower materials are taken from the builder's personal inventory.
- [ ] Cancel a project; verify unplaced materials return to the builder or drop at the Town Center if the builder is offline/inventory-full.
- [ ] Upgrade a ballista using the upgrader's personal inventory; verify range and damage improve.
- [ ] Verify the displayed ballista range matches its effective range.
- [ ] Verify no blueprint, tower or ballista upgrade materials are deposited into the legacy container.
## 5. Six-tier advancement
Test each promotion with both satisfied and unsatisfied requirements.
- [ ] Haven → Frontier: Blacksmith, Watchtower, required resources and first successful promotion defense.
- [ ] Frontier → Ascent: Workshop, Mine, required Farm/defenses, project resources and one of Nether Fortress/Bastion/Ancient City.
- [ ] Ascent → Stronghold: Barracks, three spaced Watchtowers, active Ballista and Nether Fortress milestone.
- [ ] Stronghold → Summit: advanced defenses, Wither defeat or configured Nether Star alternative, elite promotion defense and rare resources.
- [ ] Summit → Pinnacle: Palace, five Watchtowers, two Ballistas, three Gatehouses, two upgraded Ballistas, Ender Dragon and two of End City/Ancient City/Bastion.
- [ ] Verify each project displays the current required materials and contributed/remaining amounts.
- [ ] Verify members can contribute materials from personal inventories.
- [ ] Verify project contributions are saved to the active tier project, not a communal warehouse.
- [ ] Verify configured material amounts update the requirements; setting a material to 0 removes it.
- [ ] Verify setting Summit Nether Star cost to 0 makes Wither defeat mandatory.
- [ ] Verify an already recorded Wither defeat or Nether Star milestone does not require carrying the drop again.
- [ ] Verify the five promotion tiers require 1 + 2 + 2 + 2 + 3 = 10 successful raids total.
- [ ] Verify a failed raid grants no raid credit and does not reduce the earned kingdom tier or erase project contributions.
- [ ] Verify a successful promotion defense permanently advances the tier and unlock summary.
## 6. Raids and defense consequences
- [ ] Start an ordinary raid with the raid command at tiers where preparation raids are available.
- [ ] Start a promotion defense through the Town Center upgrade action after all non-raid requirements are met.
- [ ] Verify raid wave counts and mob composition rise with the target tier.
- [ ] Verify mobs path toward the Town Center through/around player-built defenses without destroying the whole town.
- [ ] Verify the Town Center health system, damage feedback, failure and repair path.
- [ ] Verify Town Center repair consumes the repairer's personal materials and existing repair cost, not legacy supplies.
- [ ] Verify destroyed watchtowers/ballistas must be rebuilt or repaired.
- [ ] Verify victory grants military reputation, raid history and rewards.
- [ ] Verify failure does not remove kingdom progression.
- [ ] Test the scheduled PvP vulnerability window: hostile player damage is blocked outside the active raid window and permitted for participating attacker/defender members during it.
- [ ] Verify block placement/break protection remains active during the PvP window.
## 7. Player-local hostile difficulty
Use separate test players with Haven, Frontier, Ascent, Stronghold, Summit and Pinnacle home settlements.
- [ ] Spawn natural hostile mobs near each player and verify tier-appropriate health/equipment.
- [ ] Move each player far from their settlement; verify their difficulty tier follows them.
- [ ] Place two differently tiered players in separate areas; verify a distant high-tier player does not scale the whole server.
- [ ] Place two differently tiered players near the same spawn area; verify the nearest relevant player tier is used.
- [ ] Verify mob health remains reasonable and does not become damage-sponge scaling.
- [ ] Verify zombie armor/weapons, skeleton bows, pillager crossbows, vindicator weapons, drowned/husk/spider/witch/creeper scaling.
- [ ] Verify enchanted equipment is occasional and uses ordinary vanilla enchantments.
- [ ] Verify Elite/Champion/Invader rarity, names, announcements, and one recognizable ability.
- [ ] Verify higher-tier elite loot can include existing Simply Swords weapons without adding a large new item set.
- [ ] Verify nearby registered defenses suppress some natural spawns only around the settlement.
- [ ] Change server config radii/chances and confirm the new values take effect after restart.
## 8. World achievements
- [ ] Find a Nether Fortress and verify the milestone records permanently.
- [ ] Loot a Bastion and verify the milestone records permanently.
- [ ] Complete the Ancient City exploration challenge and verify it records.
- [ ] Reach an End City / obtain Elytra and verify the milestone records.
- [ ] Defeat the Wither and verify the kingdom milestone records.
- [ ] Test the Nether Star contribution alternative; verify the milestone remains recorded after the star is consumed.
- [ ] Defeat the Ender Dragon and verify the kingdom milestone records.
- [ ] Relog and verify milestones remain saved.
- [ ] Invite a player who completed milestones earlier; verify their saved advancement/stat history is imported.
- [ ] Verify nearby online kingdom members receive shared boss milestones under the participation rules.
## 9. Silver Coins, bounties and contracts
- [ ] Verify Silver Coin texture, item name, stack behavior and inventory transfer.
- [ ] Verify eligible elite/raid rewards grant personal coins.
- [ ] Place and list a player bounty; verify the target kill awards coins to the claimant and removes the bounty.
- [ ] Verify bounties cannot spend another player's coins.
- [ ] List, accept and claim each available contract type.
- [ ] Verify incomplete contracts cannot be claimed and rewards are paid once.
- [ ] Verify coins cannot be used to pay for kingdom upgrades or change tier.
- [ ] Verify no bank, exchange or additional currency denomination exists.
## 10. Town Center UI and synchronization
- [ ] Verify the Town Center block opens the Minecraft-style management screen.
- [ ] Verify the kingdom name and Silver Coin crest appear in the header.
- [ ] Verify Overview, Project, Buildings, Raids, Threat and Members tabs fit at normal GUI scale.
- [ ] Verify the Project tab shows material requirements, project status and the contribution action.
- [ ] Verify the Threat tab shows tier, description, equipment/health progression, elite/invader/loot summary and next unlocks.
- [ ] Verify the Buildings tab distinguishes active and pending registrations and explains missing requirements.
- [ ] Verify the Raids tab shows current progress, goal, rating and recent result.
- [ ] Verify all online kingdom members receive updates after contributions, building changes, raid outcomes and milestones.
- [ ] Test at GUI scales 2–4 and smaller window sizes; check no clipped text, overlapping buttons or dead controls.
- [ ] Verify legacy item recovery is disabled for ordinary members and remains withdraw-only for leaders/stewards.
## 11. Performance, compatibility and stability
- [ ] Test with at least 3 settlements and several online players at different tiers.
- [ ] Run repeated raids and natural spawning for 30+ minutes; monitor TPS and server logs.
- [ ] Verify building validation does not perform full-world scans on every block placement.
- [ ] Verify no crash on player join/leave, settlement invite, raid win/fail, world save/reload or dimension travel.
- [ ] Verify no missing marker, coin, Town Center, ballista or blueprint textures/models.
- [ ] Verify Xaero overlay works on client without adding a server-side Xaero dependency.
- [ ] Verify Hearth & Hunger and Hearth & Climate HUD/sync remain unaffected.
- [ ] Restart the test server and confirm all project contributions, achievements, tier data, raid history and territory data persist.
## 12. Release gate
- [ ] All automated CI jobs pass.
- [ ] All migration and multiplayer checks above pass on a copied world.
- [ ] No unresolved crash, missing texture, or data-loss issue remains.
- [ ] Export matching client and server modpacks.
- [ ] Only after explicit approval, schedule a live-server maintenance window and deploy with a fresh backup.
