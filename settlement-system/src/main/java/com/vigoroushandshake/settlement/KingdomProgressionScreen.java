package com.vigoroushandshake.settlement;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Vanilla-styled world-tier browser inspired by Apotheosis World Tiers.
 * It presents the kingdom's current tier, the next tier's checklist and the
 * practical effects of each tier using native Minecraft item artwork.
 */
public final class KingdomProgressionScreen extends Screen {
    private static final int PANEL_W = 600;
    private static final int PANEL_H = 350;
    private static final int REQUIREMENTS_PER_PAGE = 5;

    private SettlementNetworking.TownCenterDataS2C data;
    private int selectedTier = -1;
    private int requirementPage;

    public KingdomProgressionScreen(SettlementNetworking.TownCenterDataS2C data) {
        super(Component.literal("Kingdom Progression"));
        this.data = data;
    }

    public void setData(SettlementNetworking.TownCenterDataS2C data) {
        this.data = data;
        this.rebuildWidgets();
    }

    private int left() { return (this.width - PANEL_W) / 2; }
    private int top() { return (this.height - PANEL_H) / 2; }

    private SettlementTier currentTier() {
        if (data == null) return SettlementTier.HAVEN;
        for (SettlementTier tier : SettlementTier.values()) {
            if (tier.label.equalsIgnoreCase(data.tier())) return tier;
        }
        return SettlementTier.HAVEN;
    }

    private ItemStack tierIcon(SettlementTier tier) {
        return switch (tier) {
            case HAVEN -> new ItemStack(Blocks.CAMPFIRE);
            case FRONTIER -> new ItemStack(Blocks.OAK_PLANKS);
            case ASCENT -> new ItemStack(Items.IRON_SWORD);
            case STRONGHOLD -> new ItemStack(Items.SHIELD);
            case SUMMIT -> new ItemStack(Blocks.DIAMOND_BLOCK);
            case PINNACLE -> new ItemStack(Blocks.NETHERITE_BLOCK);
        };
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        SettlementTier current = currentTier();
        if (selectedTier < 0) selectedTier = Math.min(current.ordinal() + 1, SettlementTier.values().length - 1);

        SettlementTier[] tiers = SettlementTier.values();
        for (int i = 0; i < tiers.length; i++) {
            final int selected = i;
            this.addRenderableWidget(Button.builder(Component.literal(tiers[i].label), b -> {
                selectedTier = selected;
                requirementPage = 0;
                rebuildWidgets();
            }).bounds(x + 18, y + 76 + i * 38, 142, 30).build());
        }

        if (data != null && current != SettlementTier.PINNACLE && selectedTier == current.next().ordinal()) {
            this.addRenderableWidget(Button.builder(Component.literal("‹"), b -> {
                requirementPage = Math.max(0, requirementPage - 1);
            }).bounds(x + 180, y + PANEL_H - 24, 26, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("›"), b -> {
                int pages = Math.max(1, (data.progressionRequirements().size()
                    + REQUIREMENTS_PER_PAGE - 1) / REQUIREMENTS_PER_PAGE);
                requirementPage = Math.min(Math.max(0, pages - 1), requirementPage + 1);
            }).bounds(x + 210, y + PANEL_H - 24, 26, 20).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Back to Town Center"), b -> {
            if (data == null) {
                onClose();
                return;
            }
            net.minecraft.client.Minecraft.getInstance().setScreen(new TownCenterScreen(data));
            PacketDistributor.sendToServer(new SettlementNetworking.RequestTownCenterC2S(
                data.coreX(), data.coreY(), data.coreZ()));
        }).bounds(x + PANEL_W - 156, y + PANEL_H - 24, 138, 20).build());

