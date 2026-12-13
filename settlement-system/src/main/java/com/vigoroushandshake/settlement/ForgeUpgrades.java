package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** A single shared forge, upgraded by a manager using personal inventory materials. */
public final class ForgeUpgrades {
    private ForgeUpgrades() {}
    public static String label(int level) {
        return new String[]{"Unupgraded","Iron","Gold","Diamond","Netherite","Enchanted","Masterwork"}[Math.max(0,Math.min(6,level))];
    }
    public static Map<String,Integer> cost(int level) {
        return switch(level) {
            case 1 -> Map.of("minecraft:iron_ingot",16);
            case 2 -> Map.of("minecraft:gold_ingot",24,"minecraft:iron_ingot",16);
            case 3 -> Map.of("minecraft:diamond",12,"minecraft:gold_ingot",24);
            case 4 -> Map.of("minecraft:netherite_ingot",2,"minecraft:diamond",16);
            case 5 -> Map.of("minecraft:nether_star",1,"minecraft:lapis_lazuli",64,"minecraft:enchanted_book",4);
            case 6 -> Map.of("minecraft:netherite_ingot",4,"minecraft:dragon_breath",16,"minecraft:diamond",32);
            default -> Map.of();
        };
    }
    public static void interact(ServerPlayer player,SettlementData.Settlement s,BlockPos anchor,boolean upgrade) {
        SettlementData data=SettlementData.get(player.server);
        boolean furnace=BuildingRequirements.forge(player.serverLevel(),anchor,1).complete();
        data.setBuildingActive(s,anchor,furnace);
        if(upgrade&&data.upgradeForge(player,s,anchor)){
            player.displayClientMessage(Component.literal("Forge upgraded to "+label(s.forgeLevel())+"!"),true);
            SettlementNetworking.sendTownCenterToMembers(player.server,s);
        }else if(upgrade){
            player.displayClientMessage(Component.literal("Upgrade requires a manager, a working furnace, the next kingdom tier and the listed materials."),true);
        }else player.displayClientMessage(Component.literal("Forge: "+label(s.forgeLevel())+". Sneak + right-click to upgrade."),true);
        List<BuildingRequirements.Need> needs=new ArrayList<>(BuildingRequirements.forge(player.serverLevel(),anchor,1).needs());
        int next=s.forgeLevel()+1;
        if(next<=6&&next<=s.tier().ordinal()+1)for(var e:new TreeMap<>(cost(next)).entrySet()){
            String name=e.getKey().substring(e.getKey().indexOf(':')+1).replace('_',' ');
            needs.add(new BuildingRequirements.Need(e.getKey(),name,e.getValue(),
                Math.min(e.getValue(),SettlementBlueprintConstructionData.available(player.getInventory(),e.getKey()))));
        }
        String title="Forge: "+label(s.forgeLevel());
        if(next<=s.tier().ordinal()+1&&next<=6)title+=" > "+label(next);
        PacketDistributor.sendToPlayer(player,new SettlementNetworking.BuildingNeedsS2C(title,needs,
            furnace&&needs.stream().allMatch(n->n.placed()>=n.required())));
    }
}
