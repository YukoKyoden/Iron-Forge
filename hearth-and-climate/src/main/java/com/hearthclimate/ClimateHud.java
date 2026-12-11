package com.hearthclimate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid=HearthClimate.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class ClimateHud {
    private ClimateHud() {}

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { ClimateSync.latest = null; }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        ClimateSync s = ClimateSync.latest;
        if (!Settings.on("hud") || s == null || mc.player == null || mc.level == null
                || mc.options.hideGui || mc.player.isCreative() || mc.player.isSpectator()) return;

        int x = 10 + Settings.num("hudOffsetX", 0, -500, 500);
        int y = g.guiHeight() - 62 + Settings.num("hudOffsetY", 0, -500, 500);
        int width = 104;
        g.fill(x - 4, y - 4, x + width, y + 43, 0x99090d12);

        int tempColor = s.temperature() < 25 ? 0xff6cb9ff : s.temperature() > 75 ? 0xffff925e : 0xff8bd49b;
        drawBar(g, mc, x, y, "TEMP", s.temperature(), tempColor, temperatureLabel(s.temperature()));
        drawBar(g, mc, x, y + 14, "WATER", s.hydration(), 0xff63bff2, s.hydration() + "%");
        drawBar(g, mc, x, y + 28, "REST", 100 - s.fatigue(), 0xffe8c56e, s.fatigue() + "% tired");
    }

    private static String temperatureLabel(int value) {
        if (value < 15) return "FROST";
        if (value < 25) return "COLD";
        if (value > 90) return "HEAT";
        if (value > 75) return "HOT";
        return "OK";
    }

    private static void drawBar(GuiGraphics g, Minecraft mc, int x, int y, String label, int value, int color, String suffix) {
        g.drawString(mc.font, label, x, y, 0xffeeeeee, true);
        int barX = x + 39, barY = y + 2, barW = 42, barH = 5;
        g.fill(barX, barY, barX + barW, barY + barH, 0xff30343a);
        g.fill(barX, barY, barX + Math.round(barW * Math.max(0, Math.min(100, value)) / 100.0f), barY + barH, color);
        g.drawString(mc.font, suffix, x + 85, y, 0xffeeeeee, true);
    }
}
