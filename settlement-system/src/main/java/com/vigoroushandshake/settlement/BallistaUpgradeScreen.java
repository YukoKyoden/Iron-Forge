package com.vigoroushandshake.settlement;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Compact upgrade console opened by right-clicking the ballista tower's base block. */
public final class BallistaUpgradeScreen extends Screen {
    private static final int PANEL_W = 320;
    private static final int PANEL_H = 224;
    private final SettlementNetworking.BallistaDataS2C data;

    public BallistaUpgradeScreen(SettlementNetworking.BallistaDataS2C data) {
        super(Component.literal("Ballista Tower"));
        this.data = data;
    }

    @Override
    protected void init() {
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;
        if (data.canManage() && data.level() < data.maxLevel()) {
            Button upgrade = Button.builder(Component.literal(data.canAfford() ? "Upgrade Ballista" : "Vault materials missing"),
                button -> PacketDistributor.sendToServer(new SettlementNetworking.UpgradeBallistaC2S(
                    data.x(), data.y(), data.z())))
                .bounds(x + 18, y + 184, 180, 22).build();
            upgrade.active = data.canAfford();
            this.addRenderableWidget(upgrade);
        }
        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
            .bounds(x + PANEL_W - 88, y + 184, 70, 22).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int x = (this.width - PANEL_W) / 2;
        int y = (this.height - PANEL_H) / 2;
        SettlementGuiStyle.panel(graphics,x,y,PANEL_W,PANEL_H);
        SettlementGuiStyle.section(graphics,x+10,y+10,PANEL_W-20,34);
        SettlementGuiStyle.section(graphics,x+14,y+52,PANEL_W-28,96);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.renderItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CROSSBOW),x+18,y+17);
        graphics.drawString(font, "Ballista Tower", x + 42, y + 17, 0xFFFFD55F, true);
        graphics.drawString(font, "Current level", x + 22, y + 62, 0xFFAAAAAA, true);
        graphics.drawString(font, data.level() + " / " + data.maxLevel(), x + 22, y + 77, 0xFFFFAA00, true);
        graphics.drawString(font, "Horizontal attack radius", x + 22, y + 99, 0xFFAAAAAA);
        graphics.drawString(font, data.range() + " blocks", x + 130, y + 99, 0xFF55FFFF, true);
        graphics.drawString(font, "Damage per hit", x + 22, y + 116, 0xFFAAAAAA);
        graphics.drawString(font, data.damage() + " HP", x + 130, y + 116, 0xFFFFAA00, true);
        if (data.level() < data.maxLevel()) {
            graphics.drawString(font, "NEXT UPGRADE", x + 22, y + 134, 0xFFFFD55F, true);
            graphics.drawString(font, data.nextRange() + " blocks  /  " + data.nextDamage() + " damage",
                x + 130, y + 134, 0xFFFFFFFF);
            graphics.drawString(font, "Vault cost: " + data.cost(), x + 22, y + 149, 0xFFAAAAAA);
        } else {
            graphics.drawString(font, "MAXIMUM BALLISTA LEVEL REACHED", x + 22, y + 136, 0xFF55FF55, true);
        }
        graphics.drawString(font, data.canManage()
            ? "Cyan ring = attack radius. Vault pays upgrades."
            : "Only settlement owners and stewards can upgrade this tower.",
            x + 18, y + 160, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
