package com.vigoroushandshake.settlement;

import java.util.List;

public final class SettlementMathTest {
    private static int checks;
    private static void check(boolean ok, String name) {
        checks++;
        if (!ok) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        check(SettlementTier.OUTPOST.radius == 24, "outpost radius");
        check(SettlementTier.SETTLEMENT.radius == 40, "settlement radius");
        check(SettlementTier.TOWN.radius == 56, "town radius");
        check(SettlementTier.KINGDOM.radius == 72, "kingdom radius");
        check(SettlementTier.OUTPOST.requiredWatchtowers == 0, "outpost tower requirement");
        check(SettlementTier.SETTLEMENT.requiredWatchtowers == 1, "settlement tower requirement");
        check(SettlementTier.TOWN.requiredWatchtowers == 2, "town tower requirement");
        check(SettlementTier.KINGDOM.requiredWatchtowers == 3, "kingdom tower requirement");
        check(SettlementTier.KINGDOM.defenseCapacity == 9, "kingdom defense capacity");
        check(SettlementMath.inside(0, 0, 24, 0, 24), "edge inside");
        check(!SettlementMath.inside(0, 0, 25, 0, 24), "outside radius");
        check(SettlementMath.overlaps(0, 0, 24, 47, 0, 24), "territories overlap");
        check(!SettlementMath.overlaps(0, 0, 24, 48, 0, 24), "touching boundaries do not overlap");
        check(SettlementMath.buildingsRequiredFor(SettlementTier.SETTLEMENT) == 1, "settlement requires one of each");
        check(SettlementMath.buildingsRequiredFor(SettlementTier.TOWN) == 2, "town requires two of each");
        check(SettlementMath.buildingsRequiredFor(SettlementTier.KINGDOM) == 3, "kingdom requires three of each");
        check(SettlementMath.raidThreshold(0) == 100, "base raid threshold");
        check(SettlementMath.raidThreshold(3) == 160, "defense raises raid threshold");
        check(SettlementMath.nextTierIndex(SettlementTier.OUTPOST) == 1, "next tier index");
        check(SettlementMath.promotionCostLevels(SettlementTier.SETTLEMENT) == 15, "settlement promotion level cost");
        check(SettlementMath.promotionCostLevels(SettlementTier.TOWN) == 30, "town promotion level cost");
        check(SettlementMath.promotionCostLevels(SettlementTier.KINGDOM) == 50, "kingdom promotion level cost");
        check(SettlementMath.raidSpawnRadius(40, 0, 6) == 56, "raid spawn starts outside next-tier claim");
        check(SettlementMath.raidSpawnRadius(40, 5, 6) == 120, "raid spawn outer ring");
        check(SettlementMath.raidSpawnRadius(40, 3, 6) > SettlementMath.raidSpawnRadius(40, 2, 6), "raid spawn rings expand");
        int[][] approaches = SettlementMath.raidApproachOffsets();
        check(approaches.length == 24, "24 ground-aware town center approaches");
        for (int i = 0; i < approaches.length; i++) {
            int distanceSquared = approaches[i][0] * approaches[i][0] + approaches[i][1] * approaches[i][1];
            check(distanceSquared >= 9 && distanceSquared <= 50, "approach is on one of three perimeter rings " + i);
            for (int j = i + 1; j < approaches.length; j++) {
                check(approaches[i][0] != approaches[j][0] || approaches[i][1] != approaches[j][1],
                    "approach offsets are unique " + i + "/" + j);
            }
        }
        check(SettlementMath.watchtowersSpaced(new int[]{0, 20}, new int[]{0, 0}, 2, 16), "spaced watchtowers");
        check(!SettlementMath.watchtowersSpaced(new int[]{0, 10}, new int[]{0, 0}, 2, 16), "clustered watchtowers");
        check(SettlementMath.watchtowersSpaced(new int[]{0}, new int[]{0}, 0, 16), "no tower requirement");
        System.out.println("PASS: " + checks + " settlement assertions");
    }
}
