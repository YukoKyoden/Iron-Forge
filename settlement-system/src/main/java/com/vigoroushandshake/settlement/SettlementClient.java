package com.vigoroushandshake.settlement;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class SettlementClient {
    private static final KeyMapping OPEN_WORKSHOP = new KeyMapping(
        "key.settlement_system.open_blueprints", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.settlement_system");
    private static final KeyMapping OPEN_MANAGEMENT = new KeyMapping(
        "key.settlement_system.open_management", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "key.categories.settlement_system");
    private static final KeyMapping ROTATE_PREVIEW = new KeyMapping(
        "key.settlement_system.rotate_blueprint", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.settlement_system");
    private static final KeyMapping CANCEL_PREVIEW = new KeyMapping(
        "key.settlement_system.cancel_blueprint_preview", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.settlement_system");

    private static List<SettlementNetworking.BlueprintSummary> blueprintSummaries = List.of();
    private static SettlementNetworking.BlueprintDataS2C activeBlueprint;
    private static SettlementNetworking.TownCenterDataS2C townCenterData;
    private static SettlementNetworking.RaidHudS2C raidHud;
    private static String noticeTitle = "";
    private static String noticeMessage = "";
    private static int noticeTone;
    private static int noticeTicks;
    private static List<GhostBlock> rotatedBlocks = List.of();
    private static int rotation;
    private static BlockPos anchor;
    private static boolean validPlacement;
    private static String localStatus = "Aim at a block face to position the structure.";

    private SettlementClient() {}

    public static void init(net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener(SettlementClient::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onInteraction);
        NeoForge.EVENT_BUS.addListener(SettlementClient::renderWorld);
        NeoForge.EVENT_BUS.addListener(SettlementClient::renderHud);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onLogout);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_WORKSHOP);
        event.register(OPEN_MANAGEMENT);
        event.register(ROTATE_PREVIEW);
        event.register(CANCEL_PREVIEW);
    }

    public static void receive(SettlementNetworking.BlueprintListS2C payload) {
        blueprintSummaries = payload.blueprints();
        if (Minecraft.getInstance().screen instanceof BlueprintWorkshopScreen screen) screen.refreshList();
    }

    public static void receive(SettlementNetworking.BlueprintDataS2C payload) {
        activeBlueprint = payload;
        rotation = 0;
        rebuildRotatedBlocks();
        localStatus = "Move your crosshair to position the structure.";
        Minecraft.getInstance().setScreen(null);
    }

    public static void receive(SettlementNetworking.ActionResultS2C payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) minecraft.player.displayClientMessage(Component.literal(payload.message()), false);
        if (payload.success() && activeBlueprint != null && payload.message().startsWith("Construction started")) {
            clearPreview();
        }
        if (payload.success() && payload.message().startsWith("You left ")) {
            townCenterData = null;
            minecraft.setScreen(null);
        }
    }

    public static void receive(SettlementNetworking.TownCenterDataS2C payload) {
        townCenterData = payload;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TownCenterScreen screen) {
            screen.setData(payload);
        } else {
            minecraft.setScreen(new TownCenterScreen(payload));
        }
    }

    public static void receive(SettlementNetworking.RaidHudS2C payload) {
        raidHud = payload.active() ? payload : null;
    }

    public static void receive(SettlementNetworking.NoticeS2C payload) {
        noticeTitle = payload.title();
        noticeMessage = payload.message();
        noticeTone = Math.max(0, Math.min(3, payload.tone()));
        noticeTicks = 100;
    }

    public static List<SettlementNetworking.BlueprintSummary> blueprintSummaries() {
        return blueprintSummaries;
    }

    public static SettlementNetworking.TownCenterDataS2C townCenterData() {
        return townCenterData;
    }

    public static void openWorkshop() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        if (minecraft.screen != null && !(minecraft.screen instanceof TownCenterScreen)) return;
        minecraft.setScreen(new BlueprintWorkshopScreen());
        PacketDistributor.sendToServer(new SettlementNetworking.RequestBlueprintListC2S());
    }

    public static void returnToTownCenter() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        BlockPos pos = townCenterData == null ? minecraft.player.blockPosition()
            : new BlockPos(townCenterData.coreX(), townCenterData.coreY(), townCenterData.coreZ());
        minecraft.setScreen(null);
        PacketDistributor.sendToServer(new SettlementNetworking.RequestTownCenterC2S(pos.getX(), pos.getY(), pos.getZ()));
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        if (noticeTicks > 0) noticeTicks--;

        while (OPEN_WORKSHOP.consumeClick()) {
            if (minecraft.screen == null || minecraft.screen instanceof TownCenterScreen) openWorkshop();
        }
        while (OPEN_MANAGEMENT.consumeClick()) {
            if (minecraft.screen == null) {
                BlockPos pos = minecraft.player.blockPosition();
                PacketDistributor.sendToServer(new SettlementNetworking.RequestTownCenterC2S(pos.getX(), pos.getY(), pos.getZ()));
            }
        }
        while (ROTATE_PREVIEW.consumeClick()) {
            if (activeBlueprint != null) {
                rotation = (rotation + 1) % 4;
                rebuildRotatedBlocks();
                localStatus = "Rotated " + (rotation * 90) + " degrees.";
            }
        }
        while (CANCEL_PREVIEW.consumeClick()) {
            if (activeBlueprint != null) {
                clearPreview();
                minecraft.player.displayClientMessage(Component.literal("Blueprint preview cancelled."), true);
            }
        }
    }

    private static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (activeBlueprint == null || Minecraft.getInstance().screen != null) return;
        if (event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(true);
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) placePreview();
        }
    }

    private static void placePreview() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || activeBlueprint == null) return;
        updateAnchorAndValidity();
        if (anchor == null) {
            localStatus = "Aim at a block face before placing.";
            minecraft.player.displayClientMessage(Component.literal(localStatus), true);
            return;
        }
        if (!validPlacement) {
            localStatus = "That position is blocked or outside loaded terrain.";
            minecraft.player.displayClientMessage(Component.literal(localStatus), true);
            return;
        }
        if (!minecraft.player.getMainHandItem().is(SettlementBlocks.BUILDERS_WAND.get())
            && !minecraft.player.getOffhandItem().is(SettlementBlocks.BUILDERS_WAND.get())) {
            minecraft.player.displayClientMessage(Component.literal("Hold the Builder's Wand to confirm placement."), true);
            return;
        }
        PacketDistributor.sendToServer(new SettlementNetworking.PlaceBlueprintC2S(
            activeBlueprint.name(), anchor.getX(), anchor.getY(), anchor.getZ(), rotation));
        localStatus = "Checking materials and placement...";
    }

    private static void rebuildRotatedBlocks() {
        if (activeBlueprint == null) {
            rotatedBlocks = List.of();
            return;
        }
        Rotation turn = Rotation.values()[rotation];
        List<GhostBlock> result = new ArrayList<>(activeBlueprint.blocks().size());
        int sizeX = activeBlueprint.sizeX();
        int sizeZ = activeBlueprint.sizeZ();
        for (SettlementNetworking.PreviewBlock block : activeBlueprint.blocks()) {
            int x = block.x(), z = block.z(), rx, rz;
            switch (turn) {
                case CLOCKWISE_90 -> { rx = sizeZ - 1 - z; rz = x; }
                case CLOCKWISE_180 -> { rx = sizeX - 1 - x; rz = sizeZ - 1 - z; }
                case COUNTERCLOCKWISE_90 -> { rx = z; rz = sizeX - 1 - x; }
                default -> { rx = x; rz = z; }
            }
            BlockState state = SettlementBlueprintData.resolveState(block.blockId(), block.properties(), turn);
            if (!state.isAir()) result.add(new GhostBlock(rx, block.y(), rz, state));
        }
        result.sort(java.util.Comparator.comparingInt(GhostBlock::y).thenComparingInt(GhostBlock::z).thenComparingInt(GhostBlock::x));
        rotatedBlocks = List.copyOf(result);
    }

    private static void updateAnchorAndValidity() {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        anchor = null;
        validPlacement = false;
        if (level == null || activeBlueprint == null || !(minecraft.hitResult instanceof BlockHitResult hit)
            || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos hitPos = hit.getBlockPos();
        BlockState hitState = level.getBlockState(hitPos);
        anchor = hitState.canBeReplaced() ? hitPos.immutable() : hitPos.relative(hit.getDirection());
        validPlacement = !rotatedBlocks.isEmpty();
        for (GhostBlock ghost : rotatedBlocks) {
            BlockPos pos = anchor.offset(ghost.x(), ghost.y(), ghost.z());
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) { validPlacement = false; break; }
            BlockState existing = level.getBlockState(pos);
            if (!existing.equals(ghost.state()) && !existing.canBeReplaced()) { validPlacement = false; break; }
        }
    }

    private static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || activeBlueprint == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        updateAnchorAndValidity();
        if (anchor == null || rotatedBlocks.isEmpty()) return;
        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        BlockRenderDispatcher renderer = minecraft.getBlockRenderer();
        pose.pushPose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (validPlacement) RenderSystem.setShaderColor(0.40F, 0.95F, 0.80F, 0.62F);
        else RenderSystem.setShaderColor(1.0F, 0.28F, 0.24F, 0.60F);
        for (GhostBlock ghost : rotatedBlocks) {
            BlockPos pos = anchor.offset(ghost.x(), ghost.y(), ghost.z());
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            renderer.renderSingleBlock(ghost.state(), pose, buffers, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.translucent());
            pose.popPose();
        }
        buffers.endBatch(RenderType.translucent());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE;
        int maxX=Integer.MIN_VALUE,maxY=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
        for (GhostBlock ghost : rotatedBlocks) {
            int x=anchor.getX()+ghost.x(), y=anchor.getY()+ghost.y(), z=anchor.getZ()+ghost.z();
            minX=Math.min(minX,x); minY=Math.min(minY,y); minZ=Math.min(minZ,z);
            maxX=Math.max(maxX,x); maxY=Math.max(maxY,y); maxZ=Math.max(maxZ,z);
        }
        pose.pushPose();
        pose.translate(-camera.x,-camera.y,-camera.z);
        VertexConsumer lines=buffers.getBuffer(RenderType.lines());
        float red=validPlacement?0.20F:1.0F, green=validPlacement?1.0F:0.18F;
        LevelRenderer.renderLineBox(pose,lines,new AABB(minX,minY,minZ,maxX+1.0D,maxY+1.0D,maxZ+1.0D),
            red,green,0.25F,1.0F);
        buffers.endBatch(RenderType.lines());
        pose.popPose();
        pose.popPose();
        RenderSystem.disableBlend();
    }

    private static void renderHud(RenderGuiEvent.Post event) {
        Minecraft minecraft=Minecraft.getInstance();
        GuiGraphics graphics=event.getGuiGraphics();
        int screenWidth=minecraft.getWindow().getGuiScaledWidth();
        if (activeBlueprint != null) {
            updateAnchorAndValidity();
            int x=8,y=8,width=270;
            int missing=0;
            for (SettlementNetworking.MaterialLine material : activeBlueprint.materials())
                if (material.available()<material.required()) missing++;
            int height=106;
            graphics.fill(x-4,y-4,x+width,y+height,0xD9101820);
            graphics.fill(x-4,y-4,x+width,y-2,validPlacement?0xFF55D6B2:0xFFE35F5F);
            graphics.drawString(minecraft.font,"BLUEPRINT  /  "+activeBlueprint.name(),x,y,0xFFFFFFFF,true);
            graphics.drawString(minecraft.font,activeBlueprint.sizeX()+" × "+activeBlueprint.sizeY()+" × "+activeBlueprint.sizeZ()
                +"   •   "+rotatedBlocks.size()+" blocks",x,y+14,0xFFB9D5E4,true);
            String status=anchor==null?"Aim at a block face":(validPlacement?"Placement looks clear":"Blocked / invalid location");
            graphics.drawString(minecraft.font,status,x,y+29,validPlacement?0xFF65E6A7:0xFFFF7777,true);
            graphics.drawString(minecraft.font,"Rotation: "+(rotation*90)+"°   •   "+(missing==0?"Vault materials ready":missing+" materials short"),
                x,y+44,missing==0?0xFF65E6A7:0xFFFFC36A,true);
            graphics.drawString(minecraft.font,"R Rotate   •   Right-click Build   •   X Cancel",x,y+62,0xFFE0E8ED,true);
            graphics.drawString(minecraft.font,"B Blueprint library",x,y+78,0xFF9CB0BE,true);
            graphics.drawString(minecraft.font,localStatus,x,y+92,0xFF9CB0BE,true);
        }
        if (raidHud != null) {
            int width=286,x=(screenWidth-width)/2,y=36;
            graphics.fill(x,y,x+width,y+62,0xD9161D25);
            graphics.fill(x,y,x+width,y+2,0xFFE2A34B);
            graphics.drawCenteredString(minecraft.font,raidHud.settlement()+"  •  RAID",screenWidth/2,y+8,0xFFFFD79A);
            String phase=raidHud.wave()==0?"Preparation: "+raidHud.seconds()+"s":"Wave "+raidHud.wave()+"/"+raidHud.totalWaves();
            graphics.drawCenteredString(minecraft.font,phase+"  •  "+raidHud.enemies()+" raiders",screenWidth/2,y+22,0xFFFFFFFF);
            int barX=x+12,barY=y+42,barW=width-24;
            graphics.fill(barX,barY,barX+barW,barY+7,0xFF39434C);
            float ratio=raidHud.maxCoreHealth()<=0?0:Math.max(0,Math.min(1,raidHud.coreHealth()/(float)raidHud.maxCoreHealth()));
            graphics.fill(barX,barY,barX+(int)(barW*ratio),barY+7,ratio>0.5F?0xFF58C98A:ratio>0.25F?0xFFE6B44C:0xFFE45B5B);
            graphics.drawString(minecraft.font,"Town Center "+raidHud.coreHealth()+"/"+raidHud.maxCoreHealth(),barX,barY+10,0xFFDCE4E9,true);
        }
        if (noticeTicks>0) {
            int width=Math.min(300,screenWidth-24),x=screenWidth-width-12,y=8;
            int accent=noticeTone==1?0xFF57C98A:noticeTone==2?0xFFE6B44C:noticeTone==3?0xFFE45B5B:0xFF63B8D8;
            graphics.fill(x,y,x+width,y+54,0xE9161D25);
            graphics.fill(x,y,x+3,y+54,accent);
            graphics.drawString(minecraft.font,noticeTitle,x+12,y+9,0xFFFFFFFF,true);
            graphics.drawWordWrap(minecraft.font,Component.literal(noticeMessage),x+12,y+23,width-20,0xFFD5E0E7);
        }
    }

    private static void clearPreview() {
        activeBlueprint=null; rotatedBlocks=List.of(); anchor=null; validPlacement=false; rotation=0;
    }

    private static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        clearPreview(); blueprintSummaries=List.of(); townCenterData=null; raidHud=null; noticeTicks=0;
    }

    private record GhostBlock(int x,int y,int z,BlockState state) {}
}
