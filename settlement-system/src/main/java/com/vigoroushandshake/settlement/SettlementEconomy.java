package com.vigoroushandshake.settlement;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

/** Physical silver-coin economy, personal bounties and a small optional contract board. */
public final class SettlementEconomy extends SavedData {
    private static final String DATA_NAME = "vigorous_handshake_economy";
    private final Map<UUID, Bounty> bounties = new LinkedHashMap<>();
    private final Map<UUID, String> activeContracts = new LinkedHashMap<>();
    private final Map<UUID, Integer> contractProgress = new LinkedHashMap<>();

    public static SettlementEconomy get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SettlementEconomy::new, SettlementEconomy::load), DATA_NAME);
    }

    public boolean acceptContract(UUID player, String id) {
        if (player == null || !validContract(id) || activeContracts.containsKey(player)) return false;
        activeContracts.put(player, id);
        contractProgress.put(player, 0);
        setDirty();
        return true;
    }

    public String activeContract(UUID player) { return activeContracts.get(player); }
    public int contractProgress(UUID player) { return contractProgress.getOrDefault(player, 0); }

    public void recordPillagerKill(UUID player) {
        progress(player, "pillager_hunt");
    }

    public void recordSettlementDefense(SettlementData.Settlement settlement) {
        if (settlement == null) return;
        for (UUID member : settlement.members.keySet()) progress(member, "settlement_defense");
    }

    private void progress(UUID player, String id) {
        if (id.equals(activeContracts.get(player))) {
            contractProgress.merge(player, 1, Integer::sum);
            setDirty();
        }
    }

    public boolean claimContract(ServerPlayer player, SettlementData data) {
        if (player == null) return false;
        String id = activeContracts.get(player.getUUID());
        if (id == null) return false;
        int progress = contractProgress(player.getUUID());
        int reward;
        boolean bonusDiamond = false;
        switch (id) {
            case "iron_delivery" -> {
                if (count(player.getInventory(), Items.IRON_INGOT) < 16) return false;
                consume(player.getInventory(), Items.IRON_INGOT, 16);
                reward = 6;
            }
            case "pillager_hunt" -> {
                if (progress < 3) return false;
                reward = 8;
            }
            case "fortress_scout" -> {
                SettlementData.Settlement home = data.primaryForPlayer(player.getUUID());
                if (home == null || !home.hasAchievement("nether_fortress")) return false;
                reward = 12;
            }
            case "bastion_clear" -> {
                SettlementData.Settlement home = data.primaryForPlayer(player.getUUID());
                if (home == null || !home.hasAchievement("bastion")) return false;
                reward = 14;
                bonusDiamond = true;
            }
            case "settlement_defense" -> {
                if (progress < 1) return false;
                reward = 10;
            }
            default -> { return false; }
        }
        giveCoins(player, reward);
        if (bonusDiamond && !player.getInventory().add(new ItemStack(Items.DIAMOND))) player.drop(new ItemStack(Items.DIAMOND), false);
        activeContracts.remove(player.getUUID());
        contractProgress.remove(player.getUUID());
        setDirty();
        player.sendSystemMessage(Component.literal("Contract completed. You received " + reward + " Silver Coins."));
        return true;
    }

    public boolean placeBounty(ServerPlayer issuer, ServerPlayer target, int amount) {
        if (issuer == null || target == null || issuer.getUUID().equals(target.getUUID())
                || amount < 1 || amount > 64 || bounties.containsKey(target.getUUID())) return false;
        if (countCoins(issuer.getInventory()) < amount) return false;
        consumeCoins(issuer.getInventory(), amount);
        bounties.put(target.getUUID(), new Bounty(issuer.getUUID(), amount, issuer.server.overworld().getGameTime()));
        setDirty();
        target.sendSystemMessage(Component.literal("A bounty of " + amount + " Silver Coins has been placed on you."));
        issuer.sendSystemMessage(Component.literal("Bounty posted: " + amount + " Silver Coins."));
        return true;
    }

    public boolean claimBounty(ServerPlayer killer, ServerPlayer target) {
        if (killer == null || target == null) return false;
        Bounty bounty = bounties.get(target.getUUID());
        if (bounty == null || bounty.issuer().equals(killer.getUUID())) return false;
        bounties.remove(target.getUUID());
        giveCoins(killer, bounty.amount());
        ServerPlayer issuer = killer.server.getPlayerList().getPlayer(bounty.issuer());
        if (issuer != null) issuer.sendSystemMessage(Component.literal("Your bounty on " + target.getGameProfile().getName()
            + " was claimed by " + killer.getGameProfile().getName() + "."));
        killer.sendSystemMessage(Component.literal("Bounty claimed: " + bounty.amount() + " Silver Coins."));
        setDirty();
        return true;
    }

    public Map<UUID, Bounty> bounties() { return Map.copyOf(bounties); }

    public static boolean validContract(String id) {
        return "iron_delivery".equals(id) || "pillager_hunt".equals(id)
            || "fortress_scout".equals(id) || "bastion_clear".equals(id) || "settlement_defense".equals(id);
    }

    public static String contractDescription(String id) {
        return switch (id) {
            case "iron_delivery" -> "Deliver 16 iron ingots — reward: 6 Silver Coins";
            case "pillager_hunt" -> "Hunt 3 pillagers — reward: 8 Silver Coins";
            case "fortress_scout" -> "Find a Nether Fortress — reward: 12 Silver Coins";
            case "bastion_clear" -> "Loot a Bastion — reward: 14 Silver Coins and a diamond";
            case "settlement_defense" -> "Win a settlement raid — reward: 10 Silver Coins";
            default -> "Unknown contract";
        };
    }

    public static void giveCoins(ServerPlayer player, int amount) {
        int remaining = Math.max(0, amount);
        while (remaining > 0) {
            int stackSize = Math.min(64, remaining);
            ItemStack stack = new ItemStack(SettlementBlocks.SILVER_COIN.get(), stackSize);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            remaining -= stackSize;
        }
    }

    private static int countCoins(Inventory inventory) {
        int total = 0;
        for (ItemStack stack : inventory.items) if (stack.is(SettlementBlocks.SILVER_COIN.get())) total += stack.getCount();
        for (ItemStack stack : inventory.offhand) if (stack.is(SettlementBlocks.SILVER_COIN.get())) total += stack.getCount();
        return total;
    }

    private static void consumeCoins(Inventory inventory, int amount) {
        int remaining = amount;
        for (ItemStack stack : inventory.items) {
            if (remaining <= 0) break;
            if (!stack.is(SettlementBlocks.SILVER_COIN.get())) continue;
            int used = Math.min(remaining, stack.getCount());
            stack.shrink(used);
            remaining -= used;
        }
        for (ItemStack stack : inventory.offhand) {
            if (remaining <= 0) break;
            if (!stack.is(SettlementBlocks.SILVER_COIN.get())) continue;
            int used = Math.min(remaining, stack.getCount());
            stack.shrink(used);
            remaining -= used;
        }
        inventory.setChanged();
    }

    private static int count(Inventory inventory, net.minecraft.world.item.Item item) {
        int total = 0;
        for (ItemStack stack : inventory.items) if (stack.is(item)) total += stack.getCount();
        for (ItemStack stack : inventory.offhand) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    private static void consume(Inventory inventory, net.minecraft.world.item.Item item, int amount) {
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

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag bountyList = new ListTag();
        for (var entry : bounties.entrySet()) {
            CompoundTag bounty = new CompoundTag();
            bounty.putUUID("target", entry.getKey());
            bounty.putUUID("issuer", entry.getValue().issuer());
            bounty.putInt("amount", entry.getValue().amount());
            bounty.putLong("placedAt", entry.getValue().placedAt());
            bountyList.add(bounty);
        }
        tag.put("bounties", bountyList);
        ListTag contracts = new ListTag();
        for (var entry : activeContracts.entrySet()) {
            CompoundTag contract = new CompoundTag();
            contract.putUUID("player", entry.getKey());
            contract.putString("id", entry.getValue());
            contract.putInt("progress", contractProgress.getOrDefault(entry.getKey(), 0));
            contracts.add(contract);
        }
        tag.put("contracts", contracts);
        return tag;
    }

    public static SettlementEconomy load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementEconomy data = new SettlementEconomy();
        ListTag bountyList = tag.getList("bounties", Tag.TAG_COMPOUND);
        for (int i = 0; i < bountyList.size(); i++) {
            CompoundTag bounty = bountyList.getCompound(i);
            data.bounties.put(bounty.getUUID("target"), new Bounty(bounty.getUUID("issuer"),
                Math.max(0, Math.min(64, bounty.getInt("amount"))), bounty.getLong("placedAt")));
        }
        ListTag contracts = tag.getList("contracts", Tag.TAG_COMPOUND);
        for (int i = 0; i < contracts.size(); i++) {
            CompoundTag contract = contracts.getCompound(i);
            String id = contract.getString("id");
            if (!validContract(id)) continue;
            UUID player = contract.getUUID("player");
            data.activeContracts.put(player, id);
            data.contractProgress.put(player, Math.max(0, contract.getInt("progress")));
        }
        return data;
    }

    public record Bounty(UUID issuer, int amount, long placedAt) {}
}
