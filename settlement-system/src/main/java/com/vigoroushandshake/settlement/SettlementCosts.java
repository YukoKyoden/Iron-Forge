package com.vigoroushandshake.settlement;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SettlementCosts {
    private SettlementCosts() {}

    /** No XP-level payments: progression is paid for with gathered building materials only. */
    public static int levels(SettlementTier target) { return 0; }

    public static Map<Item, Integer> materials(SettlementTier target) {
        return materials(target, null);
    }

    public static Map<Item, Integer> materials(SettlementTier target, SettlementData.Settlement settlement) {
        Map<Item, Integer> cost = new LinkedHashMap<>();
        switch (target) {
            case FRONTIER -> {
                cost.put(Items.IRON_INGOT, 16);
                cost.put(Items.STONE_BRICKS, 32);
                cost.put(Items.OAK_LOG, 8);
            }
            case ASCENT -> {
                cost.put(Items.IRON_INGOT, 32);
                cost.put(Items.COPPER_INGOT, 16);
                cost.put(Items.GOLD_INGOT, 16);
                cost.put(Items.STONE_BRICKS, 32);
            }
            case STRONGHOLD -> {
                cost.put(Items.DIAMOND, 16);
                cost.put(Items.GOLD_INGOT, 32);
                cost.put(Items.EMERALD, 16);
                cost.put(Items.OBSIDIAN, 16);
            }
            case SUMMIT -> {
                cost.put(Items.DIAMOND, 24);
                cost.put(Items.GOLD_INGOT, 32);
                cost.put(Items.EMERALD, 16);
                cost.put(Items.OBSIDIAN, 32);
                if (settlement == null || (!settlement.hasAchievement("wither_defeated")
                    && !settlement.hasAchievement("legacy_promotion_credit"))) {
                    cost.put(Items.NETHER_STAR, 1);
                }
            }
            case PINNACLE -> {
                cost.put(Items.DIAMOND, 32);
                cost.put(Items.EMERALD, 32);
                cost.put(Items.NETHERITE_INGOT, 4);
                cost.put(Items.OBSIDIAN, 32);
                cost.put(Items.END_STONE_BRICKS, 32);
            }
            default -> {}
        }
        return cost;
    }

    public static boolean contributionsComplete(SettlementData.Settlement settlement, SettlementTier target) {
        if (settlement == null || target == null) return false;
        for (Map.Entry<Item, Integer> entry : materials(target, settlement).entrySet()) {
            String id = BuiltInRegistries.ITEM.getKey(entry.getKey()).toString();
            if (settlement.upgradeContribution(target, id) < entry.getValue()) return false;
        }
        return true;
    }

    /** Moves only the missing amount from a member's personal inventory into this one upgrade project. */
    public static int contribute(ServerPlayer player, SettlementData data, SettlementData.Settlement settlement) {
        if (player == null || data == null || settlement == null || settlement.tier() == SettlementTier.PINNACLE) return 0;
        SettlementTier target = settlement.tier().next();
        int deposited = 0;
        for (Map.Entry<Item, Integer> entry : materials(target, settlement).entrySet()) {
            String id = BuiltInRegistries.ITEM.getKey(entry.getKey()).toString();
            int already = data.upgradeContribution(settlement, target, id);
            int needed = Math.max(0, entry.getValue() - already);
            int amount = Math.min(needed, count(player.getInventory(), entry.getKey()));
            if (amount <= 0) continue;
            consume(player.getInventory(), entry.getKey(), amount);
            data.addUpgradeContribution(settlement, target, id, amount);
            if (entry.getKey() == Items.NETHER_STAR) data.recordAchievement(settlement, "nether_star_supplied");
            deposited += amount;
        }
        return deposited;
    }

    public static String contributionSummary(SettlementData.Settlement settlement, SettlementTier target) {
        if (settlement == null || target == null) return "No upgrade project.";
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Item, Integer> entry : materials(target, settlement).entrySet()) {
            String id = BuiltInRegistries.ITEM.getKey(entry.getKey()).toString();
            int have = settlement.upgradeContribution(target, id);
            int need = entry.getValue();
            if (text.length() > 0) text.append(", ");
            text.append(BuiltInRegistries.ITEM.getKey(entry.getKey()).getPath().replace('_', ' '))
                .append(" ").append(Math.min(have, need)).append("/").append(need);
        }
        return text.length() == 0 ? "No materials required." : text.toString();
    }

    public static String describe(SettlementTier target) {
        return describe(target, null);
    }

    public static String describe(SettlementTier target, SettlementData.Settlement settlement) {
        Map<Item, Integer> costs = materials(target, settlement);
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Item, Integer> entry : costs.entrySet()) {
            if (text.length() > 0) text.append(", ");
            text.append(entry.getValue()).append(" ")
                .append(BuiltInRegistries.ITEM.getKey(entry.getKey()).getPath().replace('_', ' '));
        }
        return text.length() == 0 ? "No materials required" : text.toString();
    }

    /** Kept for older integrations; new kingdom upgrades use project contributions. */
    public static boolean canPay(ServerPlayer player, SettlementCoreBlockEntity vault, SettlementTier target) {
        return false;
    }

    /** Kept for older integrations; material contribution is now explicit and project-bound. */
    public static boolean pay(ServerPlayer player, SettlementCoreBlockEntity vault, SettlementTier target) {
        return false;
    }

    public static boolean payRepair(ServerPlayer player, int ironIngots) {
        if (count(player.getInventory(), Items.IRON_INGOT) < ironIngots || player.experienceLevel < 3) return false;
        consume(player.getInventory(), Items.IRON_INGOT, ironIngots);
        player.giveExperienceLevels(-3);
        return true;
    }

    private static int count(Inventory inventory, Item item) {
        int total = 0;
        for (ItemStack stack : inventory.items) if (stack.is(item)) total += stack.getCount();
        for (ItemStack stack : inventory.offhand) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    private static void consume(Inventory inventory, Item item, int amount) {
        int remaining = amount;
        for (ItemStack stack : inventory.items) {
            if (remaining <= 0) break;
            if (!stack.is(item)) continue;
            int used = Math.min(remaining, stack.getCount());
            stack.shrink(used);
            remaining -= used;
        }
        for (ItemStack stack : inventory.offhand) {
            if (remaining <= 0) break;
            if (!stack.is(item)) continue;
            int used = Math.min(remaining, stack.getCount());
            stack.shrink(used);
            remaining -= used;
        }
        inventory.setChanged();
    }
}
