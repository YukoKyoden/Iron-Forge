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

    private static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (activeBallista != null && ballistaRangeTicks > 0) renderBallistaRange(event);
        if (activeBlueprint == null) return;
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
            String phase=raidHud.wave()==0?"Preparation: "+raidHud.seconds()+"s":"Wave "+raidHud.wave()+"/"+raidHud.totalWaves();
            graphics.drawCenteredString(minecraft.font,phase+"  •  "+raidHud.enemies()+" raiders",screenWidth/2,y+22,0xFFFFFFFF);
            int barX=x+12,barY=y+42,barW=width-24;
            graphics.fill(barX,barY,barX+barW,barY+7,0xFF555555);
            float ratio=raidHud.maxCoreHealth()<=0?0:Math.max(0,Math.min(1,raidHud.coreHealth()/(float)raidHud.maxCoreHealth()));
            graphics.fill(barX,barY,barX+(int)(barW*ratio),barY+7,ratio>0.5F?0xFF55FF55:ratio>0.25F?0xFFFFAA00:0xFFFF5555);
            graphics.drawString(minecraft.font,"Town Center "+raidHud.coreHealth()+"/"+raidHud.maxCoreHealth(),barX,barY+10,0xFFE0E0E0,true);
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
        return screen instanceof AbstractContainerScreen<?> chest && "Town Center Vault".equalsIgnoreCase(chest.getTitle().getString());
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
        Minecraft minecraft = Minecraft.getInstance();
        SettlementNetworking.TownCenterDataS2C data = townCenterData;
        GuiGraphics g = event.getGuiGraphics();
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();
        int chestX = (screenWidth - 176) / 2;
        int panelW = Math.min(110, Math.max(64, (screenWidth - 192) / 2));
        int panelY = Math.max(3, (screenHeight - 222) / 2);
        int leftX = chestX - panelW - 8;
        int rightX = chestX + 184;
        int panelH = 222;

        drawVaultPanel(g, leftX, panelY, panelW, panelH, 0xFF292929);
        drawVaultPanel(g, rightX, panelY, panelW, panelH, 0xFF292929);
        SettlementGuiStyle.section(g, rightX + 4, panelY + 30, panelW - 8, panelH - 36);
        g.renderItem(new net.minecraft.world.item.ItemStack(SettlementBlocks.CORE.get()), leftX + 6, panelY + 8);
        g.drawString(minecraft.font, minecraft.font.plainSubstrByWidth("Town Center", panelW - 34),
            leftX + 28, panelY + 13, 0xFFFFD55F, true);
        if (data != null) {
            g.drawString(minecraft.font, minecraft.font.plainSubstrByWidth(data.name(), panelW - 16),
                leftX + 8, panelY + 38, 0xFFFFD28A);
            g.drawString(minecraft.font, data.tier(), leftX + 8, panelY + 51, 0xFFAAAAAA);
        }
        String[] fullTabs = {"Overview", "Buildings", "Raids", "Members", "Blueprints"};
        String[] shortTabs = {"Home", "Build", "Raids", "Team", "Plans"};
        for (int i = 0; i < 5; i++) {
            int by = panelY + 72 + i * 27;
            String label = panelW < 92 ? shortTabs[i] : fullTabs[i];
            drawVaultButton(g, minecraft, leftX + 6, by, panelW - 12, 21, label, vaultTab == i, event.getMouseX(), event.getMouseY());
        }
        if (data != null) {
            int healthY = panelY + 204;
            g.fill(leftX + 8, healthY, leftX + panelW - 8, healthY + 6, 0xFF3A4650);
            float health = data.maxCoreHealth() <= 0 ? 0F : Math.max(0F, Math.min(1F, data.coreHealth() / (float)data.maxCoreHealth()));
            g.fill(leftX + 8, healthY, leftX + 8 + (int)((panelW - 16) * health), healthY + 6,
                health > 0.5F ? 0xFF55FF55 : health > 0.25F ? 0xFFFFAA00 : 0xFFFF5555);
        }

        String heading = switch (vaultTab) {
            case 1 -> "BUILDINGS";
            case 2 -> "RAID STATUS";
            case 3 -> "SETTLEMENT TEAM";
            case 4 -> "BLUEPRINTS";
            default -> "OVERVIEW";
        };
        g.drawString(minecraft.font, heading, rightX + 8, panelY + 10, 0xFFFFD55F, true);
        if (data == null) {
            g.drawWordWrap(minecraft.font, Component.literal("Loading settlement details..."),
                rightX + 8, panelY + 34, panelW - 16, 0xFFAAAAAA);
        } else {
            switch (vaultTab) {
                case 1 -> {
                    drawVaultText(g, minecraft, rightX, panelY + 34, panelW, "Defense: " + data.defense(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 49, panelW, "Industry: " + data.industry(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 64, panelW, "Living: " + data.living(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 79, panelW, "Towers: " + data.watchtowers() + "/" + data.requiredWatchtowers(), 0xFFFFAA00);
                    drawVaultText(g, minecraft, rightX, panelY + 101, panelW, data.projectStatus(), 0xFFAAAAAA);
                }
                case 2 -> {
                    drawVaultText(g, minecraft, rightX, panelY + 34, panelW,
                        data.raidActive() ? "Raid active" : "No active raid", data.raidActive() ? 0xFFFFAA00 : 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 54, panelW, "Next: " + data.nextTier(), 0xFFAAAAAA);
                    g.drawWordWrap(minecraft.font, Component.literal(data.promotionCost()),
                        rightX + 8, panelY + 73, panelW - 16, 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 112, panelW,
                        "Player PvP: " + (data.playerRaids() ? "ON" : "OFF"), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 127, panelW,
                        "Scheduled PvP: " + (data.scheduledRaids() ? "ON" : "OFF"), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 143, panelW,
                        "Preparation raids: " + data.raidProgress() + "/" + data.raidGoal(), 0xFFFFAA00);
                    drawVaultText(g, minecraft, rightX, panelY + 157, panelW,
                        "Renown: " + data.renown(), 0xFFE0E0E0);
                }
                case 3 -> {
                    drawVaultText(g, minecraft, rightX, panelY + 34, panelW,
                        data.memberCount() + " / " + data.memberLimit() + " members", 0xFFE0E0E0);
                    int row = 0;
                    for (SettlementNetworking.MemberInfo member : data.members()) {
                        if (row >= 7) break;
                        String name = minecraft.font.plainSubstrByWidth(member.name(), panelW - 16);
                        g.drawString(minecraft.font, name, rightX + 8, panelY + 54 + row * 16, 0xFFAAAAAA);
                        row++;
                    }
                }
                case 4 -> {
                    g.drawWordWrap(minecraft.font, Component.literal("Save a structure with the Builder's Wand, then preview and place it from your blueprint library."),
                        rightX + 8, panelY + 36, panelW - 16, 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 112, panelW, "Blueprints use your personal inventory.", 0xFFFFAA00);
                }
                default -> {
                    drawVaultText(g, minecraft, rightX, panelY + 34, panelW, "Radius: " + data.radius() + " blocks", 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 50, panelW, "Members: " + data.memberCount() + "/" + data.memberLimit(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 66, panelW, "Buildings: " + data.buildingCount() + "/" + data.buildingLimit(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 82, panelW, "Defense: " + data.defenseStructures() + "/" + data.defenseCapacity(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 105, panelW,
                        "Core: " + data.coreHealth() + "/" + data.maxCoreHealth(), 0xFFFFAA00);
                    drawVaultText(g, minecraft, rightX, panelY + 124, panelW,
                        "Wins: " + data.raidWins() + "  •  Defenses: " + data.raidDefenses(), 0xFFAAAAAA);
                    drawVaultText(g, minecraft, rightX, panelY + 141, panelW,
                        "Prosperity: " + data.prosperity(), 0xFFFFAA00);
                    drawVaultText(g, minecraft, rightX, panelY + 156, panelW,
                        "Renown: " + data.renown(), 0xFFE0E0E0);
                }
            }
        }

        String primary = switch (vaultTab) {
            case 1, 4 -> "Open Workshop";
            case 2 -> data != null && data.owner() && data.canUpgrade() && !data.raidActive() ? "Start Promotion"
                : data != null && data.canManage() && data.raidProgress() < data.raidGoal() && !data.raidActive() ? "Start Raid"
                : data != null && data.raidProgress() >= data.raidGoal() ? "Promotion Requirements" : "Raid Details";
            case 3 -> "Manage Team";
            default -> data != null && data.canManage() && data.coreHealth() < data.maxCoreHealth() ? "Repair Core" : "Full Controls";
        };
        drawVaultButton(g, minecraft, rightX + 6, panelY + 168, panelW - 12, 20, primary, false, event.getMouseX(), event.getMouseY());
        drawVaultButton(g, minecraft, rightX + 6, panelY + 193, panelW - 12, 20, "Full Controls", false, event.getMouseX(), event.getMouseY());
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
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_1 || !isTownCenterVaultScreen(event.getScreen())) return;
        Minecraft minecraft = Minecraft.getInstance();
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();
        int chestX = (screenWidth - 176) / 2;
        int panelW = Math.min(110, Math.max(64, (screenWidth - 192) / 2));
        int panelY = Math.max(3, (screenHeight - 222) / 2);
        int leftX = chestX - panelW - 8;
        int rightX = chestX + 184;
        int mouseX = (int)event.getMouseX(), mouseY = (int)event.getMouseY();
        if (mouseX >= leftX + 6 && mouseX < leftX + panelW - 6
            && mouseY >= panelY + 72 && mouseY < panelY + 72 + 5 * 27) {
            vaultTab = Math.max(0, Math.min(4, (mouseY - (panelY + 72)) / 27));
            event.setCanceled(true);
            return;
        }
        if (mouseX >= rightX + 6 && mouseX < rightX + panelW - 6) {
            if (mouseY >= panelY + 168 && mouseY < panelY + 188) {
                switch (vaultTab) {
                    case 1, 4 -> openWorkshop();
                    case 2 -> {
                        if (townCenterData != null && townCenterData.owner() && townCenterData.canUpgrade() && !townCenterData.raidActive()) {
                            sendVaultAction(6);
                        } else if (townCenterData != null && townCenterData.canManage()
                            && townCenterData.raidProgress() < townCenterData.raidGoal() && !townCenterData.raidActive()) {
                            sendVaultAction(15);
                        } else openManagementFromVault();
                    }
                    case 3 -> openManagementFromVault();
                    default -> {
                        if (townCenterData != null && townCenterData.canManage()
                            && townCenterData.coreHealth() < townCenterData.maxCoreHealth()) sendVaultAction(7);
                        else openManagementFromVault();
                    }
                }
                event.setCanceled(true);
                return;
            }
            if (mouseY >= panelY + 193 && mouseY < panelY + 213) {
                openManagementFromVault();
                event.setCanceled(true);
            }
        }
    }

    private static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        gearStatus=null;
        clearPreview(); blueprintSummaries=List.of(); townCenterData=null; raidHud=null; activeBallista=null;
        ballistaRangeTicks=0; noticeTicks=0; vaultTab=0;
    }

    private record GhostBlock(int x,int y,int z,BlockState state) {}
}
