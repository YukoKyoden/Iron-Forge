package com.vigoroushandshake.settlement;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = SettlementSystem.ID, dist = Dist.CLIENT)
public final class SettlementClientMod {
    public SettlementClientMod(IEventBus modBus) {
        SettlementNetworking.setClientPayloadHandler(payload -> {
            if (payload instanceof SettlementNetworking.GearStatusS2C gear) SettlementClient.receive(gear);
            else if (payload instanceof SettlementNetworking.BlueprintListS2C list) SettlementClient.receive(list);
            else if (payload instanceof SettlementNetworking.BlueprintDataS2C blueprint) SettlementClient.receive(blueprint);
            else if (payload instanceof SettlementNetworking.ActionResultS2C result) SettlementClient.receive(result);
            else if (payload instanceof SettlementNetworking.TownCenterDataS2C townCenter) SettlementClient.receive(townCenter);
            else if (payload instanceof SettlementNetworking.KingdomMapDataS2C kingdomMap) SettlementClient.receive(kingdomMap);
            else if (payload instanceof SettlementNetworking.RaidHudS2C raid) SettlementClient.receive(raid);
            else if (payload instanceof SettlementNetworking.NoticeS2C notice) SettlementClient.receive(notice);
            else if (payload instanceof SettlementNetworking.BuildingNeedsS2C notice) SettlementClient.receive(notice);
            else if (payload instanceof SettlementNetworking.BallistaDataS2C ballista) SettlementClient.receive(ballista);
        });
        SettlementClient.init(modBus);
    }
}
