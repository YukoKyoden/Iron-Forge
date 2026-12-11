package com.vigoroushandshake.settlement;

public final class SettlementMath {
    private SettlementMath() {}

    public static boolean inside(int centerX, int centerZ, int x, int z, int radius) {
        long dx = (long)x - centerX, dz = (long)z - centerZ;
        return dx * dx + dz * dz <= (long)radius * radius;
    }

    public static boolean overlaps(int ax, int az, int ar, int bx, int bz, int br) {
        long dx = (long)ax - bx, dz = (long)az - bz;
        long reach = (long)ar + br;
        return dx * dx + dz * dz < reach * reach;
    }

    public static int buildingsRequiredFor(SettlementTier target) {
        return target.ordinal();
    }

    public static int raidThreshold(int defenseBuildings) {
        return 100 + Math.max(0, defenseBuildings) * 20;
    }

    public static int nextTierIndex(SettlementTier current) {
        return Math.min(SettlementTier.values().length - 1, current.ordinal() + 1);
    }
}
