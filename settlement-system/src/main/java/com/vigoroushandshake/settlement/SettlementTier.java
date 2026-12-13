package com.vigoroushandshake.settlement;

/** Permanent kingdom tiers. Legacy 0.6.x tiers are migrated in SettlementData.load. */
public enum SettlementTier {
    HAVEN("Haven", "Outpost", "A safe beginning. The world remains close to vanilla.", 32, 4, 5, 0, 2, 3, 0, 4),
    FRONTIER("Frontier", "Village", "Better-equipped patrols and larger hostile groups.", 64, 8, 7, 1, 3, 4, 16, 6),
    ASCENT("Ascent", "Established Town", "Iron-equipped enemies and tougher encounters.", 96, 12, 11, 2, 4, 5, 24, 8),
    STRONGHOLD("Stronghold", "Fortified Town", "Elite enemies and occasional enchanted equipment.", 128, 16, 16, 3, 6, 5, 32, 11),
    SUMMIT("Summit", "City", "Diamond-equipped champions and dangerous invaders.", 192, 24, 21, 4, 8, 6, 40, 16),
    PINNACLE("Pinnacle", "Kingdom", "Rare legendary enemies and the strongest invaders.", 256, 32, 24, 5, 12, 7, 48, 0);

    public final String label;
    public final String settlementType;
    public final String threatDescription;
    public final int radius;
    public final int memberLimit;
    public final int buildingLimit;
    public final int requiredWatchtowers;
    public final int defenseCapacity;
    public final int raidWaves;
    public final int watchtowerSpacing;
    /** Total successful raids for this promotion, including the final promotion challenge. */
    public final int raidWinsRequired;

    SettlementTier(String label, String settlementType, String threatDescription, int radius,
                   int memberLimit, int buildingLimit, int requiredWatchtowers,
                   int defenseCapacity, int raidWaves, int watchtowerSpacing, int raidWinsRequired) {
        this.label = label;
        this.settlementType = settlementType;
        this.threatDescription = threatDescription;
        this.radius = radius;
        this.memberLimit = memberLimit;
        this.buildingLimit = buildingLimit;
        this.requiredWatchtowers = requiredWatchtowers;
        this.defenseCapacity = defenseCapacity;
        this.raidWaves = raidWaves;
        this.watchtowerSpacing = watchtowerSpacing;
        this.raidWinsRequired = raidWinsRequired;
    }

    public int standardRaidsRequired() {
        return Math.max(0, raidWinsRequired - 1);
    }

    public double healthMultiplier() {
        return new double[]{1.0D, 1.12D, 1.24D, 1.36D, 1.52D, 1.68D}[ordinal()];
    }

    public String equipmentSummary() {
        return switch (this) {
            case HAVEN -> "Vanilla equipment; normal hostile mobs";
            case FRONTIER -> "Leather and chainmail armor; iron swords and axes";
            case ASCENT -> "More chainmail and iron armor; stronger iron weapons";
            case STRONGHOLD -> "Full iron equipment; occasional enchanted gear";
            case SUMMIT -> "Diamond armor and weapons; champion enemies";
            case PINNACLE -> "Best diamond gear; rare enchanted champions and invaders";
        };
    }

    public String eliteChanceLabel() {
        return new String[]{"0%", "1.2%", "2.2%", "3.5%", "5%", "6.5%"}[ordinal()];
    }

    public String championChanceLabel() {
        return new String[]{"0%", "0%", "0%", "0.4%", "0.9%", "1.4%"}[ordinal()];
    }

    public String invaderChanceLabel() {
        return new String[]{"0%", "0%", "0%", "0%", "0.15%", "0.3%"}[ordinal()];
    }

    public String unlockSummary() {
        return switch (this) {
            case HAVEN -> "Iron gear with a basic blacksmith; first protected territory";
            case FRONTIER -> "Diamond mining tools; expanded housing";
            case ASCENT -> "Diamond weapons and armor; advanced blacksmith";
            case STRONGHOLD -> "Netherite gear, ballista defenses and Nether progression";
            case SUMMIT -> "Enhanced enchantments; Wither progression";
            case PINNACLE -> "Maximum enchantments and Endgame content";
        };
    }

    public String lootSummary() {
        return switch (this) {
            case HAVEN -> "Vanilla drops";
            case FRONTIER -> "Occasional chainmail and iron equipment";
            case ASCENT -> "Better iron gear and uncommon materials";
            case STRONGHOLD -> "Rare enchanted equipment and elite drops";
            case SUMMIT -> "Diamond equipment, Silver Coins and rare materials";
            case PINNACLE -> "Champion equipment, Silver Coins and rare diamond drops";
        };
    }

    public SettlementTier next() {
        return ordinal() >= values().length - 1 ? this : values()[ordinal() + 1];
    }

    /** 0.6.x order: Outpost, Settlement, Town, Kingdom. Preserve attained progress. */
    public static SettlementTier fromLegacyOrdinal(int oldTier) {
        return switch (Math.max(0, Math.min(3, oldTier))) {
            case 1 -> FRONTIER;
            case 2 -> STRONGHOLD;
            case 3 -> PINNACLE;
            default -> HAVEN;
        };
    }
}
