package com.vigoroushandshake.settlement;

import java.util.LinkedHashMap;
import java.util.Map;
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

    public static boolean canPay(ServerPlayer player, SettlementTier target) {
        if (player.experienceLevel < levels(target)) return false;
        for (var entry : materials(target).entrySet()) {
            if (count(player.getInventory(), entry.getKey()) < entry.getValue()) return false;
        }
        return true;
    }

    public static void pay(ServerPlayer player, SettlementTier target) {
        for (var entry : materials(target).entrySet()) consume(player.getInventory(), entry.getKey(), entry.getValue());
        player.giveExperienceLevels(-levels(target));
    }

    public static String describe(SettlementTier target) {
        StringBuilder text = new StringBuilder();
        for (var entry : materials(target).entrySet()) {
            if (text.length() > 0) text.append(", ");
            text.append(entry.getValue()).append(" ").append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.getKey()).getPath().replace('_', ' '));
        }
        if (text.length() > 0) text.append(" and ");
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
