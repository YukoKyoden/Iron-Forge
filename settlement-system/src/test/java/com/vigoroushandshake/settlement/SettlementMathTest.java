package com.vigoroushandshake.settlement;

import java.util.List;

public final class SettlementMathTest {
    private static int checks;
    private static void check(boolean ok, String name) {
        checks++;
        if (!ok) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        check(SettlementTier.OUTPOST.radius == 32, "outpost radius");
        check(SettlementTier.SETTLEMENT.radius == 64, "settlement radius");
        check(SettlementTier.TOWN.radius == 128, "town radius");
        check(SettlementTier.KINGDOM.radius == 256, "kingdom radius");
        check(SettlementTier.OUTPOST.buildingLimit == 3, "outpost building capacity");
        check(SettlementTier.SETTLEMENT.buildingLimit == 6, "settlement building capacity");
        check(SettlementTier.TOWN.buildingLimit == 12, "town building capacity");
        check(SettlementTier.KINGDOM.buildingLimit == 24, "kingdom building capacity");
        check(SettlementTier.OUTPOST.raidWaves == 2, "outpost raid waves");
        check(SettlementTier.SETTLEMENT.raidWaves == 3, "settlement raid waves");
        check(SettlementTier.TOWN.raidWaves == 4, "town raid waves");
        check(SettlementTier.KINGDOM.raidWaves == 5, "kingdom raid waves");
        check(SettlementTier.OUTPOST.requiredWatchtowers == 0, "outpost tower requirement");
        check(SettlementTier.SETTLEMENT.requiredWatchtowers == 1, "settlement tower requirement");
        check(SettlementTier.TOWN.requiredWatchtowers == 3, "town tower requirement");
        check(SettlementTier.KINGDOM.requiredWatchtowers == 5, "kingdom tower requirement");
        check(SettlementTier.TOWN.defenseCapacity == 8, "town defense capacity");
        check(SettlementTier.KINGDOM.defenseCapacity == 12, "kingdom defense capacity");
        check(SettlementTier.TOWN.watchtowerSpacing == 32, "town watchtower spacing");
        check(SettlementTier.KINGDOM.watchtowerSpacing == 48, "kingdom watchtower spacing");
        check(SettlementMath.inside(0, 0, 32, 0, 32), "edge inside");
        check(!SettlementMath.inside(0, 0, 33, 0, 32), "outside radius");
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
        check(SettlementMath.prosperityScore(0, 0, 0, 0) == 0, "empty outpost prosperity");
        check(SettlementMath.prosperityLabel(0).equals("Developing"), "developing prosperity label");
        check(SettlementMath.prosperityLabel(250).equals("Prosperous"), "prosperous label");
        check(SettlementMath.renownLabel(4).equals("Newcomer"), "newcomer renown");
        check(SettlementMath.renownLabel(15).equals("Respected"), "respected renown");
        check(SettlementMath.renownLabel(50).equals("Legendary"), "legendary renown");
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
