package com.vigoroushandshake.settlement;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(SettlementSystem.ID)
public final class SettlementSystem {
    public static final String ID = "settlement_system";

    public SettlementSystem(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SettlementConfig.SPEC);
        SettlementBlocks.register(modBus);
        modBus.addListener(SettlementNetworking::register);
        NeoForge.EVENT_BUS.addListener(SettlementCommands::register);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::attack);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::damage);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::breakBlock);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::speed);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::useItem);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::useBlock);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::useEntity);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::useStart);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::useTick);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::bow);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::tick);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::login);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::logout);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::anvil);
        NeoForge.EVENT_BUS.addListener(KingdomGearEvents::bossReward);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onPlace);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onBreak);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onCropGrow);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onAdvancementEarned);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(SettlementEvents::onServerTick);
        NeoForge.EVENT_BUS.addListener(SettlementNetworking::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onEntityInteractSpecific);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onLivingAttack);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onExplosion);
        NeoForge.EVENT_BUS.addListener(SettlementProtection::onMobGriefing);
    }
}
