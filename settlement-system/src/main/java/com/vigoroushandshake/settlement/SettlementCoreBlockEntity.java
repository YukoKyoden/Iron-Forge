package com.vigoroushandshake.settlement;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class SettlementCoreBlockEntity extends BaseContainerBlockEntity {
    public static final int VAULT_SLOTS = 54;
    private NonNullList<ItemStack> items = NonNullList.withSize(VAULT_SLOTS, ItemStack.EMPTY);

    public SettlementCoreBlockEntity(BlockPos pos, BlockState state) {
        super(SettlementBlocks.CORE_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(VAULT_SLOTS, ItemStack.EMPTY);
        net.minecraft.world.ContainerHelper.loadAllItems(tag, items, registries);
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        net.minecraft.world.ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    public boolean stillValid(net.minecraft.world.entity.player.Player player) {
        if (!super.stillValid(player)) return false;
        if (!(level instanceof ServerLevel serverLevel)) return true;
        var s = SettlementData.get(serverLevel.getServer()).findAt(level.dimension().location(), getBlockPos());
        return s != null && s.center.equals(getBlockPos()) && s.isMember(player.getUUID());
    }

    @Override
    public int getContainerSize() {
        return VAULT_SLOTS;
    }

    /** The Town Center is a normal shared 54-slot Minecraft container. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= 0 && slot < VAULT_SLOTS && stack != null && !stack.isEmpty();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal("Town Center Inventory");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return ChestMenu.sixRows(containerId, inventory, this);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel serverLevel) {
            SettlementData data = SettlementData.get(serverLevel.getServer());
            SettlementData.Settlement settlement = data.findAt(level.dimension().location(), getBlockPos());
            if (settlement != null) {
                data.setTreasuryValue(settlement, wealthScore());
                SettlementEvents.queueCoreUpdate(serverLevel.getServer(), settlement.id);
            }
        }
    }

    /** Weighted, non-spendable value used to describe a settlement's treasury. */
    public int wealthScore() {
        long total = 0L;
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) total += (long) stack.getCount() * wealthUnit(stack.getItem());
        }
        return (int) Math.min(2_000_000L, total);
    }

    private static int wealthUnit(Item item) {
        if (item == Items.NETHERITE_INGOT) return 1000;
        if (item == Items.ANCIENT_DEBRIS || item == Items.NETHERITE_SCRAP) return 250;
        if (item == Items.DIAMOND) return 250;
        if (item == Items.EMERALD) return 150;
        if (item == Items.GOLD_INGOT) return 100;
        if (item == Items.IRON_INGOT) return 40;
        if (item == Items.COPPER_INGOT) return 20;
        if (item == Items.DIAMOND_BLOCK) return 2250;
        if (item == Items.EMERALD_BLOCK) return 1350;
        if (item == Items.GOLD_BLOCK) return 900;
        if (item == Items.IRON_BLOCK) return 360;
        if (item == Items.COPPER_BLOCK) return 180;
        if (item == Items.AMETHYST_SHARD) return 15;
        if (item == Items.LAPIS_LAZULI || item == Items.QUARTZ) return 10;
        if (item == Items.REDSTONE) return 5;
        return 0;
    }

    public int available(String itemId) {
        Item item = item(itemId);
        if (item == Items.AIR) return 0;
        int total = 0;
        for (ItemStack stack : items) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    /** Total stock of every vanilla plank type held by the shared Town Center. */
    public int availablePlanks() {
        int total = 0;
        for (ItemStack stack : items) if (!stack.isEmpty() && stack.is(ItemTags.PLANKS)) total += stack.getCount();
        return total;
    }

    /** Withdraws an exact number of planks while preserving the original wood types for refunds. */
    public Map<String, Integer> withdrawPlanks(int amount) {
        if (amount <= 0 || availablePlanks() < amount) return Map.of();
        Map<String, Integer> withdrawn = new LinkedHashMap<>();
        int remaining = amount;
        for (int slot = 0; slot < items.size() && remaining > 0; slot++) {
            ItemStack stack = items.get(slot);
            if (stack.isEmpty() || !stack.is(ItemTags.PLANKS)) continue;
            int take = Math.min(remaining, stack.getCount());
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            withdrawn.merge(id, take, Integer::sum);
            stack.shrink(take);
            remaining -= take;
            if (stack.isEmpty()) items.set(slot, ItemStack.EMPTY);
        }
        setChanged();
        return withdrawn;
    }

    public boolean hasMaterials(Map<String, Integer> required) {
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            if (entry.getValue() > 0 && available(entry.getKey()) < entry.getValue()) return false;
        }
        return true;
    }

    public boolean withdrawMaterials(Map<String, Integer> required) {
        if (!hasMaterials(required)) return false;
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            int remaining = entry.getValue();
            Item item = item(entry.getKey());
            for (int slot = 0; slot < items.size() && remaining > 0; slot++) {
                ItemStack stack = items.get(slot);
                if (!stack.is(item)) continue;
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
                if (stack.isEmpty()) items.set(slot, ItemStack.EMPTY);
            }
        }
        setChanged();
        return true;
    }

    /**
     * Returns the amount that could not fit back into the vault, keyed by item registry id.
     */
    public Map<String, Integer> depositMaterials(Map<String, Integer> materials) {
        Map<String, Integer> overflow = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : materials.entrySet()) {
            int remaining = Math.max(0, entry.getValue());
            Item item = item(entry.getKey());
            if (item == Items.AIR) {
                if (remaining > 0) overflow.put(entry.getKey(), remaining);
                continue;
            }

            for (ItemStack stack : items) {
                if (remaining <= 0) break;
                if (!stack.is(item) || stack.getCount() >= stack.getMaxStackSize()) continue;
                int moved = Math.min(remaining, stack.getMaxStackSize() - stack.getCount());
                stack.grow(moved);
                remaining -= moved;
            }
            for (int slot = 0; slot < items.size() && remaining > 0; slot++) {
                if (!items.get(slot).isEmpty()) continue;
                int moved = Math.min(remaining, item.getDefaultMaxStackSize());
                items.set(slot, new ItemStack(item, moved));
                remaining -= moved;
            }
            if (remaining > 0) overflow.put(entry.getKey(), remaining);
        }
        setChanged();
        return overflow;
    }

    private static Item item(String itemId) {
        try {
            return BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
        } catch (RuntimeException ignored) {
            return Items.AIR;
        }
    }
}
