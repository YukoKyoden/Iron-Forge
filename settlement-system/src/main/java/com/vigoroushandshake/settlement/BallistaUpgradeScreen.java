package com.vigoroushandshake.settlement;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Real player inventory with an adjacent tower control panel. */
public final class BallistaUpgradeScreen extends InventoryScreen {
    private final SettlementNetworking.BallistaDataS2C data;
    public BallistaUpgradeScreen(SettlementNetworking.BallistaDataS2C data) {
        super(net.minecraft.client.Minecraft.getInstance().player);
        this.data = data;
    }
    private int panelX() { return (width - 176) / 2 - 134; }
    private int panelY() { return (height - 166) / 2; }
    @Override
    protected void init() {
        super.init();
        int x=panelX(), y=panelY();
        if (x < 0) return;
        if (data.canManage() && data.level() < data.maxLevel()) {
            this.addRenderableWidget(Button.builder(Component.literal("Upgrade tower"), b ->
                PacketDistributor.sendToServer(new SettlementNetworking.UpgradeBallistaC2S(data.x(),data.y(),data.z())))
                .bounds(x+5,y+139,124,20).build());
        }
    }
    @Override
    public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        super.render(g,mouseX,mouseY,partialTick);
        int x=panelX(), y=panelY();
        if (x<0) return;
        SettlementGuiStyle.panel(g,x,y,134,166);
        g.renderItem(new ItemStack(Items.CROSSBOW),x+7,y+4);
        g.drawString(font,"Tower - Level "+data.level(),x+27,y+8,0xFFFFD55F);
        g.drawString(font,"Damage: "+data.damage()+" HP",x+7,y+24,0xFFFFFFFF);
        g.drawString(font,"Range: "+data.range()+" blocks",x+7,y+37,0xFFFFFFFF);
        if(data.level()<data.maxLevel()){
            g.drawString(font,"Next: "+data.nextDamage()+" HP / "+data.nextRange()+" range",x+7,y+51,0xFFCCCCCC);
            g.drawString(font,"Upgrade materials",x+7,y+68,0xFFFFD55F);
            ItemStack first=new ItemStack(data.level()==3?Items.GOLD_INGOT:Items.IRON_INGOT);
            ItemStack second=new ItemStack(data.level()==1?Items.COPPER_INGOT:data.level()==2?Items.GOLD_INGOT:Items.DIAMOND);
            g.renderItem(first,x+22,y+82);g.renderItem(second,x+83,y+82);
            g.drawString(font,"x"+(data.level()==2?24:16),x+22,y+102,0xFFFFFFFF);
            g.drawString(font,"x"+(data.level()==3?4:8),x+83,y+102,0xFFFFFFFF);
            g.drawString(font,"Uses your inventory",x+7,y+120,0xFFCCCCCC);
        } else g.drawString(font,"Maximum level",x+7,y+70,0xFF55FF55);
        // Draw widgets above the side panel.
        for (var child : children()) if (child instanceof Button button && button.getX()==x+5 && button.getY()==y+139)
            button.render(g,mouseX,mouseY,partialTick);
    }
}
