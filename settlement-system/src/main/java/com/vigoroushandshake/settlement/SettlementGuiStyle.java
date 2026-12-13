package com.vigoroushandshake.settlement;

import net.minecraft.client.gui.GuiGraphics;

/** Small vanilla-style bevels shared by settlement screens and HUD panels. */
public final class SettlementGuiStyle {
    private SettlementGuiStyle() {}

    public static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, 0xFF101010);
        graphics.fill(x + 1, y + 1, x + width - 1, y + 2, 0xFF77746A);
        graphics.fill(x + 1, y + 1, x + 2, y + height - 1, 0xFF77746A);
        graphics.fill(x + width - 2, y + 1, x + width - 1, y + height - 1, 0xFF171714);
        graphics.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, 0xFF171714);
        graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, 0xFF30302D);
    }

    public static void section(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, 0xFF101010);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF514E45);
        graphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFF242420);
    }

    public static void row(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, 0xFF292925);
        graphics.fill(x, y, x + 2, y + height, 0xFF514E45);
    }

    public static void hud(GuiGraphics graphics, int x, int y, int width, int height, int accent) {
        graphics.fill(x, y, x + width, y + height, 0xE6000000);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xE62B2B2B);
        graphics.fill(x + 4, y + 4, x + width - 4, y + 5, accent);
    }
}
