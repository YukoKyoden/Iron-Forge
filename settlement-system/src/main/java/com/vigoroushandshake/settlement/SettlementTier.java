package com.vigoroushandshake.settlement;

public enum SettlementTier {
    OUTPOST("Outpost", 32, 4, 3, 0, 2, 2, 0),
    SETTLEMENT("Settlement", 64, 8, 6, 1, 4, 3, 16),
    TOWN("Town", 128, 16, 12, 3, 8, 4, 32),
    KINGDOM("Kingdom", 256, 32, 24, 5, 12, 5, 48);

    public final String label;
    public final int radius;
    public final int memberLimit;
    public final int buildingLimit;
    public final int requiredWatchtowers;
    public final int defenseCapacity;
    public final int raidWaves;
    public final int watchtowerSpacing;

    SettlementTier(String label, int radius, int memberLimit, int buildingLimit,
                   int requiredWatchtowers, int defenseCapacity, int raidWaves, int watchtowerSpacing) {
        this.label = label;
        this.radius = radius;
        this.memberLimit = memberLimit;
        this.buildingLimit = buildingLimit;
        this.requiredWatchtowers = requiredWatchtowers;
        this.defenseCapacity = defenseCapacity;
        this.raidWaves = raidWaves;
        this.watchtowerSpacing = watchtowerSpacing;
    }

    public SettlementTier next() {
        return ordinal() >= values().length - 1 ? this : values()[ordinal() + 1];
    }
}
