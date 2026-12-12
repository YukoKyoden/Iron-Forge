package com.vigoroushandshake.settlement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BlueprintWorkshopScreen extends Screen {
    private static final int PAGE_SIZE = 6;
    private EditBox nameInput;
    private int page;

    public BlueprintWorkshopScreen() {
        super(Component.literal("Blueprint Workshop"));
    }

    @Override
    protected void init() {
        int panelWidth = 356;
        int left = (this.width - panelWidth) / 2;
        int top = Math.max(12, (this.height - 320) / 2);

        this.nameInput = new EditBox(this.font, left + 14, top + 42, 220, 20, Component.literal("Blueprint name"));
        this.nameInput.setMaxLength(24);
        this.nameInput.setHint(Component.literal("e.g. castle_wall"));
        this.addRenderableWidget(this.nameInput);
        this.addRenderableWidget(Button.builder(Component.literal("Save selection"), button -> {
            String name = this.nameInput.getValue().trim();
            if (name.isBlank()) {
                Minecraft.getInstance().player.displayClientMessage(Component.literal("Enter a name for this blueprint."), false);
                return;
            }
            PacketDistributor.sendToServer(new SettlementNetworking.SaveBlueprintC2S(name));
        }).bounds(left + 240, top + 42, 102, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Refresh"), button ->
            PacketDistributor.sendToServer(new SettlementNetworking.RequestBlueprintListC2S()))
            .bounds(left + 14, top + 70, 78, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> this.onClose())
            .bounds(left + 264, top + 70, 78, 20).build());

        java.util.List<String> names = SettlementClient.blueprintNames();
        int pageCount = Math.max(1, (names.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pageCount - 1));
        int start = page * PAGE_SIZE;
        int end = Math.min(names.size(), start + PAGE_SIZE);
        int rowY = top + 112;
        for (int i = start; i < end; i++) {
            String name = names.get(i);
            int y = rowY + (i - start) * 28;
            this.addRenderableWidget(Button.builder(Component.literal("Preview"), button ->
                PacketDistributor.sendToServer(new SettlementNetworking.RequestBlueprintDataC2S(name)))
                .bounds(left + 204, y, 68, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("Delete"), button ->
                PacketDistributor.sendToServer(new SettlementNetworking.DeleteBlueprintC2S(name)))
                .bounds(left + 278, y, 64, 20).build());
        }
        this.addRenderableWidget(Button.builder(Component.literal("<"), button -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(left + 14, top + 286, 34, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            page = Math.min(pageCount - 1, page + 1);
            rebuildWidgets();
        }).bounds(left + 56, top + 286, 34, 20).build());
        this.setInitialFocus(this.nameInput);
    }

    public void refreshList() {
        this.rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelWidth = 356;
        int panelHeight = 320;
        int left = (this.width - panelWidth) / 2;
        int top = Math.max(12, (this.height - panelHeight) / 2);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xEE17212B);
        graphics.fill(left, top, left + panelWidth, top + 2, 0xFF63B8D8);
        graphics.drawCenteredString(this.font, "Blueprint Workshop", this.width / 2, top + 12, 0xFFFFFF);
        graphics.drawString(this.font, "Select two corners with the Builder's Wand, then save.", left + 14, top + 30, 0xC8D5DE);
        graphics.drawString(this.font, "Your saved structures", left + 14, top + 100, 0xFFFFFF);

        java.util.List<String> names = SettlementClient.blueprintNames();
        int pageCount = Math.max(1, (names.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int start = page * PAGE_SIZE;
        int end = Math.min(names.size(), start + PAGE_SIZE);
        if (names.isEmpty()) {
            graphics.drawString(this.font, "No blueprints yet. Copy a build with the wand first.", left + 14, top + 132, 0xAAB7C2);
        } else {
            for (int i = start; i < end; i++) {
                int y = top + 118 + (i - start) * 28;
                graphics.fill(left + 10, y - 3, left + 194, y + 21, 0x66313F4C);
                graphics.drawString(this.font, names.get(i), left + 18, y + 4, 0xE8EEF2);
            }
        }
        graphics.drawString(this.font, "Preview follows your crosshair. R rotates; right-click starts building; X cancels.",
            left + 14, top + 258, 0xAAB7C2);
        graphics.drawString(this.font, "Page " + (page + 1) + " / " + pageCount, left + 104, top + 292, 0xAAB7C2);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
