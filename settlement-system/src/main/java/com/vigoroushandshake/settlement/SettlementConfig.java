package com.vigoroushandshake.settlement;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-side knobs for world difficulty and settlement defensive auras. */
public final class SettlementConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue PLAYER_DIFFICULTY_RADIUS;
    public static final ModConfigSpec.IntValue DEFENSE_AURA_RADIUS;
    public static final ModConfigSpec.DoubleValue MAX_DEFENSE_SPAWN_SUPPRESSION;
    public static final ModConfigSpec.BooleanValue ENABLE_WORLD_DIFFICULTY;
    public static final ModConfigSpec.BooleanValue ENABLE_ELITE_ENCOUNTERS;
    public static final ModConfigSpec.BooleanValue ENABLE_DEFENSE_AURA;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("world_difficulty");
        ENABLE_WORLD_DIFFICULTY = builder.comment("Scale natural hostile mobs using the nearest nearby player's Home Settlement tier.")
            .define("enable_world_difficulty", true);
        PLAYER_DIFFICULTY_RADIUS = builder.comment("Maximum distance in blocks to consider a nearby player's kingdom tier.")
            .defineInRange("player_difficulty_radius", 128, 16, 512);
        ENABLE_ELITE_ENCOUNTERS = builder.comment("Allow rare Elite, Champion and Invader hostile mobs.")
            .define("enable_elite_encounters", true);
        builder.pop();
        builder.push("settlement_defenses");
        ENABLE_DEFENSE_AURA = builder.comment("Let nearby registered watchtowers, ballistas and traps suppress some natural hostile spawns around the Town Center.")
            .define("enable_defense_aura", true);
        DEFENSE_AURA_RADIUS = builder.comment("Radius around the Town Center where registered defenses can suppress natural hostile spawns.")
            .defineInRange("defense_aura_radius", 48, 8, 128);
        MAX_DEFENSE_SPAWN_SUPPRESSION = builder.comment("Maximum fraction of natural hostile spawns suppressed by nearby defenses.")
            .defineInRange("max_defense_spawn_suppression", 0.55D, 0.0D, 0.9D);
        builder.pop();
        SPEC = builder.build();
    }

    private SettlementConfig() {}
}
