package com.vigoroushandshake.settlement;

public enum SettlementTier {
    OUTPOST("Outpost", 24, 4, 3, 0, 2, 0),
    SETTLEMENT("Settlement", 40, 8, 6, 1, 4, 3),
    TOWN("Town", 56, 16, 9, 2, 6, 4),
    KINGDOM("Kingdom", 72, 32, 12, 3, 9, 5);

    public final String label;
    public final int radius;
    public final int memberLimit;
    public final int buildingLimit;
    public final int requiredWatchtowers;
    public final int defenseCapacity;
    public final int promotionWaves;

    SettlementTier(String label, int radius, int memberLimit, int buildingLimit,
                   int requiredWatchtowers, int defenseCapacity, int promotionWaves) {
        this.label = label;
        this.radius = radius;
        this.memberLimit = memberLimit;
        this.buildingLimit = buildingLimit;
        this.requiredWatchtowers = requiredWatchtowers;
        this.defenseCapacity = defenseCapacity;
        this.promotionWaves = promotionWaves;
    }

    public SettlementTier next() {
        return ordinal() >= values().length - 1 ? this : values()[ordinal() + 1];
    }
}
