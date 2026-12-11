package com.vigoroushandshake.settlement;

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
        System.out.println("PASS: " + checks + " settlement assertions");
    }
}
