package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class TowerScaffold {
    private TowerScaffold() {}
    public static Map<BlockPos,BlockState> layout(BlockPos anchor,boolean ballista) {
        Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        for(int y=1;y<=5;y++){
            if(y<5){
                for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})
                    blocks.put(anchor.offset(x,y,z),Blocks.OAK_FENCE.defaultBlockState());
                blocks.put(anchor.above(y),Blocks.OAK_PLANKS.defaultBlockState());
            }else{
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                    if(x==0&&z==-1)continue;
                    blocks.put(anchor.offset(x,y,z),ballista&&x==0&&z==0?Blocks.TARGET.defaultBlockState():Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
            blocks.put(anchor.offset(0,y,-1),Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.NORTH));
        }
        return blocks;
    }
    public static boolean matches(BlockState state,BlockState expected){
        return state.is(expected.getBlock())&&(!expected.is(Blocks.LADDER)||state.getValue(LadderBlock.FACING)==expected.getValue(LadderBlock.FACING));
    }
    public static void repair(ServerPlayer player,SettlementData.Settlement s,BlockPos anchor){
        var level=player.serverLevel();var data=SettlementData.get(player.server);
        var construction=SettlementBlueprintConstructionData.get(player.server);
        if(!data.canManage(s,player.getUUID())||construction.hasStructureProject(s,anchor)){
            player.displayClientMessage(Component.literal("Only managers can repair a completed tower."),true);return;
        }
        boolean ballista="ballista".equals(s.buildingTypeAt(anchor));
        Map<BlockPos,BlockState> missing=new LinkedHashMap<>();
        Map<String,Integer> required=new TreeMap<>();
        for(var entry:layout(anchor,ballista).entrySet()){
            BlockPos pos=entry.getKey();BlockState desired=entry.getValue();
            if(!level.hasChunkAt(pos)||!level.isInWorldBounds(pos)||!SettlementMath.inside(s.center.getX(),s.center.getZ(),pos.getX(),pos.getZ(),s.territoryRadius())){
                player.displayClientMessage(Component.literal("Tower repair area is unavailable."),true);return;
            }
            BlockState existing=level.getBlockState(pos);
            if(matches(existing,desired))continue;
            if(!existing.canBeReplaced()){
                player.displayClientMessage(Component.literal("Clear the obstruction at "+pos.toShortString()+" before repairing."),true);return;
            }
            missing.put(pos,desired);
            String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(desired.getBlock().asItem()).toString();
            required.merge(id,1,Integer::sum);
        }
        if(missing.isEmpty()){
            data.setTowerPlatformY(s,anchor,anchor.getY()+5);
            BuildingRequirements.refreshNearby(level,anchor,data);
            player.displayClientMessage(Component.literal("Tower is already operational."),true);return;
        }
        if(!SettlementBlueprintConstructionData.hasMaterials(player.getInventory(),required)){
            SettlementNetworking.sendBuildingNeeds(player,s,anchor);
            player.displayClientMessage(Component.literal("Bring the missing tower blocks in your inventory."),true);return;
        }
        // Consume per successful placement, not for blocks already present or rejected.
        List<SettlementBlueprintConstructionData.Placement> repaired=new ArrayList<>();
        for(var entry:missing.entrySet()){
            var pos=entry.getKey();var state=entry.getValue();
            if(!level.getBlockState(pos).canBeReplaced())break;
            String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(state.getBlock().asItem()).toString();
            if(!SettlementBlueprintConstructionData.consumeMaterials(player.getInventory(),Map.of(id,1)))break;
            BlockState old=level.getBlockState(pos);
            if(!level.setBlock(pos,state,3)||!matches(level.getBlockState(pos),state)){
                level.setBlock(pos,old,3);var item=state.getBlock().asItem();
                var refund=new net.minecraft.world.item.ItemStack(item);
                if(!player.getInventory().add(refund))player.drop(refund,false);break;
            }
            repaired.add(SettlementBlueprintConstructionData.Placement.from(pos,state));
        }
        construction.recordTowerRepairs(s,anchor,repaired);
        data.setTowerPlatformY(s,anchor,anchor.getY()+5);
        BuildingRequirements.refreshNearby(level,anchor,data);
        SettlementNetworking.sendBuildingNeeds(player,s,anchor);
        SettlementNetworking.sendTownCenterToMembers(player.server,s);
        player.displayClientMessage(Component.literal("Repaired "+repaired.size()+" tower blocks. "+(s.buildingActive(anchor)?"Tower operational.":"Additional repairs needed.")),true);
    }
}