        if (data != null && data.owner() && selectedTier == current.next().ordinal()
            && data.canUpgrade() && !data.raidActive()) {
            this.addRenderableWidget(Button.builder(Component.literal("Begin Promotion Defense"), b -> {
                PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(
                    6, data.coreX(), data.coreY(), data.coreZ(), "", false));
            }).bounds(x + 260, y + PANEL_H - 24, 150, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        SettlementGuiStyle.panel(g, x, y, PANEL_W, PANEL_H);
        SettlementGuiStyle.section(g, x + 10, y + 8, PANEL_W - 20, 54);
        SettlementGuiStyle.section(g, x + 10, y + 68, 160, PANEL_H - 80);
        SettlementGuiStyle.section(g, x + 176, y + 68, PANEL_W - 186, PANEL_H - 80);
        super.render(g, mouseX, mouseY, partialTick);

        g.renderItem(new ItemStack(SettlementBlocks.CORE_ITEM.get()), x + 20, y + 18);
        g.drawString(this.font, "KINGDOM PROGRESSION", x + 44, y + 15, 0xFFFFD55F, true);
        g.drawString(this.font, data == null ? "World tier information unavailable"
            : data.name() + "  •  Current tier: " + data.tier(), x + 44, y + 32, 0xFFE0E0E0);

        SettlementTier current = currentTier();
        SettlementTier selected = SettlementTier.values()[Math.max(0,
            Math.min(SettlementTier.values().length - 1, selectedTier))];
        for (int i = 0; i < SettlementTier.values().length; i++) {
            SettlementTier tier = SettlementTier.values()[i];
            int iy = y + 83 + i * 38;
            g.renderItem(tierIcon(tier), x + 25, iy);
            if (i == selected.ordinal()) g.fill(x + 157, iy - 3, x + 160, iy + 23, 0xFFFFD55F);
            if (i == current.ordinal()) {
                g.fill(x + 18, iy - 3, x + 21, iy + 23, 0xFF55FF55);
                g.drawString(this.font, "NOW", x + 133, iy + 5, 0xFF55FF55, true);
            } else if (i == current.next().ordinal()) {
                g.drawString(this.font, "NEXT", x + 128, iy + 5, 0xFFFFD55F, true);
            } else if (i > current.ordinal()) {
                g.drawString(this.font, "LOCK", x + 128, iy + 5, 0xFF888888);
            }
        }

        int rx = x + 190;
        int rw = PANEL_W - 214;
        g.renderItem(tierIcon(selected), rx, y + 82);
        g.drawString(this.font, selected.label.toUpperCase(java.util.Locale.ROOT),
            rx + 24, y + 82, 0xFFFFD55F, true);
        g.drawString(this.font, "WORLD TIER  " + (selected.ordinal() + 1) + " / " + SettlementTier.values().length,
            rx + 24, y + 96, 0xFFAAAAAA);

        if (selected.ordinal() == current.ordinal() + 1) {
            renderNextTier(g, rx, y, rw, selected);
        } else if (selected.ordinal() <= current.ordinal()) {
            renderTierEffects(g, rx, y, rw, selected, true);
        } else {
            renderTierEffects(g, rx, y, rw, selected, false);
            g.drawString(this.font, "Reach " + SettlementTier.values()[selected.ordinal() - 1].label + " to unlock this tier.",
                rx, y + 312, 0xFFFFAA55, true);
        }

        if (data != null && selected.ordinal() == current.ordinal() + 1) {
            List<String> requirements = data.progressionRequirements();
            int pages = Math.max(1, (requirements.size() + REQUIREMENTS_PER_PAGE - 1) / REQUIREMENTS_PER_PAGE);
            requirementPage = Math.max(0, Math.min(requirementPage, pages - 1));
            int start = requirementPage * REQUIREMENTS_PER_PAGE;
            int end = Math.min(requirements.size(), start + REQUIREMENTS_PER_PAGE);
            for (int i = start; i < end; i++) {
                String line = requirements.get(i);
                boolean complete = line.startsWith("✓");
                SettlementGuiStyle.row(g, rx - 3, y + 245 + (i - start) * 12, rw - 2, 11);
                g.drawString(this.font, line, rx + 3, y + 247 + (i - start) * 12,
                    complete ? 0xFF77DD77 : 0xFFFF7777);
            }
            g.drawString(this.font, requirements.isEmpty() ? "No additional requirements."
                : "Page " + (requirementPage + 1) + " / " + pages + "   •   " + requirements.size() + " milestones",
                rx, y + 310, 0xFFAAAAAA);
        }
    }

    private void renderNextTier(GuiGraphics g, int x, int y, int width, SettlementTier tier) {
        g.drawString(this.font, "NEXT KINGDOM LEVEL", x, y + 116, 0xFF55FF55, true);
        g.drawString(this.font, "Territory: " + tier.radius + " blocks   •   Members: " + tier.memberLimit
            + "   •   Buildings: " + tier.buildingLimit, x, y + 132, 0xFFE0E0E0);
        g.drawString(this.font, "Defense slots: " + tier.defenseCapacity + "   •   Watchtowers: "
            + tier.requiredWatchtowers + "   •   Raid waves: " + tier.raidWaves, x, y + 147, 0xFFE0E0E0);
        g.drawWordWrap(this.font, Component.literal("World threat: " + tier.threatDescription),
            x, y + 163, width, 0xFFCCCCCC);
        g.drawString(this.font, "Enemy health: " + String.format(java.util.Locale.ROOT, "%.2fx", tier.healthMultiplier())
            + "   •   Elite: " + tier.eliteChanceLabel(), x, y + 181, 0xFFE0E0E0);
        g.drawString(this.font, "Champions: " + tier.championChanceLabel() + "   •   Invaders: " + tier.invaderChanceLabel(),
            x, y + 194, 0xFFE0E0E0);
        g.drawWordWrap(this.font, Component.literal("Unlocks: " + tier.unlockSummary()),
            x, y + 208, width, 0xFFCCCCCC);
        g.drawString(this.font, "REQUIREMENTS TO ADVANCE", x, y + 232, 0xFFFFD55F, true);
    }

    private void renderTierEffects(GuiGraphics g, int x, int y, int width, SettlementTier tier, boolean reached) {
        g.drawString(this.font, reached ? "CURRENT KINGDOM IMPLICATIONS" : "FUTURE KINGDOM PREVIEW",
            x, y + 118, reached ? 0xFF55FF55 : 0xFFAAAAAA, true);
        g.drawString(this.font, "Territory radius: " + tier.radius + " blocks", x, y + 139, 0xFFE0E0E0);
        g.drawString(this.font, "Member capacity: " + tier.memberLimit + "   •   Building capacity: " + tier.buildingLimit,
            x, y + 155, 0xFFE0E0E0);
        g.drawString(this.font, "Defense capacity: " + tier.defenseCapacity + "   •   Required watchtowers: " + tier.requiredWatchtowers,
            x, y + 171, 0xFFE0E0E0);
        g.drawString(this.font, "Raid waves: " + tier.raidWaves + "   •   Enemy health: "
            + String.format(java.util.Locale.ROOT, "%.2fx", tier.healthMultiplier()), x, y + 187, 0xFFE0E0E0);
        g.drawString(this.font, "Elite: " + tier.eliteChanceLabel() + "   •   Champions: "
            + tier.championChanceLabel() + "   •   Invaders: " + tier.invaderChanceLabel(), x, y + 203, 0xFFE0E0E0);
        g.drawWordWrap(this.font, Component.literal("World threat: " + tier.threatDescription),
            x, y + 219, width, 0xFFCCCCCC);
        g.drawWordWrap(this.font, Component.literal("Equipment: " + tier.equipmentSummary()),
            x, y + 244, width, 0xFFCCCCCC);
        g.drawWordWrap(this.font, Component.literal("Loot: " + tier.lootSummary()),
            x, y + 269, width, 0xFFCCCCCC);
        g.drawWordWrap(this.font, Component.literal("Unlocks: " + tier.unlockSummary()),
            x, y + 294, width, 0xFFCCCCCC);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
