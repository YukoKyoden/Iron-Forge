package com.vigoroushandshake.settlement;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-side knobs for world difficulty, defenses and kingdom project costs. */
public final class SettlementConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CITIZEN_MINUTES, CITIZEN_MATERIALS;
    public static final ModConfigSpec.IntValue XP_ASCENT, XP_STRONGHOLD, XP_SUMMIT, XP_PINNACLE;
    public static final ModConfigSpec.IntValue COST_ASCENT, COST_STRONGHOLD, COST_SUMMIT, COST_PINNACLE;
    public static final ModConfigSpec.BooleanValue ENABLE_GEAR_REQUIREMENTS;
    public static final ModConfigSpec.IntValue PLAYER_DIFFICULTY_RADIUS;
    public static final ModConfigSpec.IntValue DEFENSE_AURA_RADIUS;
    public static final ModConfigSpec.DoubleValue MAX_DEFENSE_SPAWN_SUPPRESSION;
    public static final ModConfigSpec.BooleanValue ENABLE_WORLD_DIFFICULTY;
    public static final ModConfigSpec.BooleanValue ENABLE_ELITE_ENCOUNTERS;
    public static final ModConfigSpec.BooleanValue ENABLE_DEFENSE_AURA;

    public static final ModConfigSpec.IntValue FRONTIER_IRON, FRONTIER_STONE_BRICKS, FRONTIER_OAK_LOGS;
    public static final ModConfigSpec.IntValue ASCENT_IRON, ASCENT_COPPER, ASCENT_GOLD, ASCENT_STONE_BRICKS;
    public static final ModConfigSpec.IntValue STRONGHOLD_DIAMONDS, STRONGHOLD_GOLD, STRONGHOLD_EMERALDS, STRONGHOLD_OBSIDIAN;
    public static final ModConfigSpec.IntValue SUMMIT_DIAMONDS, SUMMIT_GOLD, SUMMIT_EMERALDS, SUMMIT_OBSIDIAN, SUMMIT_NETHER_STAR;
    public static final ModConfigSpec.IntValue PINNACLE_DIAMONDS, PINNACLE_EMERALDS, PINNACLE_NETHERITE, PINNACLE_OBSIDIAN, PINNACLE_END_STONE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("citizenship");
        CITIZEN_MINUTES = builder.defineInRange("active_minutes", 120, 1, 1440);
        CITIZEN_MATERIALS = builder.defineInRange("contributed_items", 16, 1, 64);
        builder.pop();
        builder.push("equipment");
        ENABLE_GEAR_REQUIREMENTS = builder.define("enforce_kingdom_gear", true);
        XP_ASCENT = builder.defineInRange("ascent_enchant_xp", 40, 31, 200);
        XP_STRONGHOLD = builder.defineInRange("stronghold_enchant_xp", 50, 31, 200);
        XP_SUMMIT = builder.defineInRange("summit_enchant_xp", 65, 31, 200);
        XP_PINNACLE = builder.defineInRange("pinnacle_enchant_xp", 80, 31, 200);
        COST_ASCENT = builder.defineInRange("ascent_anvil_cost", 8, 1, 100);
        COST_STRONGHOLD = builder.defineInRange("stronghold_anvil_cost", 12, 1, 100);
        COST_SUMMIT = builder.defineInRange("summit_anvil_cost", 16, 1, 100);
        COST_PINNACLE = builder.defineInRange("pinnacle_anvil_cost", 20, 1, 100);
        builder.pop();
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
        builder.push("kingdom_project_costs");
        FRONTIER_IRON = cost(builder, "frontier_iron_ingots", 16);
        FRONTIER_STONE_BRICKS = cost(builder, "frontier_stone_bricks", 32);
        FRONTIER_OAK_LOGS = cost(builder, "frontier_oak_logs", 8);
        ASCENT_IRON = cost(builder, "ascent_iron_ingots", 32);
        ASCENT_COPPER = cost(builder, "ascent_copper_ingots", 16);
        ASCENT_GOLD = cost(builder, "ascent_gold_ingots", 16);
        ASCENT_STONE_BRICKS = cost(builder, "ascent_stone_bricks", 32);
        STRONGHOLD_DIAMONDS = cost(builder, "stronghold_diamonds", 16);
        STRONGHOLD_GOLD = cost(builder, "stronghold_gold_ingots", 32);
        STRONGHOLD_EMERALDS = cost(builder, "stronghold_emeralds", 16);
        STRONGHOLD_OBSIDIAN = cost(builder, "stronghold_obsidian", 16);
        SUMMIT_DIAMONDS = cost(builder, "summit_diamonds", 24);
        SUMMIT_GOLD = cost(builder, "summit_gold_ingots", 32);
        SUMMIT_EMERALDS = cost(builder, "summit_emeralds", 16);
        SUMMIT_OBSIDIAN = cost(builder, "summit_obsidian", 32);
        SUMMIT_NETHER_STAR = cost(builder, "summit_nether_stars_if_wither_not_defeated", 1);
        PINNACLE_DIAMONDS = cost(builder, "pinnacle_diamonds", 32);
        PINNACLE_EMERALDS = cost(builder, "pinnacle_emeralds", 32);
        PINNACLE_NETHERITE = cost(builder, "pinnacle_netherite_ingots", 4);
        PINNACLE_OBSIDIAN = cost(builder, "pinnacle_obsidian", 32);
        PINNACLE_END_STONE = cost(builder, "pinnacle_end_stone_bricks", 32);
        builder.pop();
        SPEC = builder.build();
    }

    private static ModConfigSpec.IntValue cost(ModConfigSpec.Builder builder, String name, int value) {
        return builder.comment("Number of items required for this kingdom upgrade; set to 0 to remove this material.")
            .defineInRange(name, value, 0, 4096);
    }

    private SettlementConfig() {}
}
