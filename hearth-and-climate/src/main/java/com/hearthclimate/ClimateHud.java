package com.hearthclimate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid=HearthClimate.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class ClimateHud {
    private ClimateHud() {}

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ClimateReading.latest = null;
        ClimateReading.exhaustion = null;
        ClimateReading.thirst = null;
    }

    public static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Integer reading = ClimateReading.latest;
        if (reading == null || player == null || mc.options.hideGui || mc.gameMode == null
                || !mc.gameMode.canHurtPlayer() || mc.getCameraEntity() != player || !player.isAlive()) return;

        int temperature = reading;
        float frost = Mth.clamp((-temperature - 20) / 50.0F, 0.0F, 0.85F);
        if (frost > 0 && !player.isFullyFrozen()) drawFrost(graphics, frost);
        float heat = Mth.clamp((temperature - 24) / 60.0F, 0.0F, 0.8F);
        if (heat > 0) drawHeat(graphics, heat);
        drawTemperatureBar(graphics, player, temperature);
        if (ClimateReading.exhaustion != null) drawExhaustion(graphics, mc, ClimateReading.exhaustion);
        if (ClimateReading.thirst != null) drawThirst(graphics, mc, ClimateReading.thirst);
    }

    private static void drawTemperatureBar(GuiGraphics g, LocalPlayer player, int temperature) {
        int left = g.guiWidth() / 2 - 91;
        int hearts = Mth.ceil(Math.max(player.getMaxHealth(), player.getHealth()));
        int rows = Mth.ceil((hearts + Mth.ceil(player.getAbsorptionAmount())) / 20.0F);
        int rowHeight = Math.max(3, 10 - (rows - 2));
        int rowOffset = Math.max(0, rows - 1) * rowHeight;
        int armorOffset = player.getArmorValue() > 0 ? 10 : 0;
        int y = g.guiHeight() - 49 - rowOffset - armorOffset;

        g.fill(left - 1, y - 1, left + 82, y + 4, 0xd0000000);
        for (int i = 0; i <= 80; i += 3) {
            float t = i / 80.0F;
            int color = t < 0.5F ? blend(0x000066ff, 0x00ffe2aa, t * 2.0F)
                : blend(0x00ffe2aa, 0x00ff3d00, (t - 0.5F) * 2.0F);
            g.fill(left + i, y, left + Math.min(81, i + 3), y + 3, 0xff000000 | color);
        }
        int marker = left + Math.round(80 * (Mth.clamp(temperature, -90, 90) + 90) / 180.0F);
        g.fill(marker - 2, y - 2, marker + 3, y + 4, 0xff15191d);
        g.fill(marker - 1, y - 1, marker + 2, y + 3, 0xffffffff);
    }

    private static void drawExhaustion(GuiGraphics g, Minecraft mc, int value) {
        int x = g.guiWidth() - 90, y = g.guiHeight() - 12;
        String label = value >= 100 ? "Exhausted" : "Exhaustion";
        int color = value >= 100 ? 0xffff7622 : value >= 75 ? 0xffffc268 : 0xff9abf7f;
        drawRightBar(g, mc, x, y, label, value, color);
    }

    private static void drawThirst(GuiGraphics g, Minecraft mc, int value) {
        int x = g.guiWidth() - 90, y = g.guiHeight() - 35;
        drawRightBar(g, mc, x, y, "Thirst", value, 0xff398dff);
    }

    private static void drawRightBar(GuiGraphics g, Minecraft mc, int x, int y, String label, int value, int color) {
        g.drawString(mc.font, label, x + 81 - mc.font.width(label), y - 11, 0xffeeeeee, true);
        g.fill(x - 1, y - 1, x + 82, y + 4, 0xd0000000);
        g.fill(x, y, x + 81, y + 3, 0xff373b42);
        g.fill(x, y, x + Math.round(81 * Mth.clamp(value, 0, 100) / 100.0F), y + 3, color);
    }

    private static void drawHeat(GuiGraphics g, float intensity) {
        int w = g.guiWidth(), h = g.guiHeight(), steps = Math.min(w, h) / 5;
        for (int i = 0; i < steps; i += 2) {
            float edge = 1.0F - i / (float)steps;
            int alpha = Math.round(65 * edge * edge * intensity);
            int color = (alpha << 24) | 0x00ff4012;
            g.fill(i, i, w - i, i + 2, color);
            g.fill(i, h - i - 2, w - i, h - i, color);
            g.fill(i, i, i + 2, h - i, color);
            g.fill(w - i - 2, i, w - i, h - i, color);
        }
    }

    private static void drawFrost(GuiGraphics g, float intensity) {
        int w = g.guiWidth(), h = g.guiHeight();
        int alpha = Math.round(78 * intensity);
        int color = (alpha << 24) | 0x0069bfff;
        int edge = Math.max(8, Math.round(Math.min(w, h) * 0.12F * intensity));
        g.fill(0, 0, w, edge, color);
        g.fill(0, h - edge, w, h, color);
        g.fill(0, 0, edge, h, color);
        g.fill(w - edge, 0, w, h, color);
    }

    private static int blend(int a, int b, float t) {
        int r = Math.round(Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255));
        int green = Math.round(Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255));
        int blue = Math.round(Mth.lerp(t, a & 255, b & 255));
        return (r << 16) | (green << 8) | blue;
    }
}
