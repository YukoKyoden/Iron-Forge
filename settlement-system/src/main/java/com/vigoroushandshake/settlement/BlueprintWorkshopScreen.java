package com.vigoroushandshake.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BlueprintWorkshopScreen extends Screen {
    private static final int PANEL_W=520, PANEL_H=340, PAGE_SIZE=5;
    private EditBox nameInput, filterInput;
    private String filter="";
    private String pendingDelete="";
    private int page;

    public BlueprintWorkshopScreen(){super(Component.literal("Blueprint Workshop"));}

    private int left(){return (width-PANEL_W)/2;}
    private int top(){return (height-PANEL_H)/2;}

    @Override
    protected void init(){
        int x=left(),y=top();
        nameInput=new EditBox(font,x+18,y+72,224,20,Component.literal("Blueprint name"));
        nameInput.setMaxLength(24); nameInput.setHint(Component.literal("Name to save or rename"));
        addRenderableWidget(nameInput);
        addRenderableWidget(Button.builder(Component.literal("Save selection"),b->{
            String name=nameInput.getValue().trim();
            if(name.isBlank()){notify("Enter a name first.");return;}
            PacketDistributor.sendToServer(new SettlementNetworking.SaveBlueprintC2S(name));
        }).bounds(x+250,y+72,110,20).build());
        filterInput=new EditBox(font,x+18,y+108,174,20,Component.literal("Search blueprints"));
        filterInput.setMaxLength(24); filterInput.setHint(Component.literal("Filter by name"));
        filterInput.setValue(filter);
        addRenderableWidget(filterInput);
        addRenderableWidget(Button.builder(Component.literal("Filter"),b->{filter=filterInput.getValue().trim().toLowerCase(Locale.ROOT);page=0;rebuildWidgets();})
            .bounds(x+200,y+108,62,20).build());
        addRenderableWidget(Button.builder(Component.literal("Clear"),b->{filter="";page=0;rebuildWidgets();})
            .bounds(x+268,y+108,52,20).build());
        addRenderableWidget(Button.builder(Component.literal("Refresh"),b->PacketDistributor.sendToServer(new SettlementNetworking.RequestBlueprintListC2S()))
            .bounds(x+PANEL_W-130,y+72,92,20).build());
        addRenderableWidget(Button.builder(Component.literal("Town Center"),b->SettlementClient.returnToTownCenter())
            .bounds(x+PANEL_W-130,y+108,112,20).build());

        List<SettlementNetworking.BlueprintSummary> list=filtered();
        int pages=Math.max(1,(list.size()+PAGE_SIZE-1)/PAGE_SIZE);
        page=Math.max(0,Math.min(page,pages-1));
        int start=page*PAGE_SIZE,end=Math.min(list.size(),start+PAGE_SIZE);
        for(int i=start;i<end;i++){
            SettlementNetworking.BlueprintSummary item=list.get(i);
            int row=i-start, ry=y+146+row*28;
            addRenderableWidget(Button.builder(Component.literal("Preview"),b->{
                PacketDistributor.sendToServer(new SettlementNetworking.RequestBlueprintDataC2S(item.name()));
            }).bounds(x+330,ry,66,21).build());
            addRenderableWidget(Button.builder(Component.literal("Rename"),b->{
                if(nameInput==null||nameInput.getValue().trim().isBlank()){notify("Enter the new name in the name field.");return;}
                PacketDistributor.sendToServer(new SettlementNetworking.RenameBlueprintC2S(item.name(),nameInput.getValue().trim()));
            }).bounds(x+402,ry,62,21).build());
            String label=pendingDelete.equalsIgnoreCase(item.name())?"Confirm?":"Delete";
            addRenderableWidget(Button.builder(Component.literal(label),b->{
                if(!pendingDelete.equalsIgnoreCase(item.name())){pendingDelete=item.name();rebuildWidgets();}
                else {PacketDistributor.sendToServer(new SettlementNetworking.DeleteBlueprintC2S(item.name()));pendingDelete="";}
            }).bounds(x+470,ry,40,21).build());
        }
        addRenderableWidget(Button.builder(Component.literal("‹"),b->{page=Math.max(0,page-1);rebuildWidgets();})
            .bounds(x+18,y+310,30,20).build());
        addRenderableWidget(Button.builder(Component.literal("›"),b->{page=Math.min(pages-1,page+1);rebuildWidgets();})
            .bounds(x+54,y+310,30,20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose())
            .bounds(x+PANEL_W-74,y+310,56,20).build());
        setInitialFocus(nameInput);
    }

    private List<SettlementNetworking.BlueprintSummary> filtered(){
        List<SettlementNetworking.BlueprintSummary> all=SettlementClient.blueprintSummaries();
        if(filter.isBlank())return all;
        return all.stream().filter(b->b.name().toLowerCase(Locale.ROOT).contains(filter)).toList();
    }

    private void notify(String message){
        if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.displayClientMessage(Component.literal(message),true);
    }

    public void refreshList(){rebuildWidgets();}

    @Override
    public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        renderBackground(g,mouseX,mouseY,partialTick);
        int x=left(),y=top();
        List<SettlementNetworking.BlueprintSummary> list=filtered();
        int pages=Math.max(1,(list.size()+PAGE_SIZE-1)/PAGE_SIZE);
        int start=page*PAGE_SIZE,end=Math.min(list.size(),start+PAGE_SIZE);

        // Draw surfaces first. Text is intentionally deferred until after widget rendering
        // so it is not caught in the blurred background stratum on 1.21.1.
        SettlementGuiStyle.panel(g,x,y,PANEL_W,PANEL_H);
        SettlementGuiStyle.section(g,x+10,y+8,PANEL_W-20,50);
        if(list.isEmpty()){
            SettlementGuiStyle.section(g,x+14,y+164,PANEL_W-28,36);
        }else{
            for(int i=start;i<end;i++){
                int row=i-start,ry=y+146+row*28;
                SettlementGuiStyle.row(g,x+14,ry-2,PANEL_W-28,26);
            }
        }

        super.render(g,mouseX,mouseY,partialTick);

        // Foreground labels are drawn last for consistent, crisp text at every GUI scale.
        g.renderItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOK),x+17,y+12);
        g.drawString(font,"Blueprint Workshop",x+39,y+14,0xFFFFD55F,true);
        g.drawString(font,"Copy a build with the Builder's Wand, then save and reuse it.",x+18,y+31,0xFFE0E0E0);
        g.drawString(font,"SAVE A SELECTION",x+18,y+60,0xFFAAAAAA,true);
        g.drawString(font,"Your blueprint library",x+18,y+138,0xFFFFD55F,true);
        if(list.isEmpty()){
            g.drawString(font,filter.isBlank()?"No blueprints saved yet. Select two corners and save your first build.":"No blueprints match that search.",
                x+24,y+178,0xFFAAAAAA);
        }else{
            for(int i=start;i<end;i++){
                SettlementNetworking.BlueprintSummary item=list.get(i);
                int row=i-start,ry=y+146+row*28;
                g.drawString(font,item.name(),x+25,ry+3,0xFFFFFFFF,true);
                g.drawString(font,item.sizeX()+" × "+item.sizeY()+" × "+item.sizeZ()+"   •   "+item.blocks()+" blocks",
                    x+25,ry+14,0xFFAAAAAA);
            }
        }
        g.drawString(font,"Select Preview to enter 3D placement. R rotates, right-click builds, X cancels.",
            x+18,y+286,0xFFAAAAAA);
        g.drawString(font,"Page "+(page+1)+" / "+pages,x+104,y+315,0xFFAAAAAA);
    }

    @Override public boolean isPauseScreen(){return false;}
}
