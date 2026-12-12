package com.vigoroushandshake.settlement;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class TownCenterScreen extends Screen {
    private static final int PANEL_W=520, PANEL_H=338, PAGE_SIZE=6;
    private SettlementNetworking.TownCenterDataS2C data;
    private int tab;
    private int memberPage;
    private EditBox textInput;
    private boolean confirmLeave;

    public TownCenterScreen(SettlementNetworking.TownCenterDataS2C data) {
        super(Component.literal("Town Center"));
        this.data=data;
    }

    public void setData(SettlementNetworking.TownCenterDataS2C data) {
        this.data=data;
        this.rebuildWidgets();
    }

    private int left() { return (this.width-PANEL_W)/2; }
    private int top() { return (this.height-PANEL_H)/2; }

    @Override
    protected void init() {
        int x=left(), y=top();
        String[] tabs={"Overview","Vault","Buildings","Raids","Members"};
        for(int i=0;i<tabs.length;i++){
            final int selected=i;
            this.addRenderableWidget(Button.builder(Component.literal(tabs[i]),b->{tab=selected;rebuildWidgets();})
                .bounds(x+14+i*98,y+46,92,22).build());
        }
        this.addRenderableWidget(Button.builder(Component.literal("Refresh"),b->refresh())
            .bounds(x+PANEL_W-112,y+12,62,20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose())
            .bounds(x+PANEL_W-44,y+12,32,20).build());

        if(data==null) return;
        switch(tab){
            case 0 -> initOverview(x,y);
            case 1 -> initVault(x,y);
            case 2 -> initBuildings(x,y);
            case 3 -> initRaids(x,y);
            case 4 -> initMembers(x,y);
            default -> {}
        }
    }

    private void initOverview(int x,int y) {
        if(data.owner()){
            textInput=new EditBox(this.font,x+18,y+220,252,20,Component.literal("Settlement name"));
            textInput.setMaxLength(32); textInput.setValue(data.name());
            this.addRenderableWidget(textInput);
            this.addRenderableWidget(Button.builder(Component.literal("Rename"),b->{
                if(textInput!=null&&!textInput.getValue().trim().isEmpty()) action(1,textInput.getValue().trim(),false);
            }).bounds(x+278,y+220,78,20).build());
        }
        this.addRenderableWidget(Button.builder(Component.literal(data.home()?"Home Settlement":"Set as Home"),b->action(5,"",false))
            .bounds(x+18,y+252,132,22).build());
        if(data.canManage()){
            this.addRenderableWidget(Button.builder(Component.literal("Blueprint Workshop"),b->SettlementClient.openWorkshop())
                .bounds(x+160,y+252,190,22).build());
        }
        this.addRenderableWidget(Button.builder(Component.literal("Open Vault"),b->action(0,"",false))
            .bounds(x+360,y+252,142,22).build());
        if(data.canManage()){
            Button repair=Button.builder(Component.literal("Repair  (+50)"),b->action(7,"",false))
                .bounds(x+18,y+282,132,22).build();
            repair.active=data.coreHealth()<data.maxCoreHealth();
            this.addRenderableWidget(repair);
        }
        if(data.owner()){
            Button promote=Button.builder(Component.literal(data.promotionPaid()?"Resume Promotion":"Promote to "+data.nextTier()),b->action(6,"",false))
                .bounds(x+160,y+282,190,22).build();
            promote.active=data.canUpgrade()&&!data.raidActive();
            this.addRenderableWidget(promote);
        }
    }

    private void initVault(int x,int y) {
        this.addRenderableWidget(Button.builder(Component.literal("Open 54-slot Vault"),b->action(0,"",false))
            .bounds(x+18,y+224,180,24).build());
    }

    private void initBuildings(int x,int y) {
        if(data.canManage()){
            boolean hasProject=!data.projectStatus().contains("No active");
            Button resume=Button.builder(Component.literal("Resume construction"),b->action(11,"",false))
                .bounds(x+18,y+294,170,22).build();
            resume.active=hasProject&&data.projectStatus().toLowerCase(java.util.Locale.ROOT).contains("paused");
            this.addRenderableWidget(resume);
            Button cancel=Button.builder(Component.literal("Cancel construction"),b->action(12,"",false))
                .bounds(x+198,y+294,170,22).build();
            cancel.active=hasProject;
            this.addRenderableWidget(cancel);
        }
    }

    private void initRaids(int x,int y) {
        if(data.owner()){
            this.addRenderableWidget(Button.builder(Component.literal("Player raids: "+(data.playerRaids()?"ON":"OFF")),
                b->action(9,"",!data.playerRaids())).bounds(x+18,y+246,180,22).build());
            this.addRenderableWidget(Button.builder(Component.literal("Scheduled raids: "+(data.scheduledRaids()?"ON":"OFF")),
                b->action(10,"",!data.scheduledRaids())).bounds(x+208,y+246,190,22).build());
        }
        if(data.owner()){
            Button promote=Button.builder(Component.literal(data.promotionPaid()?"Resume promotion":"Start promotion raid"),
                b->action(6,"",false)).bounds(x+18,y+278,190,22).build();
            promote.active=data.canUpgrade()&&!data.raidActive();
            this.addRenderableWidget(promote);
        }
    }

    private void initMembers(int x,int y) {
        if(data.canManage()){
            textInput=new EditBox(this.font,x+18,y+94,220,20,Component.literal("Online player name"));
            textInput.setMaxLength(32); textInput.setHint(Component.literal("Player to invite"));
            this.addRenderableWidget(textInput);
            this.addRenderableWidget(Button.builder(Component.literal("Invite"),b->{
                if(textInput!=null&&!textInput.getValue().trim().isEmpty()) action(2,textInput.getValue().trim(),false);
            }).bounds(x+246,y+94,76,20).build());
        }
        List<SettlementNetworking.MemberInfo> members=data.members();
        int pages=Math.max(1,(members.size()+PAGE_SIZE-1)/PAGE_SIZE);
        memberPage=Math.max(0,Math.min(memberPage,pages-1));
        int start=memberPage*PAGE_SIZE,end=Math.min(members.size(),start+PAGE_SIZE);
        for(int i=start;i<end;i++){
            SettlementNetworking.MemberInfo member=members.get(i);
            if(member.role().equals("OWNER")) continue;
            int row=i-start, ry=y+130+row*26;
            if(data.owner()){
                this.addRenderableWidget(Button.builder(Component.literal(member.role().equals("STEWARD")?"Demote":"Make steward"),
                    b->action(4,member.uuid(),!member.role().equals("STEWARD")))
                    .bounds(x+310,ry,92,20).build());
            }
            if(data.canManage() && (data.owner()||!member.role().equals("STEWARD"))){
                this.addRenderableWidget(Button.builder(Component.literal("Remove"),b->action(3,member.uuid(),false))
                    .bounds(x+408,ry,76,20).build());
            }
        }
        this.addRenderableWidget(Button.builder(Component.literal("‹"),b->{memberPage=Math.max(0,memberPage-1);rebuildWidgets();})
            .bounds(x+18,y+292,30,20).build());
        this.addRenderableWidget(Button.builder(Component.literal("›"),b->{memberPage=Math.min(pages-1,memberPage+1);rebuildWidgets();})
            .bounds(x+54,y+292,30,20).build());
        if(!data.owner()){
            this.addRenderableWidget(Button.builder(Component.literal(confirmLeave?"Confirm leave?":"Leave settlement"),b->{
                if(!confirmLeave){confirmLeave=true;rebuildWidgets();}
                else action(14,"",false);
            }).bounds(x+104,y+292,132,20).build());
        }
    }

    private void action(int action,String target,boolean enabled) {
        if(data==null)return;
        PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(action,
            data.coreX(),data.coreY(),data.coreZ(),target,enabled));
    }

    private void refresh() {
        if(data==null)return;
        PacketDistributor.sendToServer(new SettlementNetworking.RequestTownCenterC2S(data.coreX(),data.coreY(),data.coreZ()));
    }

    @Override
    public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        this.renderBackground(g,mouseX,mouseY,partialTick);
        int x=left(),y=top();
        g.fill(x,y,x+PANEL_W,y+PANEL_H,0xF0141C24);
        g.fill(x,y,x+PANEL_W,y+3,0xFF63B8D8);
        g.fill(x+10,y+8,x+PANEL_W-10,y+38,0xFF202C36);
        g.fill(x+10,y+74,x+PANEL_W-10,y+PANEL_H-12,0xCC1C2731);
        g.fill(x+14,y+72,x+PANEL_W-14,y+73,0xFF415462);
        if(data!=null && tab==4) renderMemberRowBackgrounds(g,x,y);
        super.render(g,mouseX,mouseY,partialTick);
        // Draw custom copy after widgets so it stays in the crisp foreground GUI layer.
        g.drawString(this.font,"THE VIGOROUS HANDSHAKE",x+18,y+12,0xFF80C9E0,true);
        g.drawString(this.font,data==null?"Town Center":data.name()+"  /  "+data.tier(),x+18,y+25,0xFFFFFFFF,true);
        if(data!=null) renderTab(g,x,y);
    }

    private void renderMemberRowBackgrounds(GuiGraphics g,int x,int y) {
        List<SettlementNetworking.MemberInfo> members=data.members();
        int start=memberPage*PAGE_SIZE,end=Math.min(members.size(),start+PAGE_SIZE);
        for(int i=start;i<end;i++){
            int row=i-start, ry=y+130+row*26;
            g.fill(x+16,ry-4,x+PANEL_W-16,ry+18,0x66313F4C);
        }
    }

    private void renderTab(GuiGraphics g,int x,int y) {
        switch(tab){
            case 0 -> {
                g.drawString(font,"SETTLEMENT OVERVIEW",x+18,y+86,0xFF80C9E0,true);
                g.drawString(font,"Territory radius",x+18,y+104,0xFFB9C7D0);
                g.drawString(font,data.radius()+" blocks",x+150,y+104,0xFFFFFFFF);
                g.drawString(font,"Members",x+18,y+119,0xFFB9C7D0);
                g.drawString(font,data.memberCount()+" / "+data.memberLimit(),x+150,y+119,0xFFFFFFFF);
                g.drawString(font,"Buildings",x+18,y+134,0xFFB9C7D0);
                g.drawString(font,data.buildingCount()+" / "+data.buildingLimit(),x+150,y+134,0xFFFFFFFF);
                g.drawString(font,"Defense structures",x+18,y+149,0xFFB9C7D0);
                g.drawString(font,data.defenseStructures()+" / "+data.defenseCapacity(),x+150,y+149,0xFFFFFFFF);
                g.drawString(font,"Town Center integrity",x+18,y+172,0xFFB9C7D0);
                drawBar(g,x+18,y+187,300,8,data.coreHealth(),data.maxCoreHealth(),0xFF59C88A);
                g.drawString(font,data.coreHealth()+" / "+data.maxCoreHealth(),x+328,y+185,0xFFFFFFFF);
                g.drawString(font,"Raid record  "+data.raidWins()+" wins  •  "+data.raidDefenses()+" defenses",x+18,y+204,0xFFB9C7D0);
                if(data.owner()) g.drawString(font,"Rename your settlement using the field below.",x+18,y+211,0xFF91A8B6);
            }
            case 1 -> {
                g.drawString(font,"TOWN CENTER VAULT",x+18,y+88,0xFF80C9E0,true);
                g.drawString(font,"A shared 54-slot resource store for your settlement.",x+18,y+112,0xFFE2E8EC);
                g.drawString(font,"Blueprint construction withdraws materials here automatically.",x+18,y+130,0xFFB9C7D0);
                g.drawString(font,"Your items stay stored in the Town Center between sessions.",x+18,y+148,0xFFB9C7D0);
                g.drawString(font,"Vault access requires you to be standing near the Town Center.",x+18,y+176,0xFFFFD28A);
            }
            case 2 -> {
                g.drawString(font,"BUILDING NETWORK",x+18,y+88,0xFF80C9E0,true);
                drawCount(g,x+18,y+112,"Defense",data.defense(),0xFFE6B44C);
                drawCount(g,x+180,y+112,"Industry",data.industry(),0xFF63B8D8);
                drawCount(g,x+340,y+112,"Living",data.living(),0xFF78C98A);
                drawCount(g,x+18,y+146,"Watchtowers",data.watchtowers()+"/"+data.requiredWatchtowers(),0xFFE6B44C);
                drawCount(g,x+180,y+146,"Defense slots",data.defenseStructures()+"/"+data.defenseCapacity(),0xFFB9C7D0);
                g.drawString(font,"REGISTRATION CHECKS",x+18,y+180,0xFF80C9E0,true);
                g.drawWordWrap(font,Component.literal(data.buildingStatus()),x+18,y+196,470,0xFFE0E8ED);
                g.drawString(font,"ACTIVE CONSTRUCTION",x+18,y+234,0xFF80C9E0,true);
                g.drawWordWrap(font,Component.literal(data.projectStatus()),x+18,y+250,470,0xFFE0E8ED);
            }
            case 3 -> {
                g.drawString(font,"RAID COMMAND",x+18,y+88,0xFF80C9E0,true);
                g.drawString(font,data.raidActive()?"A promotion raid is currently active.":"No promotion raid is active.",x+18,y+112,
                    data.raidActive()?0xFFFFC36A:0xFFB9C7D0);
                g.drawString(font,"NEXT PROMOTION",x+18,y+142,0xFF80C9E0,true);
                g.drawString(font,data.nextTier()+"  •  "+data.promotionCost(),x+18,y+160,0xFFE0E8ED);
                g.drawString(font,"Promotion requirements",x+18,y+188,0xFFB9C7D0);
                g.drawString(font,"Defense "+data.defense()+"  •  Industry "+data.industry()+"  •  Living "+data.living(),x+18,y+204,0xFFE0E8ED);
                g.drawString(font,"Watchtowers "+data.watchtowers()+" / "+data.requiredWatchtowers()+"  •  Expansion space required",x+18,y+220,0xFFE0E8ED);
                g.drawString(font,"Costs are committed once and remain invested if a raid is lost.",x+18,y+234,0xFFFFD28A);
            }
            case 4 -> {
                g.drawString(font,"SETTLEMENT MEMBERS  •  "+data.memberCount()+" / "+data.memberLimit(),x+18,y+84,0xFF80C9E0,true);
                List<SettlementNetworking.MemberInfo> members=data.members();
                int start=memberPage*PAGE_SIZE,end=Math.min(members.size(),start+PAGE_SIZE);
                for(int i=start;i<end;i++){
                    SettlementNetworking.MemberInfo member=members.get(i);
                    int ry=y+130+(i-start)*26;
                    g.drawString(font,member.name(),x+24,ry+2,0xFFFFFFFF);
                    g.drawString(font,member.role(),x+190,ry+2,member.role().equals("OWNER")?0xFFFFD28A:0xFFB9C7D0);
                }
                g.drawString(font,"Owner manages roles. Stewards can invite and manage construction.",x+18,y+286,0xFF9CB0BE);
            }
            default -> {}
        }
    }

    private void drawCount(GuiGraphics g,int x,int y,String label,int value,int color) {
        g.drawString(font,label,x,y,0xFFB9C7D0); g.drawString(font,String.valueOf(value),x,y+13,color,true);
    }
    private void drawCount(GuiGraphics g,int x,int y,String label,String value,int color) {
        g.drawString(font,label,x,y,0xFFB9C7D0); g.drawString(font,value,x,y+13,color,true);
    }
    private void drawBar(GuiGraphics g,int x,int y,int width,int height,int value,int max,int color) {
        g.fill(x,y,x+width,y+height,0xFF39434C);
        float ratio=max<=0?0:Math.max(0,Math.min(1,value/(float)max));
        g.fill(x,y,x+(int)(width*ratio),y+height,color);
    }

    @Override public boolean isPauseScreen(){return false;}
}
