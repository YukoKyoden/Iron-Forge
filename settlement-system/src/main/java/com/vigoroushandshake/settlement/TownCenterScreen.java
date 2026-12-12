package com.vigoroushandshake.settlement;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

    public TownCenterScreen(SettlementNetworking.TownCenterDataS2C data, int initialTab) {
        this(data);
        this.tab=initialTab;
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
        String[] tabs={"Overview","Project","Buildings","Raids","Threat","Members"};
        for(int i=0;i<tabs.length;i++){
            final int selected=i;
            this.addRenderableWidget(Button.builder(Component.literal(tabs[i]),b->{tab=selected;rebuildWidgets();})
                .bounds(x+12+i*82,y+46,78,22).build());
        }
        this.addRenderableWidget(Button.builder(Component.literal("Refresh"),b->refresh())
            .bounds(x+PANEL_W-112,y+12,62,20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose())
            .bounds(x+PANEL_W-44,y+12,32,20).build());

        if(data==null) return;
        switch(tab){
            case 0 -> initOverview(x,y);
            case 1 -> initProject(x,y);
            case 2 -> initBuildings(x,y);
            case 3 -> initRaids(x,y);
            case 4 -> initThreat(x,y);
            case 5 -> initMembers(x,y);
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
        this.addRenderableWidget(Button.builder(Component.literal("Kingdom Progression"),b->{
            Minecraft.getInstance().setScreen(new KingdomProgressionScreen(data));
        }).bounds(x+18,y+250,158,22).build());
        this.addRenderableWidget(Button.builder(Component.literal("Core Inventory"),b->action(0,"",false))
            .bounds(x+184,y+250,140,22).build());
        Button raid=Button.builder(Component.literal(data.raidActive()?"Raid In Progress":"Start Raid"),b->action(15,"",false))
            .bounds(x+332,y+250,170,22).build();
        raid.active=data.canManage()&&!data.raidActive()&&data.coreHealth()>0;
        this.addRenderableWidget(raid);
        this.addRenderableWidget(Button.builder(Component.literal("Contribute Upgrade"),b->action(16,"",false))
            .bounds(x+18,y+280,158,22).build());
        this.addRenderableWidget(Button.builder(Component.literal(data.home()?"Home Settlement":"Set as Home"),b->action(5,"",false))
            .bounds(x+184,y+280,140,22).build());
        if(data.canManage()){
            Button repair=Button.builder(Component.literal("Repair Core (+50)"),b->action(7,"",false))
                .bounds(x+332,y+280,170,22).build();
            repair.active=data.coreHealth()<data.maxCoreHealth();
            this.addRenderableWidget(repair);
        }
    }

    private void initProject(int x,int y) {
        this.addRenderableWidget(Button.builder(Component.literal("Citizenship supplies"),b->action(17,"",false))
            .bounds(x+18,y+282,150,22).build());
        this.addRenderableWidget(Button.builder(Component.literal("Contribute Materials"),b->action(16,"",false))
            .bounds(x+344,y+282,158,22).build());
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
        if(data.canManage()){
            Button start=Button.builder(Component.literal("Start raid"),b->action(15,"",false))
                .bounds(x+18,y+246,150,22).build();
            start.active=!data.raidActive()&&data.coreHealth()>0;
            this.addRenderableWidget(start);
        }
        if(data.owner()){
            Button promote=Button.builder(Component.literal(data.promotionPaid()?"Resume promotion":"Promotion raid"),
                b->action(6,"",false)).bounds(x+176,y+246,190,22).build();
            promote.active=data.canUpgrade()&&!data.raidActive();
            this.addRenderableWidget(promote);
            this.addRenderableWidget(Button.builder(Component.literal("Player PvP: "+(data.playerRaids()?"ON":"OFF")),
                b->action(9,"",!data.playerRaids())).bounds(x+18,y+278,180,22).build());
            this.addRenderableWidget(Button.builder(Component.literal("Scheduled PvP: "+(data.scheduledRaids()?"ON":"OFF")),
                b->action(10,"",!data.scheduledRaids())).bounds(x+208,y+278,190,22).build());
        }
        this.addRenderableWidget(Button.builder(Component.literal("Contribute"),b->action(16,"",false))
            .bounds(x+408,y+278,76,22).build());
    }

    private void initThreat(int x,int y) {
        // Read-only difficulty reference; no extra menu or progression currency.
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
            if(data.owner() && !member.role().equals("RECRUIT")){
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
        SettlementGuiStyle.panel(g,x,y,PANEL_W,PANEL_H);
        SettlementGuiStyle.section(g,x+10,y+8,PANEL_W-20,34);
        SettlementGuiStyle.section(g,x+10,y+74,PANEL_W-20,PANEL_H-86);
        if(data!=null && tab==5) renderMemberRowBackgrounds(g,x,y);
        super.render(g,mouseX,mouseY,partialTick);
        // Draw custom copy after widgets so it stays in the crisp foreground GUI layer.
        g.renderItem(new net.minecraft.world.item.ItemStack(SettlementBlocks.SILVER_COIN.get()),x+17,y+11);
        g.drawString(this.font,"Town Center",x+39,y+12,0xFFFFD55F,true);
        g.drawString(this.font,data==null?"Settlement management":data.name()+"  •  "+data.tier(),x+39,y+25,0xFFE0E0E0,true);
        if(data!=null) renderTab(g,x,y);
    }

    private void renderMemberRowBackgrounds(GuiGraphics g,int x,int y) {
        List<SettlementNetworking.MemberInfo> members=data.members();
        int start=memberPage*PAGE_SIZE,end=Math.min(members.size(),start+PAGE_SIZE);
        for(int i=start;i<end;i++){
            int row=i-start, ry=y+130+row*26;
            SettlementGuiStyle.row(g,x+16,ry-4,PANEL_W-32,22);
        }
    }

    private void renderTab(GuiGraphics g,int x,int y) {
        switch(tab){
            case 0 -> {
                g.drawString(font,"KINGDOM COMMAND",x+18,y+84,0xFFFFD55F,true);
                g.drawString(font,"CURRENT WORLD TIER",x+18,y+103,0xFFAAAAAA);
                g.renderItem(tierIcon(currentTier()),x+18,y+111);
                g.drawString(font,data.tier(),x+38,y+115,0xFFFFFFFF,true);
                g.drawString(font,"NEXT UPGRADE",x+180,y+103,0xFFAAAAAA);
                g.drawString(font,data.nextTier().equals("MAX TIER")?"Maximum tier reached":data.nextTier(),x+180,y+116,0xFFFFD55F,true);
                if(data.nextTier().equals("MAX TIER")) {
                    g.drawString(font,"All kingdom tiers completed",x+180,y+130,0xFF55FF55);
                } else {
                    long complete=data.progressionRequirements().stream().filter(line->line.startsWith("✓")).count();
                    g.drawString(font,"Milestones  "+complete+" / "+data.progressionRequirements().size(),x+180,y+130,0xFFE0E0E0);
                }
                g.drawString(font,"Territory  "+data.radius()+" blocks",x+18,y+140,0xFFE0E0E0);
                g.drawString(font,"Members  "+data.memberCount()+" / "+data.memberLimit(),x+18,y+155,0xFFE0E0E0);
                g.drawString(font,"Buildings  "+data.buildingCount()+" / "+data.buildingLimit(),x+180,y+140,0xFFE0E0E0);
                g.drawString(font,"Watchtowers  "+data.watchtowers()+" / "+data.requiredWatchtowers(),x+180,y+155,0xFFE0E0E0);
                g.drawString(font,"TOWN CENTER INTEGRITY",x+18,y+178,0xFFAAAAAA);
                drawBar(g,x+18,y+191,260,8,data.coreHealth(),data.maxCoreHealth(),0xFF55FF55);
                g.drawString(font,data.coreHealth()+" / "+data.maxCoreHealth(),x+284,y+189,0xFFFFFFFF);
                g.drawString(font,"DEFENSE ECONOMY",x+310,y+84,0xFFFFD55F,true);
                g.drawString(font,"Towers  "+data.towerCount()+"  •  "+(data.towerCount()*64)+" planks total",x+310,y+103,0xFFE0E0E0);
                g.renderItem(new ItemStack(Items.OAK_PLANKS),x+310,y+113);
                g.drawString(font,"Core stock  "+data.corePlanks()+" planks",x+330,y+117,0xFFE0E0E0);
                g.drawString(font,"Cost  64 planks per tower",x+310,y+139,0xFFFFD55F);
                g.drawWordWrap(font,Component.literal(data.difficultyDescription()),x+310,y+158,190,0xFFCCCCCC);
                g.drawString(font,"Raid record  "+data.raidWins()+" wins  •  "+data.raidDefenses()+" defenses",x+18,y+207,0xFFAAAAAA);
                if(data.owner()) g.drawString(font,"Rename your kingdom below.",x+18,y+211,0xFFAAAAAA);
            }
            case 1 -> {
                g.drawString(font,"CURRENT KINGDOM PROJECT",x+18,y+88,0xFFFFD55F,true);
                g.drawWordWrap(font,Component.literal("Required materials: "+data.promotionCost()),x+18,y+108,470,0xFFE0E0E0);
                g.drawString(font,"PROJECT CHECKLIST",x+18,y+137,0xFFFFD55F,true);
                g.drawWordWrap(font,Component.literal(data.buildingStatus()),x+18,y+153,470,0xFFE0E0E0);
                g.drawWordWrap(font,Component.literal(SettlementClient.citizenshipStatus()),x+18,y+246,470,0xFFE0E0E0);
                g.drawString(font,"Citizenship supplies use personal iron ingots, not a shared warehouse.",x+18,y+270,0xFFAAAAAA);
            }
            case 2 -> {
                g.drawString(font,"BUILDING NETWORK",x+18,y+88,0xFFFFD55F,true);
                drawCount(g,x+18,y+112,"Defense",data.defense(),0xFFE6B44C);
                drawCount(g,x+180,y+112,"Industry",data.industry(),0xFFAAAAAA);
                drawCount(g,x+340,y+112,"Living",data.living(),0xFF78C98A);
                drawCount(g,x+18,y+146,"Watchtowers",data.watchtowers()+"/"+data.requiredWatchtowers(),0xFFE6B44C);
                drawCount(g,x+180,y+146,"Defense slots",data.defenseStructures()+"/"+data.defenseCapacity(),0xFFAAAAAA);
                g.drawString(font,"KINGDOM ADVANCEMENT REQUIREMENTS",x+18,y+180,0xFFFFD55F,true);
                g.drawWordWrap(font,Component.literal(data.buildingStatus()),x+18,y+196,470,0xFFE0E0E0);
                g.drawString(font,"ACTIVE CONSTRUCTION",x+18,y+270,0xFFFFD55F,true);
                g.drawWordWrap(font,Component.literal(data.projectStatus()),x+18,y+286,470,0xFFE0E0E0);
            }
            case 3 -> {
                g.drawString(font,"Raids and renown",x+18,y+88,0xFFFFD55F,true);
                g.drawString(font,data.raidActive()?"A raid is active.":"Your settlement is at peace.",x+18,y+105,
                    data.raidActive()?0xFFFFAA00:0xFFAAAAAA);
                String raidRequirement=data.nextTier().equals("MAX TIER")?"Repeatable kingdom defenses":data.raidGoal()==0?"Promotion defense required; ordinary raids are optional.":"Preparation raids: "+data.raidProgress()+" / "+data.raidGoal();
                g.drawString(font,raidRequirement,x+18,y+123,0xFFFFFFFF,true);
                drawBar(g,x+18,y+139,300,8,data.raidProgress(),Math.max(1,data.raidGoal()),0xFF55FF55);
                g.drawString(font,"Lifetime victories: "+data.raidWins()+"  •  Renown: "+data.renown(),x+18,y+155,0xFFE0E0E0);
                g.drawString(font,"Prosperity: "+data.prosperity()+"  •  Treasury score: "+data.treasuryValue(),x+18,y+172,0xFFAAAAAA);
                g.drawString(font,"Next: "+data.nextTier()+"  •  "+data.promotionCost(),x+18,y+190,0xFFE0E0E0);
                g.drawString(font,"World threat: "+data.difficultyDescription(),x+18,y+207,0xFFAAAAAA);
                g.drawString(font,"Ordinary raids can be repeated for renown and citizenship.",x+18,y+224,0xFFFFAA00);
                g.drawString(font,"Contribute materials from personal inventory at the Town Center.",x+18,y+236,0xFFAAAAAA);
            }
            case 4 -> {
                SettlementTier tier=currentTier();
                g.drawString(font,"WORLD THREAT  •  "+tier.label.toUpperCase(java.util.Locale.ROOT),x+18,y+84,0xFFFFD55F,true);
                g.drawWordWrap(font,Component.literal(tier.threatDescription),x+18,y+103,470,0xFFE0E0E0);
                g.drawString(font,"Enemy health: "+String.format(java.util.Locale.ROOT,"%.2fx",tier.healthMultiplier()),x+18,y+142,0xFFFFFFFF);
                g.drawString(font,"Equipment: ",x+18,y+160,0xFFAAAAAA);
                g.drawWordWrap(font,Component.literal(tier.equipmentSummary()),x+18,y+175,470,0xFFE0E0E0);
                g.drawString(font,"Elite: "+tier.eliteChanceLabel()+"   Champions: "+tier.championChanceLabel()+"   Invaders: "+tier.invaderChanceLabel(),x+18,y+218,0xFFFFD55F);
                g.drawString(font,"Loot: ",x+18,y+240,0xFFAAAAAA);
                g.drawWordWrap(font,Component.literal(tier.lootSummary()),x+18,y+255,470,0xFFE0E0E0);
                g.drawString(font,"Kingdom unlocks: ",x+18,y+280,0xFFAAAAAA);
                g.drawWordWrap(font,Component.literal(tier.unlockSummary()),x+18,y+295,470,0xFFE0E0E0);
            }
            case 5 -> {
                g.drawString(font,"SETTLEMENT MEMBERS  •  "+data.memberCount()+" / "+data.memberLimit(),x+18,y+84,0xFFFFD55F,true);
                List<SettlementNetworking.MemberInfo> members=data.members();
                int start=memberPage*PAGE_SIZE,end=Math.min(members.size(),start+PAGE_SIZE);
                for(int i=start;i<end;i++){
                    SettlementNetworking.MemberInfo member=members.get(i);
                    int ry=y+130+(i-start)*26;
                    g.drawString(font,member.name(),x+24,ry+2,0xFFFFFFFF);
                    g.drawString(font,member.role(),x+190,ry+2,member.role().equals("OWNER")?0xFFFFAA00:0xFFAAAAAA);
                }
                g.drawString(font,"Owner manages roles. Stewards can invite and manage construction.",x+18,y+286,0xFFAAAAAA);
            }
            default -> {}
        }
    }

    private SettlementTier currentTier() {
        if(data==null) return SettlementTier.HAVEN;
        for(SettlementTier tier:SettlementTier.values()) if(tier.label.equalsIgnoreCase(data.tier())) return tier;
        return SettlementTier.HAVEN;
    }

    private ItemStack tierIcon(SettlementTier tier) {
        return switch (tier) {
            case HAVEN -> new ItemStack(net.minecraft.world.level.block.Blocks.CAMPFIRE);
            case FRONTIER -> new ItemStack(Items.OAK_PLANKS);
            case ASCENT -> new ItemStack(Items.IRON_SWORD);
            case STRONGHOLD -> new ItemStack(Items.SHIELD);
            case SUMMIT -> new ItemStack(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK);
            case PINNACLE -> new ItemStack(net.minecraft.world.level.block.Blocks.NETHERITE_BLOCK);
        };
    }

    private void drawCount(GuiGraphics g,int x,int y,String label,int value,int color) {
        g.drawString(font,label,x,y,0xFFAAAAAA); g.drawString(font,String.valueOf(value),x,y+13,color,true);
    }
    private void drawCount(GuiGraphics g,int x,int y,String label,String value,int color) {
        g.drawString(font,label,x,y,0xFFAAAAAA); g.drawString(font,value,x,y+13,color,true);
    }
    private void drawBar(GuiGraphics g,int x,int y,int width,int height,int value,int max,int color) {
        g.fill(x,y,x+width,y+height,0xFF555555);
        float ratio=max<=0?0:Math.max(0,Math.min(1,value/(float)max));
        g.fill(x,y,x+(int)(width*ratio),y+height,color);
    }

    @Override public boolean isPauseScreen(){return false;}
}
