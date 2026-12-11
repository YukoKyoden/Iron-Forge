package com.vigoroushandshake.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

public final class SettlementProtection {
    private SettlementProtection() {}

    private static boolean mayBuild(ServerPlayer player, BlockPos pos) {
        if (player.hasPermissions(2)) return true;
        SettlementData.Settlement settlement = SettlementData.get(player.server).findAt(
            player.level().dimension().location(), pos);
        return settlement == null || settlement.isMember(player.getUUID());
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) return;
        if (player.getItemInHand(event.getHand()).is(SettlementBlocks.BUILDERS_WAND.get())) {
            SettlementConstructionData.select(player, event.getPos().above(), player.isShiftKeyDown());
            event.setCanceled(true);
            return;
        }
        if (!mayBuild(player, event.getPos())) event.setCanceled(true);
    }

    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) return;
        Entity target = event.getTarget();
        if (!mayBuild(player, target.blockPosition())) event.setCanceled(true);
    }

    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) return;
        Entity target = event.getTarget();
        if (!mayBuild(player, target.blockPosition())) event.setCanceled(true);
    }

    public static void onMobGriefing(EntityMobGriefingEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        SettlementData data = SettlementData.get(level.getServer());
        if (data.findAt(level.dimension().location(), event.getEntity().blockPosition()) != null) {
            event.setCanGrief(false);
        }
    }

    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        SettlementData data = SettlementData.get(level.getServer());
        event.getAffectedBlocks().removeIf(pos -> data.findAt(level.dimension().location(), pos) != null);
    }
}
