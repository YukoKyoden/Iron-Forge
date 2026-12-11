package com.vigoroushandshake.settlement;

public enum SettlementTier {
    OUTPOST("Outpost", 24, 4, 3),
    SETTLEMENT("Settlement", 40, 8, 6),
    TOWN("Town", 56, 16, 9),
    KINGDOM("Kingdom", 72, 32, 12);

    public final String label;
    public final int radius;
    public final int memberLimit;
    public final int buildingLimit;

    SettlementTier(String label, int radius, int memberLimit, int buildingLimit) {
        this.label = label;
        this.radius = radius;
        this.memberLimit = memberLimit;
        this.buildingLimit = buildingLimit;
    }

    public SettlementTier next() {
        return ordinal() >= values().length - 1 ? this : values()[ordinal() + 1];
    }
}
