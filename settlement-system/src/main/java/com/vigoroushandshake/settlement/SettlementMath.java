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

    /** Kept for old UI callers; tier-specific named requirements live in SettlementProgression. */
    public static int buildingsRequiredFor(SettlementTier target) {
        return switch (target) {
            case HAVEN -> 0;
            case FRONTIER -> 2;
            case ASCENT -> 3;
            case STRONGHOLD -> 4;
            case SUMMIT -> 5;
            case PINNACLE -> 6;
        };
    }

    public static int raidThreshold(int defenseBuildings) {
        return 100 + Math.max(0, defenseBuildings) * 20;
    }

    public static int nextTierIndex(SettlementTier current) {
        return Math.min(SettlementTier.values().length - 1, current.ordinal() + 1);
    }

    public static boolean watchtowersSpaced(int[] xs, int[] zs, int required, int minDistance) {
        if (xs == null || zs == null || xs.length != zs.length || xs.length < required) return false;
        long minSq = (long)minDistance * minDistance;
        for (int i = 0; i < required; i++) {
            for (int j = i + 1; j < required; j++) {
                long dx = (long)xs[i] - xs[j], dz = (long)zs[i] - zs[j];
                if (dx * dx + dz * dz < minSq) return false;
            }
        }
        return true;
    }

    /** Experience levels are intentionally not used as a kingdom currency. */
    public static int promotionCostLevels(SettlementTier target) { return 0; }

    public static int prosperityScore(int tier, int buildings, int defenseStructures, int treasuryValue) {
        int safeTier = Math.max(0, Math.min(5, tier));
        int safeBuildings = Math.max(0, buildings);
        int safeDefense = Math.max(0, defenseStructures);
        int safeTreasury = Math.max(0, treasuryValue);
        return safeTier * 80 + safeBuildings * 16 + safeDefense * 10 + Math.min(250, safeTreasury / 8);
    }

    public static String prosperityLabel(int score) {
        if (score >= 700) return "Flourishing";
        if (score >= 450) return "Wealthy";
        if (score >= 250) return "Prosperous";
        if (score >= 100) return "Established";
        return "Developing";
    }

    public static String renownLabel(int raidVictories) {
        if (raidVictories >= 50) return "Legendary";
        if (raidVictories >= 30) return "Renowned";
        if (raidVictories >= 15) return "Respected";
        if (raidVictories >= 5) return "Known";
        return "Newcomer";
    }

    public static int raidSpawnRadius(int targetTierRadius, int ringIndex, int ringCount) {
        if (targetTierRadius < 0 || ringCount < 1) throw new IllegalArgumentException("Invalid raid spawn ring");
        int ring = Math.max(0, Math.min(ringCount - 1, ringIndex));
        return targetTierRadius + 16 + (int)Math.round(64.0D * ring / Math.max(1, ringCount - 1));
    }

    public static int[][] raidApproachOffsets() {
        int[][] directions = {
            {0, -1}, {1, -1}, {1, 0}, {1, 1},
            {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
        };
        int[][] offsets = new int[directions.length * 3][2];
        int index = 0;
        for (int radius = 3; radius <= 5; radius++) {
            for (int[] direction : directions) {
                offsets[index][0] = direction[0] * radius;
                offsets[index][1] = direction[1] * radius;
                index++;
            }
        }
        return offsets;
    }
}
