package com.hearthclimate;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid=HearthClimate.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class ClimateHudLayer {
    private ClimateHudLayer() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(HearthClimate.ID, "climate_hud"),
            (graphics, deltaTracker) -> ClimateHud.render(graphics)
        );
    }
}
