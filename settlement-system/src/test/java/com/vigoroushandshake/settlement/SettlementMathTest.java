package com.vigoroushandshake.settlement;

public final class SettlementMathTest {
    private static int checks;
    private static void check(boolean ok, String name) {
        checks++;
        if (!ok) throw new AssertionError(name);
    }

    public static void main(String[] args) {
        SettlementTier[] tiers = SettlementTier.values();
        check(tiers.length == 6, "six permanent kingdom tiers");
        check(SettlementTier.HAVEN.radius == 32, "Haven radius");
        check(SettlementTier.FRONTIER.radius == 64, "Frontier radius");
        check(SettlementTier.ASCENT.radius == 96, "Ascent radius");
        check(SettlementTier.STRONGHOLD.radius == 128, "Stronghold radius");
        check(SettlementTier.SUMMIT.radius == 192, "Summit radius");
        check(SettlementTier.PINNACLE.radius == 256, "Pinnacle radius");
        check(SettlementTier.HAVEN.buildingLimit == 5, "Haven building capacity");
        check(SettlementTier.FRONTIER.buildingLimit == 7, "Frontier building capacity");
        check(SettlementTier.ASCENT.buildingLimit == 11, "Ascent building capacity");
        check(SettlementTier.STRONGHOLD.buildingLimit == 16, "Stronghold building capacity");
        check(SettlementTier.SUMMIT.buildingLimit == 21, "Summit building capacity");
        check(SettlementTier.PINNACLE.buildingLimit == 24, "Pinnacle building capacity");
        check(SettlementTier.HAVEN.raidWaves == 3, "Haven raid waves");
        check(SettlementTier.FRONTIER.raidWaves == 4, "Frontier raid waves");
        check(SettlementTier.ASCENT.raidWaves == 5, "Ascent raid waves");
        check(SettlementTier.STRONGHOLD.raidWaves == 5, "Stronghold raid waves");
        check(SettlementTier.SUMMIT.raidWaves == 6, "Summit raid waves");
        check(SettlementTier.PINNACLE.raidWaves == 7, "Pinnacle raid waves");
        check(SettlementTier.HAVEN.requiredWatchtowers == 0, "Haven tower requirement");
        check(SettlementTier.FRONTIER.requiredWatchtowers == 1, "Frontier tower requirement");
        check(SettlementTier.ASCENT.requiredWatchtowers == 2, "Ascent tower requirement");
        check(SettlementTier.STRONGHOLD.requiredWatchtowers == 3, "Stronghold tower requirement");
        check(SettlementTier.SUMMIT.requiredWatchtowers == 4, "Summit tower requirement");
        check(SettlementTier.PINNACLE.requiredWatchtowers == 5, "Pinnacle tower requirement");
        check(SettlementTier.HAVEN.raidWinsRequired == 4, "HAVEN total campaign victories");
        check(SettlementTier.FRONTIER.raidWinsRequired == 6, "FRONTIER total campaign victories");
        check(SettlementTier.ASCENT.raidWinsRequired == 8, "ASCENT total campaign victories");
        check(SettlementTier.STRONGHOLD.raidWinsRequired == 11, "STRONGHOLD total campaign victories");
        check(SettlementTier.SUMMIT.raidWinsRequired == 16, "SUMMIT total campaign victories");
        check(SettlementTier.PINNACLE.raidWinsRequired == 0, "PINNACLE total campaign victories");
        check(SettlementTier.HAVEN.standardRaidsRequired() == 3, "HAVEN preparation victories");
        check(SettlementTier.FRONTIER.standardRaidsRequired() == 5, "FRONTIER preparation victories");
        check(SettlementTier.SUMMIT.standardRaidsRequired() == 15, "SUMMIT preparation victories");
        check(SettlementTier.HAVEN.next() == SettlementTier.FRONTIER, "Haven next tier");
        check(SettlementTier.PINNACLE.next() == SettlementTier.PINNACLE, "Pinnacle is maximum");
        check(SettlementTier.fromLegacyOrdinal(0) == SettlementTier.HAVEN, "legacy Outpost migration");
        check(SettlementTier.fromLegacyOrdinal(1) == SettlementTier.FRONTIER, "legacy Settlement migration");
        check(SettlementTier.fromLegacyOrdinal(2) == SettlementTier.STRONGHOLD, "legacy Town migration preserves progress");
        check(SettlementTier.fromLegacyOrdinal(3) == SettlementTier.PINNACLE, "legacy Kingdom migration preserves max tier");
        check(SettlementTier.HAVEN.healthMultiplier() == 1.0D, "Haven leaves vanilla health unchanged");
        check(SettlementTier.PINNACLE.healthMultiplier() < 2.0D, "Pinnacle does not create damage sponges");
        check(SettlementMath.inside(0, 0, 32, 0, 32), "edge inside");
        check(!SettlementMath.inside(0, 0, 33, 0, 32), "outside radius");
        check(SettlementMath.overlaps(0, 0, 24, 47, 0, 24), "territories overlap");
        check(!SettlementMath.overlaps(0, 0, 24, 48, 0, 24), "touching boundaries do not overlap");
        check(SettlementMath.buildingsRequiredFor(SettlementTier.FRONTIER) == 2, "Frontier requirement count");
        check(SettlementMath.buildingsRequiredFor(SettlementTier.PINNACLE) == 6, "Pinnacle requirement count");
        check(SettlementMath.raidThreshold(0) == 100, "base raid threshold");
        check(SettlementMath.raidThreshold(3) == 160, "defense raises raid threshold");
        check(SettlementMath.nextTierIndex(SettlementTier.HAVEN) == 1, "next tier index");
        for (SettlementTier tier : tiers) check(SettlementMath.promotionCostLevels(tier) == 0, "no XP-level kingdom payment " + tier);
        check(SettlementMath.prosperityScore(0, 0, 0, 0) == 0, "empty Haven prosperity");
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
            check(distanceSquared >= 1 && distanceSquared <= 18, "approach is on one of three perimeter rings " + i);
            for (int j = i + 1; j < approaches.length; j++) {
                check(approaches[i][0] != approaches[j][0] || approaches[i][1] != approaches[j][1],
                    "approach offsets are unique " + i + "/" + j);
            }
        }
        check(SettlementMath.watchtowersSpaced(new int[]{0, 20}, new int[]{0, 0}, 2, 16), "spaced watchtowers");
        check(!SettlementMath.watchtowersSpaced(new int[]{0, 10}, new int[]{0, 0}, 2, 16), "clustered watchtowers");
        check(SettlementMath.watchtowersSpaced(new int[]{0}, new int[]{0}, 0, 16), "no tower requirement");
        check(SettlementMath.watchtowersSpaced(new int[]{0, 1, 40}, new int[]{0,0,0},2,16),"alternate valid tower group");
        for(SettlementTier tier:tiers) if(tier!=SettlementTier.PINNACLE)
            check(tier.buildingLimit>=new int[]{2,4,6,10,15,20}[tier.next().ordinal()]+1,"room for next-tier houses and forge "+tier);
        System.out.println("PASS: " + checks + " settlement assertions");
    }
}
