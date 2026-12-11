package com.vigoroushandshake.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SettlementEvents {
    private static int serverTickCounter;
    private SettlementEvents() {}

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState state = event.getPlacedBlock();
        BlockPos pos = event.getPos();
        SettlementData data = SettlementData.get(level.getServer());

        if (state.is(SettlementBlocks.CORE.get())) {
            if (data.ownedBy(player.getUUID()) != null || data.overlaps(level.dimension().location(), pos, SettlementTier.OUTPOST)) {
                rejectPlacement(level, player, pos, state, "You already own a settlement or this territory overlaps another.");
                return;
            }
            String name = player.getGameProfile().getName() + "'s Outpost";
            SettlementData.Settlement settlement = data.create(player.getUUID(), name, level.dimension().location(), pos);
            player.sendSystemMessage(Component.literal("Settlement founded: " + settlement.name + ". Use /settlement rename to name it."));
            return;
        }

        String type = state.is(SettlementBlocks.DEFENSE.get()) ? "defense"
            : state.is(SettlementBlocks.INDUSTRY.get()) ? "industry"
            : state.is(SettlementBlocks.LIVING.get()) ? "living" : null;
        if (type == null) return;
        SettlementData.Settlement settlement = data.findAt(level.dimension().location(), pos);
        if (settlement == null || !data.canManage(settlement, player.getUUID())) {
            rejectPlacement(level, player, pos, state, "Building markers must be placed inside a settlement you manage.");
            return;
        }
        if (!data.addBuilding(settlement, pos, type)) {
            rejectPlacement(level, player, pos, state, "This settlement has no free building slots.");
            return;
        }
        player.sendSystemMessage(Component.literal("Registered " + type + " building (" + settlement.buildingCount() + "/" + settlement.tier().buildingLimit + ")."));
    }

    private static void rejectPlacement(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, String message) {
        level.removeBlock(pos, false);
        player.getInventory().add(new ItemStack(state.getBlock().asItem()));
        player.sendSystemMessage(Component.literal(message));
    }

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        BlockState state = event.getState();
        if (state.is(SettlementBlocks.CORE.get())) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal("Use /settlement disband to remove your settlement core."));
            return;
        }
        if (state.is(SettlementBlocks.DEFENSE.get()) || state.is(SettlementBlocks.INDUSTRY.get()) || state.is(SettlementBlocks.LIVING.get())) {
            SettlementData.get(((ServerLevel) player.level()).getServer()).removeBuilding(player.level().dimension().location(), event.getPos());
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator() || player.tickCount % 20 != 0) return;
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement home = data.homeOf(player.getUUID());
        if (home == null || !home.dimension.equals(player.level().dimension().location())) return;
        if (!SettlementMath.inside(home.center.getX(), home.center.getZ(), player.blockPosition().getX(), player.blockPosition().getZ(), home.tier().radius)) return;

        // Benefits come only from the player's single Home Settlement; other memberships never stack.
        if (home.count("living") > 0) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, false, false));
        if (home.count("industry") > 0) player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 40, 0, true, false, false));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (++serverTickCounter % 20 != 0) return;
        MinecraftServer server = event.getServer();
        SettlementData.get(server).updateRaids(server);
    }
}
