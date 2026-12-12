package com.vigoroushandshake.settlement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Small, Minecraft-native advancement checklist. No XP levels, skill trees or food accounting. */
public final class SettlementProgression {
    private SettlementProgression() {}

    private static Map<String, Integer> buildings(SettlementTier target) {
        Map<String, Integer> required = new LinkedHashMap<>();
        switch (target) {
            case FRONTIER -> {
                required.put("blacksmith", 1);
                required.put("watchtower", 1);
            }
            case ASCENT -> {
                required.put("blacksmith", 1);
                required.put("workshop", 1);
                required.put("mine", 1);
                required.put("farm", 1);
                required.put("watchtower", 2);
            }
            case STRONGHOLD -> {
                required.put("blacksmith", 1);
                required.put("workshop", 1);
                required.put("mine", 1);
                required.put("farm", 1);
                required.put("barracks", 1);
                required.put("watchtower", 3);
                required.put("ballista", 1);
                required.put("gatehouse", 1);
            }
            case SUMMIT -> {
                required.put("blacksmith", 1);
                required.put("workshop", 1);
                required.put("mine", 1);
                required.put("farm", 1);
                required.put("barracks", 1);
                required.put("watchtower", 4);
                required.put("ballista", 2);
                required.put("gatehouse", 2);
            }
            case PINNACLE -> {
                required.put("blacksmith", 1);
                required.put("workshop", 1);
                required.put("mine", 1);
                required.put("farm", 1);
                required.put("barracks", 1);
                required.put("palace", 1);
                required.put("watchtower", 5);
                required.put("ballista", 2);
                required.put("gatehouse", 3);
            }
            default -> {}
        }
        return required;
    }

    public static List<String> missingInfrastructure(SettlementData.Settlement settlement, SettlementTier target) {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : buildings(target).entrySet()) {
            int have = settlement.count(entry.getKey());
            if (have < entry.getValue()) {
                missing.add(label(entry.getKey()) + " " + have + "/" + entry.getValue());
            }
        }
        if (target.ordinal() >= SettlementTier.STRONGHOLD.ordinal()) {
            long upgradedBallistas = settlement.positions("ballista").stream()
                .filter(pos -> settlement.ballistaLevel(pos) >= 2).count();
            int requiredUpgraded = target.ordinal() >= SettlementTier.SUMMIT.ordinal() ? 2 : 1;
            if (upgradedBallistas < requiredUpgraded) {
                missing.add("Upgraded ballistas " + upgradedBallistas + "/" + requiredUpgraded);
            }
        }
        List<BlockPos> towers = settlement.positions("watchtower");
        int[] xs = towers.stream().mapToInt(BlockPos::getX).toArray();
        int[] zs = towers.stream().mapToInt(BlockPos::getZ).toArray();
        if (!SettlementMath.watchtowersSpaced(xs, zs, target.requiredWatchtowers, target.watchtowerSpacing)) {
            missing.add("Watchtower spacing (minimum " + target.watchtowerSpacing + " blocks)");
        }
        return missing;
    }

    public static List<String> missingMilitary(SettlementData.Settlement settlement) {
        int needed = settlement.tier().standardRaidsRequired();
        if (settlement.tierRaidVictories() < needed) {
            return List.of("Successful raids " + settlement.tierRaidVictories() + "/" + needed
                + " (the promotion defense is the final raid)");
        }
        return List.of();
    }

    public static List<String> missingWorld(SettlementData.Settlement settlement, SettlementTier target) {
        List<String> missing = new ArrayList<>();
        if (target == SettlementTier.ASCENT && !hasAny(settlement, "nether_fortress", "bastion", "ancient_city")) {
            missing.add("Explore a Nether Fortress, Bastion, or Ancient City (1 of 3)");
        }
        if (target.ordinal() >= SettlementTier.STRONGHOLD.ordinal()
                && !settlement.hasAchievement("nether_fortress")) {
            missing.add("Find a Nether Fortress");
        }
        if (target == SettlementTier.SUMMIT
                && !settlement.hasAchievement("wither_defeated")
                && !settlement.hasAchievement("nether_star_supplied")
                && !settlement.hasAchievement("legacy_promotion_credit")) {
            missing.add("Defeat the Wither or contribute a Nether Star");
        }
        if (target == SettlementTier.PINNACLE) {
            if (!settlement.hasAchievement("ender_dragon_defeated")) missing.add("Defeat the Ender Dragon");
            int alternatives = countAny(settlement, "end_city", "ancient_city", "bastion");
            if (alternatives < 2) missing.add("Complete 2 of 3: End City, Ancient City, Bastion (" + alternatives + "/2)");
        }
        return missing;
    }

    private static boolean hasAny(SettlementData.Settlement settlement, String... keys) {
        return countAny(settlement, keys) > 0;
    }

    private static int countAny(SettlementData.Settlement settlement, String... keys) {
        int count = 0;
        for (String key : keys) if (settlement.hasAchievement(key)) count++;
        return count;
    }

    public static boolean ready(SettlementData data, SettlementData.Settlement settlement) {
        if (settlement == null || settlement.tier() == SettlementTier.PINNACLE) return false;
        SettlementTier target = settlement.tier().next();
        return missingInfrastructure(settlement, target).isEmpty()
            && missingMilitary(settlement).isEmpty()
            && missingWorld(settlement, target).isEmpty()
            && data.territoryCanExpand(settlement, target);
    }

    public static String status(SettlementData data, SettlementData.Settlement settlement) {
        if (settlement == null) return "No settlement selected.";
        if (settlement.tier() == SettlementTier.PINNACLE) return "PINNACLE — maximum kingdom tier reached.";
        SettlementTier target = settlement.tier().next();
        List<String> lines = new ArrayList<>();
        List<String> infra = missingInfrastructure(settlement, target);
        List<String> military = missingMilitary(settlement);
        List<String> world = missingWorld(settlement, target);
        boolean territory = data.territoryCanExpand(settlement, target);
        boolean resources = SettlementCosts.contributionsComplete(settlement, target);
        lines.add("INFRASTRUCTURE: " + (infra.isEmpty() ? "Complete" : String.join(", ", infra)));
        lines.add("MILITARY: " + (military.isEmpty() ? "Complete" : String.join(", ", military)));
        lines.add("WORLD: " + (world.isEmpty() ? "Complete" : String.join(", ", world)));
        lines.add("TERRITORY: " + (territory ? "Clear to expand" : "Expansion overlaps a neighboring kingdom"));
        lines.add("RESOURCES: " + (resources ? "Project supplied" : SettlementCosts.contributionSummary(settlement, target)));
        String result = String.join("  •  ", lines);
        return result.length() > 240 ? result.substring(0, 237) + "..." : result;
    }

    private static String label(String id) {
        return switch (id) {
            case "farm" -> "Farm";
            case "blacksmith" -> "Blacksmith";
            case "mine" -> "Mine";
            case "workshop" -> "Workshop";
            case "barracks" -> "Barracks";
            case "palace" -> "Palace";
            case "watchtower" -> "Watchtower";
            case "ballista" -> "Ballista";
            case "gatehouse" -> "Gatehouse";
            default -> id;
        };
    }
}
