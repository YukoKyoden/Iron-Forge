package com.vigoroushandshake.settlement;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class InvitePlayersScreen extends Screen {
    private final SettlementNetworking.TownCenterDataS2C data;
    private EditBox name;
    public InvitePlayersScreen(SettlementNetworking.TownCenterDataS2C data) {
        super(Component.literal("Invite players"));
        this.data=data;
    }
    private int x(){return (width-218)/2;}
    private int y(){return (height-96)/2;}
    @Override protected void init(){
        int x=x(),y=y();
        name=new EditBox(font,x+12,y+34,136,20,Component.literal("Player name"));
        name.setMaxLength(16);
        name.setHint(Component.literal("Player name"));
        
        addRenderableWidget(name);
        name.setEditable(data.canManage());
        Button invite=Button.builder(Component.literal("Invite"),b->invite()).bounds(x+154,y+34,52,20).build();
        invite.active=false;
        name.setResponder(value->invite.active=data.canManage()&&value.matches("[A-Za-z0-9_]{1,16}"));
        addRenderableWidget(invite);
        addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(x+12,y+66,194,20).build());
        setInitialFocus(name);
    }
    private void invite(){
        String target=name.getValue().trim();
        if(!data.canManage()||!target.matches("[A-Za-z0-9_]{1,16}"))return;
        PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(2,data.coreX(),data.coreY(),data.coreZ(),target,false));
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==257 || key==335){invite();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        SettlementGuiStyle.panel(g,x(),y(),218,96);
        g.drawString(font,"Invite players",x()+12,y()+12,0xFFFFD55F);
        super.render(g,mx,my,partial);
    }
    @Override public void onClose(){
        super.onClose();
        PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(0,data.coreX(),data.coreY(),data.coreZ(),"",false));
    }
    @Override public boolean isPauseScreen(){return false;}
}
