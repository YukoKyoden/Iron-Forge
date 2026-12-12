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
                put(cost, Items.IRON_INGOT, SettlementConfig.FRONTIER_IRON.get());
                put(cost, Items.STONE_BRICKS, SettlementConfig.FRONTIER_STONE_BRICKS.get());
                put(cost, Items.OAK_LOG, SettlementConfig.FRONTIER_OAK_LOGS.get());
            }
            case ASCENT -> {
                put(cost, Items.IRON_INGOT, SettlementConfig.ASCENT_IRON.get());
                put(cost, Items.COPPER_INGOT, SettlementConfig.ASCENT_COPPER.get());
                put(cost, Items.GOLD_INGOT, SettlementConfig.ASCENT_GOLD.get());
                put(cost, Items.STONE_BRICKS, SettlementConfig.ASCENT_STONE_BRICKS.get());
            }
            case STRONGHOLD -> {
                put(cost, Items.DIAMOND, SettlementConfig.STRONGHOLD_DIAMONDS.get());
                put(cost, Items.GOLD_INGOT, SettlementConfig.STRONGHOLD_GOLD.get());
                put(cost, Items.EMERALD, SettlementConfig.STRONGHOLD_EMERALDS.get());
                put(cost, Items.OBSIDIAN, SettlementConfig.STRONGHOLD_OBSIDIAN.get());
            }
            case SUMMIT -> {
                put(cost, Items.DIAMOND, SettlementConfig.SUMMIT_DIAMONDS.get());
                put(cost, Items.GOLD_INGOT, SettlementConfig.SUMMIT_GOLD.get());
                put(cost, Items.EMERALD, SettlementConfig.SUMMIT_EMERALDS.get());
                put(cost, Items.OBSIDIAN, SettlementConfig.SUMMIT_OBSIDIAN.get());
                if ((settlement == null || (!settlement.hasAchievement("wither_defeated")
                    && !settlement.hasAchievement("legacy_promotion_credit")))) {
                    put(cost, Items.NETHER_STAR, SettlementConfig.SUMMIT_NETHER_STAR.get());
                }
            }
            case PINNACLE -> {
                put(cost, Items.DIAMOND, SettlementConfig.PINNACLE_DIAMONDS.get());
                put(cost, Items.EMERALD, SettlementConfig.PINNACLE_EMERALDS.get());
                put(cost, Items.NETHERITE_INGOT, SettlementConfig.PINNACLE_NETHERITE.get());
                put(cost, Items.OBSIDIAN, SettlementConfig.PINNACLE_OBSIDIAN.get());
                put(cost, Items.END_STONE_BRICKS, SettlementConfig.PINNACLE_END_STONE.get());
            }
            default -> {}
        }
        return cost;
    }

    private static void put(Map<Item, Integer> cost, Item item, int amount) {
        if (amount > 0) cost.put(item, amount);
    }

    public static boolean contributionsComplete(SettlementData.Settlement settlement, SettlementTier target) {
        if (settlement == null || target == null) return false;
        for (Map.Entry<Item, Integer> entry : materials(target, settlement).entrySet()) {
            String id = BuiltInRegistries.ITEM.getKey(entry.getKey()).toString();
            if (settlement.upgradeContribution(target, id) < entry.getValue()) return false;
        }
        return true;
    }

    /** Moves only the missing amount from the shared core inventory into this one upgrade project. */
    public static int contribute(ServerPlayer player, SettlementData data, SettlementData.Settlement settlement) {
        if (player == null || data == null || settlement == null || settlement.tier() == SettlementTier.PINNACLE) return 0;
        SettlementTier target = settlement.tier().next();
        if (!data.canManage(settlement, player.getUUID())) return 0;
        if (!player.serverLevel().hasChunkAt(settlement.center)
            || !player.serverLevel().dimension().location().equals(settlement.dimension)
            || player.distanceToSqr(settlement.center.getX()+0.5, settlement.center.getY()+0.5, settlement.center.getZ()+0.5)>64
            || !(player.serverLevel().getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity core)) return 0;
        int deposited = 0;
        for (Map.Entry<Item, Integer> entry : materials(target, settlement).entrySet()) {
            String id = BuiltInRegistries.ITEM.getKey(entry.getKey()).toString();
            int needed = Math.max(0, entry.getValue() - data.upgradeContribution(settlement, target, id));
            int amount = Math.min(needed, core.available(id));
            if (amount <= 0 || !core.withdrawMaterials(Map.of(id, amount))) continue;
            data.addUpgradeContribution(settlement, target, id, amount);
            if (entry.getKey() == Items.NETHER_STAR) data.recordAchievement(settlement, "nether_star_supplied");
            deposited += amount;
        }
        data.recruitContribution(player, settlement, deposited);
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
