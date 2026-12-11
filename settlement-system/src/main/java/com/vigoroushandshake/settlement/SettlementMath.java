package com.vigoroushandshake.settlement;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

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

    public static boolean watchtowersSpaced(List<BlockPos> positions, int required, int minDistance) {
        if (positions.size() < required) return false;
        int minSq = minDistance * minDistance;
        for (int i = 0; i < required; i++) {
            for (int j = i + 1; j < required; j++) {
                if (positions.get(i).distSqr(positions.get(j)) < minSq) return false;
            }
        }
        return true;
    }

    public static List<BlockPos> wallLine(BlockPos start, BlockPos end, int height) {
        List<BlockPos> result = new ArrayList<>();
        int dx = end.getX() - start.getX();
        int dz = end.getZ() - start.getZ();
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0D : i / (double)steps;
            int x = (int)Math.round(start.getX() + dx * t);
            int z = (int)Math.round(start.getZ() + dz * t);
            int y = Math.min(start.getY(), end.getY());
            BlockPos base = new BlockPos(x, y, z);
            for (int h = 0; h < height; h++) {
                BlockPos pos = base.above(h);
                if (result.isEmpty() || !result.get(result.size() - 1).equals(pos)) result.add(pos);
            }
        }
        return result;
    }

    public static int promotionCostLevels(SettlementTier target) {
        return switch (target) {
            case SETTLEMENT -> 15;
            case TOWN -> 30;
            case KINGDOM -> 50;
            default -> 0;
        };
    }
}
