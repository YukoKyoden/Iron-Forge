package com.vigoroushandshake.settlement;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.DistExecutor;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(SettlementSystem.ID)
public final class SettlementSystem {
    public static final String ID = "settlement_system";

    public SettlementSystem(IEventBus modBus) {
        SettlementBlocks.register(modBus);
        modBus.addListener(SettlementNetworking::register);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SettlementClient.init(modBus));
        NeoForge.EVENT_BUS.addListener(SettlementCommands::register);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onPlace);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onBreak);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onServerTick);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onEntityInteractSpecific);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onExplosion);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onMobGriefing);
    }
}
