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

    public static int levels(SettlementTier target) {
        return SettlementMath.promotionCostLevels(target);
    }

    public static Map<Item, Integer> materials(SettlementTier target) {
        Map<Item, Integer> cost = new LinkedHashMap<>();
        switch (target) {
            case SETTLEMENT -> {
                cost.put(Items.IRON_INGOT, 32);
                cost.put(Items.STONE_BRICKS, 32);
                cost.put(Items.GOLD_INGOT, 8);
            }
            case TOWN -> {
                cost.put(Items.DIAMOND, 16);
                cost.put(Items.GOLD_INGOT, 32);
                cost.put(Items.EMERALD, 16);
            }
            case KINGDOM -> {
                cost.put(Items.DIAMOND, 32);
                cost.put(Items.EMERALD, 32);
                cost.put(Items.NETHERITE_INGOT, 4);
            }
            default -> {}
        }
        return cost;
    }

    public static Map<String, Integer> vaultMaterials(SettlementTier target) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<Item, Integer> entry : materials(target).entrySet()) {
            result.put(BuiltInRegistries.ITEM.getKey(entry.getKey()).toString(), entry.getValue());
        }
        return result;
    }

    public static boolean canPay(ServerPlayer player, SettlementCoreBlockEntity vault, SettlementTier target) {
        return player != null && vault != null && player.experienceLevel >= levels(target)
            && vault.hasMaterials(vaultMaterials(target));
    }

    public static boolean pay(ServerPlayer player, SettlementCoreBlockEntity vault, SettlementTier target) {
        if (!canPay(player, vault, target)) return false;
        if (!vault.withdrawMaterials(vaultMaterials(target))) return false;
        player.giveExperienceLevels(-levels(target));
        return true;
    }

    public static String describe(SettlementTier target) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Item, Integer> entry : materials(target).entrySet()) {
            if (text.length() > 0) text.append(", ");
            text.append(entry.getValue()).append(" ")
                .append(BuiltInRegistries.ITEM.getKey(entry.getKey()).getPath().replace('_', ' '));
        }
        if (text.length() > 0) text.append(" from the Town Center vault + ");
        text.append(levels(target)).append(" XP levels");
        return text.toString();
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
