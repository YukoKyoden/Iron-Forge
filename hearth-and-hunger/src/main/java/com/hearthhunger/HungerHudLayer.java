package com.hearthhunger;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Registered through NeoForge's 1.21 GUI layer system. */
@EventBusSubscriber(modid=HearthHunger.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class HungerHudLayer {
    private HungerHudLayer(){}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event){
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(HearthHunger.ID,"hunger_hud"),
            (graphics,deltaTracker)->ClientHud.render(graphics)
        );
    }
}
