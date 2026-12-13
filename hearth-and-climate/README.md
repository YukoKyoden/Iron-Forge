# Hearth & Climate 0.1.11
Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
This source rebuild is based on the 0.1.10 reference JAR. It preserves the existing `hearthclimate` player-data key and its lowercase fields so upgrades retain temperature, water, awake time, cold damage and frostbite state.
## Survival systems
- Temperature ranges from -90 to +90. Biomes, night, underground exposure, armor, movement, water, nearby visible fire and combat warmth influence ambient temperature.
- Cold progresses through slowness, temporary maximum-heart loss and permanent frostbite. Warming up gradually restores cold-related heart loss; frostbite remains persistent.
- Heat increases thirst and eventually consumes hunger. Severe heat causes darkness; extreme heat can cause a brief blackout.
- Water is consumed gradually, faster in hot conditions. Drink a water bottle or crouch while looking at a source-water block to hydrate; drinking also cools the player.
- Awake time accumulates independently of world time. Normal night sleep remains vanilla; daytime naps are allowed when the bed area is safe and last 20 seconds.
- The HUD shows a temperature gauge, exposure vignette, thirst bar and exhaustion bar.
## Commands
- `/climate` reports current temperature condition, thirst, cold-heart loss, frostbite and awake time.
## Compatibility
Install on both client and dedicated server. Minecraft 1.21.1 / NeoForge 21.1.268. Back up a test world before updating.
