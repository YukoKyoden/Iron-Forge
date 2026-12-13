# Hearth & Hunger 0.1.9
Minecraft 1.21.1, NeoForge 21.1.268, Java 21. Independent of Iron Forge.
Build with Gradle 8.10.2: `gradle clean build`. Install the same JAR on both client and server.
Farmer's Delight is optional. Other food mods are classified by item ID with overrides in `config/hearthhunger.properties`; unknown foods remain basic unless explicitly overridden.
Features: 32-minute daylight cycle, activity-based hunger, countdown/activity HUD, meal bonuses and digestion, vanilla food balancing, stack limits, and custom natural regeneration.
## 0.1.9
- Replaces the old post-HUD event renderer with a registered NeoForge GUI layer. This is the supported 1.21.1 HUD path and keeps the status panel above vanilla HUD layers.
- Retains the existing compact activity/timer layout and configurable offsets.
- Updates the development target to the pack's NeoForge 21.1.268 runtime.
- Keeps all hunger, meal, regeneration, and persistent player-data mechanics from 0.1.6 unchanged.
## Compatibility
- Minecraft 1.21.1 / NeoForge 21.1.268.
- Install on the client and dedicated server.
- Back up a test world before changing food stack limits or natural regeneration behavior.
