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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import net.neoforged.neoforge.client.event.ScreenEvent;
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
    private static final KeyMapping CONFIRM_PREVIEW = new KeyMapping(
        "key.settlement_system.confirm_blueprint_preview", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_ENTER, "key.categories.settlement_system");

    private static List<SettlementNetworking.BlueprintSummary> blueprintSummaries = List.of();
    private static SettlementNetworking.BlueprintDataS2C activeBlueprint;
    private static SettlementNetworking.TownCenterDataS2C townCenterData;
    private static SettlementNetworking.RaidHudS2C raidHud;
    private static List<SettlementNetworking.KingdomInfo> kingdomMap = List.of();
    private static SettlementNetworking.BallistaDataS2C activeBallista;
    private static int ballistaRangeTicks;
    private static SettlementNetworking.BuildingNeedsS2C buildingNeeds;
    private static int buildingNeedsTicks;
    public static void receive(SettlementNetworking.BuildingNeedsS2C payload) {
        buildingNeeds=payload;buildingNeedsTicks=600;
    }
    private static String noticeTitle = "";
    private static String noticeMessage = "";
    private static int noticeTone;
    private static int noticeTicks;
    private static List<GhostBlock> rotatedBlocks = List.of();
    private static int rotation;
    private static BlockPos anchor;
    private static boolean validPlacement;
    private static boolean anchorLocked;
    private static int vaultTab;
    private static String localStatus = "Aim at a block face to position the structure.";

    private static SettlementNetworking.GearStatusS2C gearStatus;
    public static void receive(SettlementNetworking.GearStatusS2C data) { gearStatus=data; }
    public static String citizenshipStatus() { return gearStatus==null?"":gearStatus.status(); }
    private static void gearTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if(gearStatus==null||!gearStatus.enabled()) return;
        int required=KingdomGear.required(event.getItemStack());
        if(required==0) return;
        boolean met=gearStatus.tier()>=required;
        event.getToolTip().add(Component.literal("Requires: "+KingdomGear.label(required)).withStyle(met?net.minecraft.ChatFormatting.GREEN:net.minecraft.ChatFormatting.RED));
        if(!met&&gearStatus.recruit()) event.getToolTip().add(Component.literal("Citizenship required").withStyle(net.minecraft.ChatFormatting.GRAY));
        int xpTier=KingdomGear.xpTier(event.getItemStack());
        if(xpTier>=2&&xpTier<6&&event.getItemStack().is(net.minecraft.world.item.Items.ENCHANTED_BOOK))
            event.getToolTip().add(Component.literal("Apply at XP level "+gearStatus.xp(xpTier)).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
    private SettlementClient() {}

    public static void init(net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener(SettlementClient::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(SettlementClient::gearTooltip);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onInteraction);
        NeoForge.EVENT_BUS.addListener(SettlementClient::renderWorld);
        NeoForge.EVENT_BUS.addListener(SettlementClient::renderHud);
        NeoForge.EVENT_BUS.addListener(SettlementClient::renderCoreVaultOverlay);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onCoreVaultMouseClick);
        NeoForge.EVENT_BUS.addListener(SettlementClient::onLogout);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_WORKSHOP);
        event.register(OPEN_MANAGEMENT);
        event.register(ROTATE_PREVIEW);
        event.register(CANCEL_PREVIEW);
        event.register(CONFIRM_PREVIEW);
    }

    public static void receive(SettlementNetworking.BlueprintListS2C payload) {
        blueprintSummaries = payload.blueprints();
        if (Minecraft.getInstance().screen instanceof BlueprintWorkshopScreen screen) screen.refreshList();
    }

    public static void receive(SettlementNetworking.BlueprintDataS2C payload) {
        activeBlueprint = payload;
        rotation = 0;
        rebuildRotatedBlocks();
        anchorLocked = false;
        anchor = null;
        localStatus = "Aim at a block face, then right-click to lock the preview.";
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
        } else if (minecraft.screen instanceof KingdomProgressionScreen screen) {
            screen.setData(payload);
        } else if (payload.openScreen() && !isTownCenterVaultScreen(minecraft.screen)) {
            minecraft.setScreen(new TownCenterScreen(payload));
        }
    }

    public static void receive(SettlementNetworking.RaidHudS2C payload) {
        raidHud = payload.active() ? payload : null;
    }

    public static void receive(SettlementNetworking.KingdomMapDataS2C payload) {
        kingdomMap = List.copyOf(payload.settlements());
    }

    public static void renderKingdomMapOverlay(GuiGraphics graphics, double cameraX, double cameraZ,
                                                double scale, int width, int height,
                                                ResourceLocation viewedDimension) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || viewedDimension == null || scale <= 0.0D || kingdomMap.isEmpty()) return;
        for (SettlementNetworking.KingdomInfo settlement : kingdomMap) {
            if (!settlement.dimension().equals(viewedDimension.toString())) continue;
            double centerX = width / 2.0D + (settlement.centerX() + 0.5D - cameraX) * scale;
            double centerY = height / 2.0D + (settlement.centerZ() + 0.5D - cameraZ) * scale;
            double radius = settlement.radius() * scale;
            if (centerX + radius < 0 || centerX - radius > width || centerY + radius < 0 || centerY - radius > height) continue;
            int color = kingdomColor(settlement.tier());
            int borderColor = 0x99000000 | (color & 0x00FFFFFF);
            int segments = Math.max(48, Math.min(128, (int)(radius * 0.75D)));
            for (int i = 0; i < segments; i++) {
                double angle = Math.PI * 2.0D * i / segments;
                int px = (int)Math.round(centerX + Math.cos(angle) * radius);
                int py = (int)Math.round(centerY + Math.sin(angle) * radius);
                if (px >= 34 && px < width - 34 && py >= 34 && py < height - 34) {
                    graphics.fill(px - 1, py - 1, px + 1, py + 1, borderColor);
                }
            }
            int markerX = (int)Math.round(centerX), markerY = (int)Math.round(centerY);
            if (markerX >= 34 && markerX < width - 34 && markerY >= 34 && markerY < height - 34) {
                graphics.fill(markerX - 4, markerY - 4, markerX + 4, markerY + 4, 0xFF101010);
                graphics.fill(markerX - 3, markerY - 3, markerX + 3, markerY + 3, 0xFF000000 | color);
                graphics.drawString(minecraft.font, settlement.name(), markerX + 6, markerY - 5, 0xFFFFFFFF, true);
                if (scale >= 0.12D) {
                    graphics.drawString(minecraft.font, settlement.tier() + " · " + settlement.prosperity()
                        + " · " + settlement.renown(), markerX + 6, markerY + 6, 0xFFE0E0E0, true);
                }
            }
        }
    }

    private static int kingdomColor(String tier) {
        return switch (tier) {
            case "Frontier" -> 0xFF55AAFF;
            case "Ascent" -> 0xFF55DDAA;
            case "Stronghold" -> 0xFFFFAA00;
            case "Summit" -> 0xFFFF5555;
            case "Pinnacle" -> 0xFFAA55FF;
            default -> 0xFF55AA55;
        };
    }

    public static void receive(SettlementNetworking.NoticeS2C payload) {
        noticeTitle = payload.title();
        noticeMessage = payload.message();
        noticeTone = Math.max(0, Math.min(3, payload.tone()));
        noticeTicks = 100;
    }

    public static void receive(SettlementNetworking.BallistaDataS2C payload) {
        activeBallista = payload;
        ballistaRangeTicks = 1200;
        Minecraft.getInstance().setScreen(new BallistaUpgradeScreen(payload));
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
        if (minecraft.screen != null && !(minecraft.screen instanceof TownCenterScreen)
            && !isTownCenterVaultScreen(minecraft.screen)) return;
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
        if(buildingNeedsTicks>0)buildingNeedsTicks--;else buildingNeeds=null;
        if (ballistaRangeTicks > 0) {
            if (minecraft.screen == null) ballistaRangeTicks--;
        } else activeBallista = null;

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
        while (CONFIRM_PREVIEW.consumeClick()) {
            if (activeBlueprint != null && anchorLocked) confirmPreview();
        }
    }

    private static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (activeBlueprint == null || Minecraft.getInstance().screen != null) return;
        if (event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            if (anchorLocked) {
                anchorLocked = false;
                localStatus = "Preview unlocked. Aim again and right-click to reposition it.";
            }
            return;
        }
        if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(true);
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
                if (anchorLocked) confirmPreview();
                else lockPreview();
            }
        }
    }

    private static void lockPreview() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || activeBlueprint == null) return;
        updateAnchorAndValidity();
        if (anchor == null) {
            localStatus = "Aim at a block face before locking the preview.";
            minecraft.player.displayClientMessage(Component.literal(localStatus), true);
            return;
        }
        if (!validPlacement) {
            localStatus = "That position is blocked or outside loaded terrain.";
            minecraft.player.displayClientMessage(Component.literal(localStatus), true);
            return;
        }
        anchorLocked = true;
        localStatus = "Preview locked in place. Inspect it, then right-click again or press Enter to confirm.";
    }

    private static void confirmPreview() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || activeBlueprint == null) return;
        if (!anchorLocked || anchor == null) {
            localStatus = "Lock the preview in place before confirming.";
            return;
        }
        updateAnchorAndValidity();
        if (!validPlacement) {
            localStatus = "The locked preview is now obstructed. Left-click to reposition it.";
            minecraft.player.displayClientMessage(Component.literal(localStatus), true);
            return;
        }
        if (!minecraft.player.getMainHandItem().is(SettlementBlocks.BUILDERS_WAND.get())
            && !minecraft.player.getOffhandItem().is(SettlementBlocks.BUILDERS_WAND.get())) {
            localStatus = "Hold the Builder's Wand to confirm construction.";
            minecraft.player.displayClientMessage(Component.literal(localStatus), true);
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
        validPlacement = false;
        if (level == null || activeBlueprint == null) {
            anchor = null;
            return;
        }
        if (!anchorLocked) {
            anchor = null;
            if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            BlockPos hitPos = hit.getBlockPos();
            BlockState hitState = level.getBlockState(hitPos);
            anchor = hitState.canBeReplaced() ? hitPos.immutable() : hitPos.relative(hit.getDirection());
        }
        if (anchor == null) return;
        validPlacement = !rotatedBlocks.isEmpty();
        for (GhostBlock ghost : rotatedBlocks) {
            BlockPos pos = anchor.offset(ghost.x(), ghost.y(), ghost.z());
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) { validPlacement = false; break; }
            BlockState existing = level.getBlockState(pos);
            if (!existing.equals(ghost.state()) && !existing.canBeReplaced()) { validPlacement = false; break; }
        }
    }

    private static void renderTowerPreview(RenderLevelStageEvent event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.screen!=null||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var held=mc.player.getMainHandItem();
        boolean ballista=held.is(SettlementBlocks.BALLISTA_ITEM.get());
        if(!ballista&&!held.is(SettlementBlocks.WATCHTOWER_ITEM.get()))return;
        BlockPos origin=mc.level.getBlockState(hit.getBlockPos()).canBeReplaced()?hit.getBlockPos():hit.getBlockPos().relative(hit.getDirection());
        var layout=TowerScaffold.layout(origin,ballista);
        boolean valid=mc.level.hasChunkAt(origin)&&mc.level.getBlockState(origin).canBeReplaced();
        for(var entry:layout.entrySet()){
            BlockPos p=entry.getKey();
            if(!mc.level.isInWorldBounds(p)||!mc.level.hasChunkAt(p)||(!mc.level.getBlockState(p).canBeReplaced()&&!TowerScaffold.matches(mc.level.getBlockState(p),entry.getValue()))){valid=false;break;}
        }
        PoseStack pose=event.getPoseStack();Vec3 camera=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();pose.pushPose();pose.translate(-camera.x,-camera.y,-camera.z);
        var lines=buffers.getBuffer(RenderType.lines());
        for(BlockPos p:layout.keySet())LevelRenderer.renderLineBox(pose,lines,new AABB(p).deflate(0.02D),valid?0.25F:1F,valid?0.95F:0.2F,0.3F,0.7F);
        LevelRenderer.renderLineBox(pose,lines,new AABB(origin.offset(-1,0,-1),origin.offset(2,6,2)),valid?0.25F:1F,valid?0.95F:0.2F,0.3F,1F);
        buffers.endBatch(RenderType.lines());pose.popPose();
    }

    private static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (activeBallista != null && ballistaRangeTicks > 0) renderBallistaRange(event);
        if (activeBlueprint == null) { renderTowerPreview(event); return; }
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

    private static void renderBallistaRange(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || activeBallista == null) return;
        BlockPos base = new BlockPos(activeBallista.x(), activeBallista.y(), activeBallista.z());
        if (!minecraft.level.hasChunkAt(base)
            || minecraft.player.distanceToSqr(base.getX() + 0.5D, base.getY() + 0.5D, base.getZ() + 0.5D) > 64.0D * 64.0D) return;

        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        double centerX = base.getX() + 0.5D;
        double centerZ = base.getZ() + 0.5D;
        double y = base.getY() + 0.08D;
        double radius = activeBallista.range();
        int segments = 96;
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2.0D * i / segments;
            double b = Math.PI * 2.0D * (i + 1) / segments;
            lines.addVertex(pose.last().pose(), (float)(centerX + Math.cos(a) * radius), (float)y,
                (float)(centerZ + Math.sin(a) * radius))
                .setColor(0.20F, 0.82F, 1.0F, 0.95F)
                .setNormal(pose.last(), 0.0F, 1.0F, 0.0F);
            lines.addVertex(pose.last().pose(), (float)(centerX + Math.cos(b) * radius), (float)y,
                (float)(centerZ + Math.sin(b) * radius))
                .setColor(0.20F, 0.82F, 1.0F, 0.95F)
                .setNormal(pose.last(), 0.0F, 1.0F, 0.0F);
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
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
            SettlementGuiStyle.hud(graphics,x-4,y-4,width+4,height+4,validPlacement?0xFF55FF55:0xFFFF5555);
            graphics.drawString(minecraft.font,"BLUEPRINT  /  "+activeBlueprint.name(),x,y,0xFFFFFFFF,true);
            graphics.drawString(minecraft.font,activeBlueprint.sizeX()+" × "+activeBlueprint.sizeY()+" × "+activeBlueprint.sizeZ()
                +"   •   "+rotatedBlocks.size()+" blocks",x,y+14,0xFFAAAAAA,true);
            String status=anchor==null?"Aim at a block face":(validPlacement
                ?(anchorLocked?"Preview locked — ready to confirm":"Preview follows your crosshair")
                :"Blocked / invalid location");
            graphics.drawString(minecraft.font,status,x,y+29,validPlacement?0xFF55FF55:0xFFFF5555,true);
            graphics.drawString(minecraft.font,"Rotation: "+(rotation*90)+"°   •   "+(missing==0?"Personal materials ready":missing+" materials short"),
                x,y+44,missing==0?0xFF55FF55:0xFFFFC36A,true);
            graphics.drawString(minecraft.font,anchorLocked
                ?"Enter / Right-click Confirm   •   Left-click Unlock"
                :"Right-click Lock Preview   •   Left-click does nothing",x,y+62,0xFFE0E0E0,true);
            graphics.drawString(minecraft.font,"R Rotate   •   X Cancel   •   B Library",x,y+78,0xFFAAAAAA,true);
            graphics.drawString(minecraft.font,localStatus,x,y+92,0xFFAAAAAA,true);
        }
        if (activeBallista != null && ballistaRangeTicks > 0 && minecraft.screen == null) {
            int x = 8, y = activeBlueprint == null ? 8 : 122;
            SettlementGuiStyle.hud(graphics,x-4,y-4,228,34,0xFFFFAA00);
            graphics.drawString(minecraft.font, "Ballista range  •  cyan radius", x, y, 0xFFFFD55F, true);
            graphics.drawString(minecraft.font, "Level " + activeBallista.level() + "  •  " + activeBallista.range()
                + " blocks  •  " + activeBallista.damage() + " damage", x, y + 14, 0xFFFFFFFF, true);
        }
        if (raidHud != null) {
            int width=286,x=(screenWidth-width)/2,y=36;
            SettlementGuiStyle.hud(graphics,x,y,width,62,0xFFFF5555);
            graphics.drawCenteredString(minecraft.font,raidHud.settlement()+"  •  RAID",screenWidth/2,y+8,0xFFFFAA00);
            String phase=raidHud.seconds()>0?raidHud.phase()+": "+raidHud.seconds()+"s":"Wave "+raidHud.wave()+"/"+raidHud.totalWaves();
            graphics.drawCenteredString(minecraft.font,phase+"  •  "+raidHud.enemies()+" raiders",screenWidth/2,y+22,0xFFFFFFFF);
            int barX=x+12,barY=y+42,barW=width-24;
            graphics.fill(barX,barY,barX+barW,barY+7,0xFF555555);
            float ratio=raidHud.maxCoreHealth()<=0?0:Math.max(0,Math.min(1,raidHud.coreHealth()/(float)raidHud.maxCoreHealth()));
            graphics.fill(barX,barY,barX+(int)(barW*ratio),barY+7,ratio>0.5F?0xFF55FF55:ratio>0.25F?0xFFFFAA00:0xFFFF5555);
            graphics.drawString(minecraft.font,"Town Center "+raidHud.coreHealth()+"/"+raidHud.maxCoreHealth(),barX,barY+10,0xFFE0E0E0,true);
        }
        if(buildingNeeds!=null&&buildingNeedsTicks>0&&minecraft.screen==null&&!minecraft.options.hideGui){
            int w=Math.min(166,screenWidth/2-12),h=42+buildingNeeds.needs().size()*22;
            int x=screenWidth-w-8,y= Math.max(noticeTicks>0?68:8, (minecraft.getWindow().getGuiScaledHeight()-h)/2);
            if(raidHud!=null)y=Math.max(y,106);
            if(w>=100&&y+h<minecraft.getWindow().getGuiScaledHeight()-30){
                SettlementGuiStyle.hud(graphics,x,y,w,h,buildingNeeds.complete()?0xFF80CF80:0xFFEBCB79);
                graphics.drawString(minecraft.font,minecraft.font.plainSubstrByWidth(buildingNeeds.building().equals("living")?"HOUSE":buildingNeeds.building().toUpperCase(java.util.Locale.ROOT),w-16),x+8,y+10,0xFFFFD55F);
                graphics.drawString(minecraft.font,buildingNeeds.complete()?"Operational":"Building requirements",x+8,y+22,0xFFCCCCCC);
                int rowY=y+34;
                for(var need:buildingNeeds.needs()){
                    var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(need.itemId()));
                    graphics.renderItem(new net.minecraft.world.item.ItemStack(item),x+8,rowY);
                    graphics.drawString(minecraft.font,minecraft.font.plainSubstrByWidth(need.label(),w-34),x+29,rowY,0xFFFFFFFF);
                    graphics.drawString(minecraft.font,need.placed()+" / "+need.required(),x+29,rowY+10,need.placed()>=need.required()?0xFF80CF80:0xFFFF9988);
                    rowY+=22;
                }
                graphics.fill(x+6,y+h-5,x+w-6,y+h-3,0xFF555555);
                graphics.fill(x+6,y+h-5,x+6+(w-12)*buildingNeedsTicks/600,y+h-3,0xFFEBCB79);
            }
        }
        if (noticeTicks>0) {
            int width=Math.min(300,screenWidth-24),x=screenWidth-width-12,y=8;
            int accent=noticeTone==1?0xFF55FF55:noticeTone==2?0xFFFFAA00:noticeTone==3?0xFFFF5555:0xFFAAAAAA;
            SettlementGuiStyle.hud(graphics,x,y,width,54,accent);
            graphics.fill(x,y,x+3,y+54,accent);
            graphics.drawString(minecraft.font,noticeTitle,x+12,y+9,0xFFFFFFFF,true);
            graphics.drawWordWrap(minecraft.font,Component.literal(noticeMessage),x+12,y+23,width-20,0xFFD5E0E7);
        }
    }

    private static void clearPreview() {
        activeBlueprint=null; rotatedBlocks=List.of(); anchor=null; validPlacement=false; anchorLocked=false; rotation=0;
    }

    private static boolean isTownCenterVaultScreen(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> chest && ("Town Center Vault".equalsIgnoreCase(chest.getTitle().getString()) || "Town Center Inventory".equalsIgnoreCase(chest.getTitle().getString()));
    }

    public static void openManagementFromVault() {
        Minecraft minecraft = Minecraft.getInstance();
        if (townCenterData != null) minecraft.setScreen(new TownCenterScreen(townCenterData));
        else if (minecraft.player != null) {
            BlockPos pos = minecraft.player.blockPosition();
            PacketDistributor.sendToServer(new SettlementNetworking.RequestTownCenterC2S(pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    private static void sendVaultAction(int action) {
        if (townCenterData == null) return;
        PacketDistributor.sendToServer(new SettlementNetworking.TownCenterActionC2S(action,
            townCenterData.coreX(), townCenterData.coreY(), townCenterData.coreZ(), "", false));
    }

    private static void renderCoreVaultOverlay(ScreenEvent.Render.Post event) {
        if (!isTownCenterVaultScreen(event.getScreen())) return;
        Minecraft mc = Minecraft.getInstance();
        var d = townCenterData;
        if (d == null) return;
        GuiGraphics g = event.getGuiGraphics();
        int x = (mc.getWindow().getGuiScaledWidth()-176)/2-132;
        int y = (mc.getWindow().getGuiScaledHeight()-222)/2;
        if (x < 0) return;
        SettlementGuiStyle.panel(g,x,y,124,222);
        g.drawString(mc.font,"Kingdom: "+d.tier(),x+8,y+12,0xFFFFFFFF);
        g.drawString(mc.font,"Core: "+d.coreHealth()+"/"+d.maxCoreHealth(),x+8,y+25,0xFFCCCCCC);
        g.fill(x+8,y+36,x+116,y+39,0xFF171714);
        g.fill(x+8,y+36,x+8+(int)(108*Math.max(0,Math.min(1,d.coreHealth()/(float)Math.max(1,d.maxCoreHealth())))),y+39,0xFF78C98A);
        drawVaultButton(g,mc,x+6,y+43,112,22,d.raidActive()?"Raid active":d.owner()&&d.canUpgrade()?"Promote":"Start raid "+(d.raidProgress()+1),false,event.getMouseX(),event.getMouseY());
        g.drawString(mc.font,"Raids: "+d.raidProgress()+"/"+d.raidGoal(),x+8,y+67,0xFFCCCCCC);
        g.drawString(mc.font,"Next: "+d.nextTier(),x+8,y+77,0xFFFFD55F);
        int index=0;
        for(String part:d.promotionCost().split(", ")) {
            if(index>=5) break;
            String[] tokens=part.trim().split(" ",2);
            if(tokens.length!=2 || !tokens[0].matches("[0-9]+")) continue;
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:"+tokens[1].replace(' ','_')));
            int ix=x+10+(index%3)*36, iy=y+88+(index/3)*22;
            g.renderItem(new net.minecraft.world.item.ItemStack(item),ix,iy);
            g.drawString(mc.font,tokens[0],ix+14,iy+8,0xFFFFFFFF,true);
            if(event.getMouseX()>=ix&&event.getMouseX()<ix+32&&event.getMouseY()>=iy&&event.getMouseY()<iy+20)
                g.renderTooltip(mc.font,Component.literal(tokens[0]+" "+tokens[1]),event.getMouseX(),event.getMouseY());
            index++;
        }
        drawVaultButton(g,mc,x+6,y+133,112,20,"Requirements",false,event.getMouseX(),event.getMouseY());
        drawVaultButton(g,mc,x+6,y+157,112,20,"Deposit materials",false,event.getMouseX(),event.getMouseY());
        g.drawString(mc.font,"Planks: "+d.corePlanks(),x+8,y+183,0xFFCCCCCC);
        drawVaultButton(g,mc,x+6,y+196,112,20,"Invite players",false,event.getMouseX(),event.getMouseY());
    }

    private static void drawVaultPanel(GuiGraphics g, int x, int y, int w, int h, int fill) {
        SettlementGuiStyle.panel(g, x, y, w, h);
    }

    private static void drawVaultText(GuiGraphics g, Minecraft minecraft, int x, int y, int panelW, String text, int color) {
        g.drawString(minecraft.font, minecraft.font.plainSubstrByWidth(text, panelW - 16), x + 8, y, color);
    }

    private static void drawVaultButton(GuiGraphics g, Minecraft minecraft, int x, int y, int w, int h,
                                        String label, boolean selected, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int fill = selected ? 0xFF4C4C4C : hovered ? 0xFF555555 : 0xFF373737;
        g.fill(x, y, x + w, y + h, 0xFF101010);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFB0B0B0);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF141414);
        g.drawCenteredString(minecraft.font, minecraft.font.plainSubstrByWidth(label, w - 8), x + w / 2, y + 6,
            selected ? 0xFFFFD55F : 0xFFE0E0E0);
    }

    private static void onCoreVaultMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton()!=GLFW.GLFW_MOUSE_BUTTON_1 || !isTownCenterVaultScreen(event.getScreen()) || townCenterData==null) return;
        Minecraft mc=Minecraft.getInstance();
        int x=(mc.getWindow().getGuiScaledWidth()-176)/2-132;
        int y=(mc.getWindow().getGuiScaledHeight()-222)/2;
        double mx=event.getMouseX()-x, my=event.getMouseY()-y;
        if(x<0 || mx<6 || mx>=118 || my<0 || my>=222) return;
        event.setCanceled(true);
        var d=townCenterData;
        if(my>=43 && my<65 && d.canManage() && !d.raidActive()) sendVaultAction(d.owner()&&d.canUpgrade()?6:15);
        else if(my>=133 && my<153) { mc.player.closeContainer(); mc.setScreen(new KingdomProgressionScreen(d)); }
        else if(my>=157 && my<177) sendVaultAction(16);
        else if(my>=196 && my<216) { mc.player.closeContainer(); mc.setScreen(new InvitePlayersScreen(d)); }
    }

    private static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        gearStatus=null; buildingNeeds=null; buildingNeedsTicks=0;
        clearPreview(); blueprintSummaries=List.of(); townCenterData=null; raidHud=null; activeBallista=null;
        ballistaRangeTicks=0; noticeTicks=0; vaultTab=0;
    }

    private record GhostBlock(int x,int y,int z,BlockState state) {}
}
