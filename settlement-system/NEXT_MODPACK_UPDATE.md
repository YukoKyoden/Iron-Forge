# The Vigorous Handshake — next modpack update plan
This is a planning note only. Do not change the running PebbleHost server or the currently exported pack without a separate approval and a tested replacement export.
## Requested removals
- Apothic Spawners.
- Lightman's Currency.
- Sophisticated Backpacks.
- Swinging Hanging Signs.
- Weather Glass.
The recorded 0.1.31 client export in the Library includes Apothic Spawners and Lightman's Currency. Newer client logs show Sophisticated Backpacks, Swinging Hanging Signs and Weather Glass in the client pack; the latest server log confirms Sophisticated Backpacks and Sophisticated Core on the server, while the two presentation mods appear client-side. Treat these as planned next-pack removals, not live-server changes. Remove Sophisticated Core only after checking whether any other installed mod depends on it.
## Apotheosis dependency decision
The current 1.21.1 NeoForge Apotheosis project declares Placebo, Patchouli, Apothic Attributes, Apothic Spawners and Apothic Enchanting as required dependencies. Apothic Enchanting itself requires Placebo and Apothic Attributes. Therefore Apothic Spawners cannot simply be removed while retaining the current Apotheosis build.
Recommended direction for this pack:
1. Remove Apotheosis, Apothic Spawners and Apothic Enchanting together if the goal is to replace their RPG equipment progression with the custom Settlement System.
2. After exporting the exact pack dependency graph, check whether any remaining mod requires Apothic Attributes or Placebo. Remove those libraries only if no remaining mod depends on them.
3. Patchouli is listed as a required Apotheosis dependency, but the project notes it is technically optional unless you want the Chronicle of Shadows. Keep it until the remaining pack dependencies are checked.
4. Sophisticated Backpacks requires Sophisticated Core; remove the Core library only if the full remaining mod list has no other dependent. <https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks/relations/dependencies>
5. Keep the Apotheosis-style visible threat progression as inspiration only. The custom system now supplies tier names, local threat scaling, elites, champions, invaders and loot progression; do not add affixes, gems, sockets, reforging or a second equipment-rarity economy.
## Preserve
- Epic Knights.
- Simply Swords.
- Simply Bows.
- Better Combat.
- L_Ender's Cataclysm.
- Mowzie's Mobs.
- Dragons of Berk.
- Existing exploration/structure content where it does not create excessive overlap.
Do not add dozens of new mods. Prefer integrating the current mod list with the custom Settlement System.
## Dependency notes
- Apotheosis requires Apothic Spawners, Apothic Enchanting, Apothic Attributes, Placebo and Patchouli on the current 1.21.1 NeoForge release. <https://www.curseforge.com/minecraft/mc-mods/apotheosis>
- Apothic Enchanting requires Placebo and Apothic Attributes. <https://www.curseforge.com/minecraft/mc-mods/apothic-enchanting/relations/dependencies>
- Apothic Attributes requires Placebo. <https://www.curseforge.com/minecraft/mc-mods/apothic-attributes/relations/dependencies>
- Cataclysm's current 1.21.1 NeoForge release requires Curios API and Lionfish API; preserve both while retaining Cataclysm. <https://www.curseforge.com/minecraft/mc-mods/lendercataclysm/relations/dependencies>
- Mowzie's Mobs requires GeckoLib; preserve it while retaining Mowzie's Mobs. <https://www.curseforge.com/minecraft/mc-mods/mowzies-mobs/relations/dependencies>
