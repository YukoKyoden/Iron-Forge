package com.vigoroushandshake.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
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
            SettlementConstructionData.select(player, event.getPos(), player.isShiftKeyDown());
            event.setCanceled(true);
            return;
        }
        if (!mayBuild(player, event.getPos())) {
            event.setCanceled(true);
            return;
        }
        BlockPos pos = event.getPos();
        if (!player.serverLevel().hasChunkAt(pos)) return;
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement settlement = data.findAt(player.level().dimension().location(), pos);
        String type = settlement == null ? null : settlement.buildingTypeAt(pos);
        if(type==null && settlement!=null && player.isShiftKeyDown() &&
            (player.serverLevel().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FURNACE)
             ||player.serverLevel().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BLAST_FURNACE))){
            for(BlockPos forge:settlement.registeredPositions("blacksmith")){
                if(Math.abs(pos.getX()-forge.getX())<=4&&Math.abs(pos.getZ()-forge.getZ())<=4
                    &&pos.getY()>=forge.getY()-1&&pos.getY()<=forge.getY()+5){
                    ForgeUpgrades.interact(player,settlement,forge,true);event.setCanceled(true);return;
                }
            }
        }
        if (type == null) return;
        if(type.equals("blacksmith")){
            ForgeUpgrades.interact(player,settlement,pos,player.isShiftKeyDown());
            event.setCanceled(true);return;
        }
        if(player.isShiftKeyDown()&&(type.equals("ballista")||type.equals("watchtower"))){
            TowerScaffold.repair(player,settlement,pos);event.setCanceled(true);return;
        }
        SettlementNetworking.sendBuildingNeeds(player,settlement,pos);
        if (type.equals("ballista")) {
            SettlementNetworking.openBallista(player, pos);
        } else {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                BuildingRequirements.describe(player.serverLevel(), settlement, pos)).withStyle(
                    settlement.buildingActive(pos) ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.YELLOW), true);
        }
        event.setCanceled(true);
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

    public static void onLivingAttack(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer defender)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;
        if (attacker.hasPermissions(2) || attacker.getUUID().equals(defender.getUUID())) return;
        SettlementData data = SettlementData.get(defender.server);
        SettlementData.Settlement territory = data.findAt(defender.level().dimension().location(), defender.blockPosition());
        if (territory == null || territory.isMember(attacker.getUUID())) return;
        if (!data.allowsRaidCombat(territory, attacker.getUUID(), defender.getUUID())) event.setCanceled(true);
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
