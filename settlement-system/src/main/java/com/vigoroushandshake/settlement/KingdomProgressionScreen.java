package com.vigoroushandshake.settlement;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

/** Compact, paginated tier browser with independent requirements and effects views. */
public final class KingdomProgressionScreen extends Screen {
    private SettlementNetworking.TownCenterDataS2C data;
    private int selected=-1, page=0;
    private boolean effects;
    public KingdomProgressionScreen(SettlementNetworking.TownCenterDataS2C data){
        super(Component.literal("Kingdom progression"));this.data=data;
    }
    public void setData(SettlementNetworking.TownCenterDataS2C value){data=value;rebuildWidgets();}
    private int w(){return Math.min(420,width-12);}
    private int h(){return Math.min(246,height-12);}
    private int x(){return (width-w())/2;}
    private int y(){return (height-h())/2;}
    private int side(){return Math.min(100,w()/3);}
    private int rows(){return Math.max(1,(h()-106)/17);}
    private SettlementTier current(){
        if(data!=null)for(var t:SettlementTier.values())if(t.label.equalsIgnoreCase(data.tier()))return t;
        return SettlementTier.HAVEN;
    }
    private SettlementTier tier(){return SettlementTier.values()[Math.max(0,Math.min(5,selected))];}
    private boolean next(){return current().ordinal()+1==selected;}
    private ItemStack icon(SettlementTier t){return switch(t){
        case HAVEN->new ItemStack(Blocks.CAMPFIRE);case FRONTIER->new ItemStack(Blocks.OAK_PLANKS);
        case ASCENT->new ItemStack(Items.IRON_SWORD);case STRONGHOLD->new ItemStack(Items.SHIELD);
        case SUMMIT->new ItemStack(Blocks.DIAMOND_BLOCK);case PINNACLE->new ItemStack(Blocks.NETHERITE_BLOCK);};}
    private List<String> lines(){
        if(next()&&!effects&&data!=null)return data.progressionRequirements();
        var t=tier();
        return List.of("Territory radius: "+t.radius+" blocks","Members: "+t.memberLimit+"  |  Buildings: "+t.buildingLimit,
            "Defense slots: "+t.defenseCapacity,"Raid waves: "+t.raidWaves,"Enemy health: "+String.format(java.util.Locale.ROOT,"%.2fx",t.healthMultiplier()),
            "Elite: "+t.eliteChanceLabel()+"  |  Champions: "+t.championChanceLabel(),"Invaders: "+t.invaderChanceLabel(),
            t.threatDescription,t.equipmentSummary(),t.lootSummary(),t.unlockSummary());
    }
    private int pages(){return Math.max(1,(lines().size()+rows()-1)/rows());}
    @Override protected void init(){
        if(selected<0)selected=current().next().ordinal();
        int x=x(),y=y(),w=w(),h=h(),s=side();
        page=Math.max(0,Math.min(page,pages()-1));
        int step=Math.min(26,(h-64)/6);
        for(int i=0;i<6;i++){
            final int n=i; var t=SettlementTier.values()[i];
            String prefix=i==current().ordinal()?"* ":i==current().ordinal()+1?"> ":"";
            Button b=Button.builder(Component.literal(prefix+t.label),v->{selected=n;page=0;effects=false;rebuildWidgets();})
                .bounds(x+8,y+36+i*step,s-12,step-3).build();
            b.active=i!=selected;b.setTooltip(Tooltip.create(Component.literal(t.settlementType)));addRenderableWidget(b);
        }
        int rx=x+s+10,rw=w-s-20;
        if(next()){
            addRenderableWidget(Button.builder(Component.literal(effects?"Requirements":"Tier effects"),v->{effects=!effects;page=0;rebuildWidgets();})
                .bounds(rx,y+36,rw,20).build());
        }
        Button prev=Button.builder(Component.literal("<"),v->{page--;rebuildWidgets();}).bounds(rx,y+h-28,22,20).build();prev.active=page>0;addRenderableWidget(prev);
        Button after=Button.builder(Component.literal(">"),v->{page++;rebuildWidgets();}).bounds(rx+25,y+h-28,22,20).build();after.active=page+1<pages();addRenderableWidget(after);
        addRenderableWidget(Button.builder(Component.literal("Back"),v->onClose()).bounds(x+8,y+h-28,s-12,20).build());
        if(next()&&data!=null&&data.owner()){
            Button promote=Button.builder(Component.literal("Promote"),v->PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(6,data.coreX(),data.coreY(),data.coreZ(),"",false)))
                .bounds(x+w-78,y+h-28,70,20).build();promote.active=data.canUpgrade()&&!data.raidActive();addRenderableWidget(promote);
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);int x=x(),y=y(),w=w(),h=h(),s=side(),rx=x+s+10,rw=w-s-20;
        SettlementGuiStyle.panel(g,x,y,w,h);
        g.drawString(font,"Kingdom progression",x+10,y+10,0xFFFFD55F);
        g.drawString(font,data==null?"":font.plainSubstrByWidth(data.tier()+"  |  "+data.name(),w-20),x+10,y+22,0xFFCCCCCC);
        SettlementGuiStyle.section(g,rx-4,y+60,rw+8,h-94);
        super.render(g,mx,my,partial);
        if(!next()){g.renderItem(icon(tier()),rx,y+37);g.drawString(font,tier().label+" - "+(selected<=current().ordinal()?"Unlocked":"Locked"),rx+20,y+41,0xFFFFD55F);}
        List<String> list=lines();int start=page*rows();
        for(int i=start;i<Math.min(start+rows(),list.size());i++){
            String line=list.get(i);int yy=y+64+(i-start)*17;
            boolean complete=line.startsWith("✓"), incomplete=line.startsWith("✗");
            SettlementGuiStyle.row(g,rx,yy,rw,15);
            g.drawString(font,font.plainSubstrByWidth(line,rw-8),rx+4,yy+4,complete?0xFF86DB91:incomplete?0xFFFF9A83:0xFFE0E0E0);
            if(mx>=rx&&mx<rx+rw&&my>=yy&&my<yy+15&&font.width(line)>rw-8)g.renderTooltip(font,Component.literal(line),mx,my);
        }
        g.drawString(font,(page+1)+"/"+pages(),rx+51,y+h-22,0xFFCCCCCC);
    }
    @Override public void onClose(){super.onClose();if(data!=null)PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(0,data.coreX(),data.coreY(),data.coreZ(),"",false));}
    @Override public boolean isPauseScreen(){return false;}
}
