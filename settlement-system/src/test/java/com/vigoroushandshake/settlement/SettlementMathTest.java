package com.vigoroushandshake.settlement;

import java.util.List;
import net.minecraft.core.BlockPos;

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
        check(SettlementMath.watchtowersSpaced(List.of(new BlockPos(0, 64, 0), new BlockPos(20, 64, 0)), 2, 16), "spaced watchtowers");
        check(!SettlementMath.watchtowersSpaced(List.of(new BlockPos(0, 64, 0), new BlockPos(10, 64, 0)), 2, 16), "clustered watchtowers");
        check(SettlementMath.wallLine(new BlockPos(0, 64, 0), new BlockPos(3, 64, 0), 3).size() == 12, "wall line block count");
        System.out.println("PASS: " + checks + " settlement assertions");
    }
}
