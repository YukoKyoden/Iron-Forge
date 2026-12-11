# Hearth & Climate 0.1.11
Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21.
Install on both the client and dedicated server. This is a standalone rebuild because the original 0.1.10 source is not present in the connected GitHub repository; the behavior below follows the established Hearth & Climate design.
## Mechanics
- Ambient temperature responds to biome, time of day, rain, altitude, water, nearby fire/campfires/lava, and worn armor.
- Cold gradually slows players; prolonged severe cold causes freezing damage and frostbite-like penalties.
- Heat increases hunger exhaustion and hydration loss; severe heat causes darkness, nausea and temporary movement impairment.
- Hydration drains slowly (roughly three 32-minute days from full under normal conditions); hot environments accelerate it. Players can drink directly from source water with an empty hand.
- Fatigue accumulates over several in-game days. Beds work at night as usual; daytime rest is permitted and lasts about 20 seconds.
- The temperature, water and rest HUD uses NeoForge's registered GUI-layer API.
## Configuration
The server creates `config/hearthclimate.properties` on first launch. Restart after editing. HUD visibility is client-side; survival mechanics are server-authoritative.
## Development
Run `gradle clean build` with Java 21 and Gradle 8.10.2. The build runs pure logic assertions and produces `build/libs/hearth-and-climate-0.1.11.jar`.
