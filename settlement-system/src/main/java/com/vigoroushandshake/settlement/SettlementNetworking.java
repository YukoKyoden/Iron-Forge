package com.vigoroushandshake.settlement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.DistExecutor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SettlementNetworking {
    private static final String NETWORK_VERSION = "2";

    private SettlementNetworking() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SettlementSystem.ID, path);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION);
        registrar.playToServer(RequestBlueprintListC2S.TYPE, RequestBlueprintListC2S.STREAM_CODEC, SettlementNetworking::requestList);
        registrar.playToServer(SaveBlueprintC2S.TYPE, SaveBlueprintC2S.STREAM_CODEC, SettlementNetworking::saveBlueprint);
        registrar.playToServer(DeleteBlueprintC2S.TYPE, DeleteBlueprintC2S.STREAM_CODEC, SettlementNetworking::deleteBlueprint);
        registrar.playToServer(RequestBlueprintDataC2S.TYPE, RequestBlueprintDataC2S.STREAM_CODEC, SettlementNetworking::requestBlueprintData);
        registrar.playToServer(PlaceBlueprintC2S.TYPE, PlaceBlueprintC2S.STREAM_CODEC, SettlementNetworking::placeBlueprint);

        registrar.playToClient(BlueprintListS2C.TYPE, BlueprintListS2C.STREAM_CODEC,
            (payload, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SettlementClient.receive(payload)));
        registrar.playToClient(BlueprintDataS2C.TYPE, BlueprintDataS2C.STREAM_CODEC,
            (payload, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SettlementClient.receive(payload)));
        registrar.playToClient(ActionResultS2C.TYPE, ActionResultS2C.STREAM_CODEC,
            (payload, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SettlementClient.receive(payload)));
    }

    private static SettlementData.Settlement managedSettlement(ServerPlayer player) {
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement current = data.findAt(player.level().dimension().location(), player.blockPosition());
        if (current != null && data.canManage(current, player.getUUID())) return current;
        SettlementData.Settlement owned = data.ownedBy(player.getUUID());
        return owned != null && owned.dimension.equals(player.level().dimension().location())
            && data.canManage(owned, player.getUUID()) ? owned : null;
    }

    private static boolean holdingWand(ServerPlayer player) {
        return player.getMainHandItem().is(SettlementBlocks.BUILDERS_WAND.get())
            || player.getOffhandItem().is(SettlementBlocks.BUILDERS_WAND.get());
    }

    private static void result(ServerPlayer player, boolean success, String message) {
        PacketDistributor.sendToPlayer(player, new ActionResultS2C(success, message));
    }

    private static void sendList(ServerPlayer player, SettlementData.Settlement settlement) {
        List<String> names = SettlementBlueprintData.get(player.server).names(settlement.id);
        PacketDistributor.sendToPlayer(player, new BlueprintListS2C(names));
    }

    private static void requestList(RequestBlueprintListC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = managedSettlement(player);
        if (settlement == null) {
            result(player, false, "Open the Blueprint Workshop inside a settlement you manage.");
            return;
        }
        sendList(player, settlement);
    }

    private static void saveBlueprint(SaveBlueprintC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = managedSettlement(player);
        if (settlement == null || !holdingWand(player)) {
            result(player, false, "Hold the Builder's Wand inside a settlement you manage to save a selection.");
            return;
        }
        BlockPos first = SettlementConstructionData.selection(player, false);
        BlockPos second = SettlementConstructionData.selection(player, true);
        if (first == null || second == null) {
            result(player, false, "Select two opposite corners with the Builder's Wand first.");
            return;
        }
        SettlementBlueprintData.Blueprint blueprint = SettlementBlueprintData.get(player.server)
            .capture(player, settlement, payload.name(), first, second);
        if (blueprint == null) {
            result(player, false, "Couldn't save that selection. Keep it inside your claim, use a name up to 24 characters, and keep the selection within the size limits.");
            return;
        }
        SettlementConstructionData.clearSelection(player);
        result(player, true, "Saved blueprint '" + blueprint.name() + "' (" + blueprint.blocks().size() + " blocks).");
        sendList(player, settlement);
    }

    private static void deleteBlueprint(DeleteBlueprintC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = managedSettlement(player);
        if (settlement == null) {
            result(player, false, "Only settlement owners and stewards can manage blueprints.");
            return;
        }
        boolean removed = SettlementBlueprintData.get(player.server).delete(settlement.id, payload.name());
        result(player, removed, removed ? "Deleted blueprint '" + payload.name() + "'." : "That blueprint wasn't found.");
        sendList(player, settlement);
    }

    private static void requestBlueprintData(RequestBlueprintDataC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = managedSettlement(player);
        if (settlement == null) {
            result(player, false, "Only settlement owners and stewards can place blueprints.");
            return;
        }
        SettlementBlueprintData.Blueprint blueprint = SettlementBlueprintData.get(player.server)
            .get(settlement.id, payload.name());
        if (blueprint == null) {
            result(player, false, "Blueprint '" + payload.name() + "' wasn't found.");
            return;
        }

        Map<String, Integer> required = requirements(blueprint);
        if (required.isEmpty()) {
            result(player, false, "This blueprint contains blocks that don't have placeable items.");
            return;
        }

        SettlementCoreBlockEntity core = null;
        if (player.serverLevel().hasChunkAt(settlement.center)
            && player.serverLevel().getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity found) {
            core = found;
        }
        List<MaterialLine> materials = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            materials.add(new MaterialLine(entry.getKey(), entry.getValue(),
                core == null ? 0 : core.available(entry.getKey())));
        }
        List<PreviewBlock> blocks = blueprint.blocks().stream()
            .map(block -> new PreviewBlock(block.x(), block.y(), block.z(), block.blockId(), block.properties()))
            .toList();
        PacketDistributor.sendToPlayer(player, new BlueprintDataS2C(blueprint.name(),
            blueprint.sizeX(), blueprint.sizeY(), blueprint.sizeZ(), blocks, materials));
    }

    private static Map<String, Integer> requirements(SettlementBlueprintData.Blueprint blueprint) {
        Map<String, Integer> required = new TreeMap<>();
        for (SettlementBlueprintData.BlockEntry entry : blueprint.blocks()) {
            Block block;
            try {
                block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(entry.blockId()));
            } catch (RuntimeException ignored) {
                return Map.of();
            }
            Item item = block.asItem();
            if (block == net.minecraft.world.level.block.Blocks.AIR || item == Items.AIR) return Map.of();
            required.merge(BuiltInRegistries.ITEM.getKey(item).toString(), 1, Integer::sum);
        }
        return required;
    }

    private static void placeBlueprint(PlaceBlueprintC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = managedSettlement(player);
        if (settlement == null || !holdingWand(player)) {
            result(player, false, "Hold the Builder's Wand inside a settlement you manage to place a blueprint.");
            return;
        }
        if (payload.rotation() < 0 || payload.rotation() >= Rotation.values().length) {
            result(player, false, "Invalid blueprint rotation.");
            return;
        }
        SettlementBlueprintData.Blueprint blueprint = SettlementBlueprintData.get(player.server)
            .get(settlement.id, payload.name());
        if (blueprint == null) {
            result(player, false, "Blueprint '" + payload.name() + "' wasn't found.");
            return;
        }
        BlockPos anchor = new BlockPos(payload.x(), payload.y(), payload.z());
        List<SettlementBlueprintConstructionData.Placement> placements =
            SettlementBlueprintConstructionData.planSingle(player.serverLevel(), settlement, blueprint,
                anchor, Rotation.values()[payload.rotation()]);
        if (placements.isEmpty()) {
            result(player, false, "Nothing can be built there: the structure may already be present, blocked, outside your territory, or in an unloaded area.");
            return;
        }
        if (!SettlementBlueprintConstructionData.get(player.server).start(player, settlement, placements)) {
            result(player, false, "Construction couldn't start. Check your Town Center vault, materials, and whether another project is already running.");
            return;
        }
        result(player, true, "Construction started: " + placements.size() + " blocks reserved from the Town Center vault.");
    }

    public record RequestBlueprintListC2S() implements CustomPacketPayload {
        public static final Type<RequestBlueprintListC2S> TYPE = new Type<>(id("request_blueprint_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestBlueprintListC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {}, buf -> new RequestBlueprintListC2S());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SaveBlueprintC2S(String name) implements CustomPacketPayload {
        public static final Type<SaveBlueprintC2S> TYPE = new Type<>(id("save_blueprint"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SaveBlueprintC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> buf.writeUtf(value.name(), 24),
                buf -> new SaveBlueprintC2S(buf.readUtf(24)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record DeleteBlueprintC2S(String name) implements CustomPacketPayload {
        public static final Type<DeleteBlueprintC2S> TYPE = new Type<>(id("delete_blueprint"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DeleteBlueprintC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> buf.writeUtf(value.name(), 24),
                buf -> new DeleteBlueprintC2S(buf.readUtf(24)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record RequestBlueprintDataC2S(String name) implements CustomPacketPayload {
        public static final Type<RequestBlueprintDataC2S> TYPE = new Type<>(id("request_blueprint_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestBlueprintDataC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> buf.writeUtf(value.name(), 24),
                buf -> new RequestBlueprintDataC2S(buf.readUtf(24)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PlaceBlueprintC2S(String name, int x, int y, int z, int rotation) implements CustomPacketPayload {
        public static final Type<PlaceBlueprintC2S> TYPE = new Type<>(id("place_blueprint"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceBlueprintC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {
                buf.writeUtf(value.name(), 24);
                buf.writeInt(value.x()); buf.writeInt(value.y()); buf.writeInt(value.z()); buf.writeVarInt(value.rotation());
            }, buf -> new PlaceBlueprintC2S(buf.readUtf(24), buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record BlueprintListS2C(List<String> names) implements CustomPacketPayload {
        public static final Type<BlueprintListS2C> TYPE = new Type<>(id("blueprint_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintListS2C> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {
                buf.writeVarInt(value.names().size());
                for (String name : value.names()) buf.writeUtf(name, 24);
            }, buf -> {
                int count = Math.max(0, Math.min(24, buf.readVarInt()));
                List<String> names = new ArrayList<>(count);
                for (int i = 0; i < count; i++) names.add(buf.readUtf(24));
                return new BlueprintListS2C(List.copyOf(names));
            });
        public BlueprintListS2C { names = List.copyOf(names); }
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PreviewBlock(int x, int y, int z, String blockId, Map<String, String> properties) {}
    public record MaterialLine(String itemId, int required, int available) {}

    public record BlueprintDataS2C(String name, int sizeX, int sizeY, int sizeZ,
                                   List<PreviewBlock> blocks, List<MaterialLine> materials) implements CustomPacketPayload {
        public static final Type<BlueprintDataS2C> TYPE = new Type<>(id("blueprint_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintDataS2C> STREAM_CODEC =
            StreamCodec.of(BlueprintDataS2C::encode, BlueprintDataS2C::decode);

        public BlueprintDataS2C {
            blocks = List.copyOf(blocks);
            materials = List.copyOf(materials);
        }

        private static void encode(RegistryFriendlyByteBuf buf, BlueprintDataS2C value) {
            buf.writeUtf(value.name(), 24);
            buf.writeVarInt(value.sizeX()); buf.writeVarInt(value.sizeY()); buf.writeVarInt(value.sizeZ());
            buf.writeVarInt(value.blocks().size());
            for (PreviewBlock block : value.blocks()) {
                buf.writeVarInt(block.x()); buf.writeVarInt(block.y()); buf.writeVarInt(block.z());
                buf.writeUtf(block.blockId(), 256);
                buf.writeVarInt(block.properties().size());
                for (Map.Entry<String, String> property : block.properties().entrySet()) {
                    buf.writeUtf(property.getKey(), 64);
                    buf.writeUtf(property.getValue(), 64);
                }
            }
            buf.writeVarInt(value.materials().size());
            for (MaterialLine material : value.materials()) {
                buf.writeUtf(material.itemId(), 256);
                buf.writeVarInt(material.required());
                buf.writeVarInt(material.available());
            }
        }

        private static BlueprintDataS2C decode(RegistryFriendlyByteBuf buf) {
            String name = buf.readUtf(24);
            int sizeX = buf.readVarInt(), sizeY = buf.readVarInt(), sizeZ = buf.readVarInt();
            int count = Math.max(0, Math.min(4096, buf.readVarInt()));
            List<PreviewBlock> blocks = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                int x = buf.readVarInt(), y = buf.readVarInt(), z = buf.readVarInt();
                String blockId = buf.readUtf(256);
                int propertyCount = Math.max(0, Math.min(32, buf.readVarInt()));
                Map<String, String> properties = new LinkedHashMap<>();
                for (int j = 0; j < propertyCount; j++) properties.put(buf.readUtf(64), buf.readUtf(64));
                blocks.add(new PreviewBlock(x, y, z, blockId, Map.copyOf(properties)));
            }
            int materialCount = Math.max(0, Math.min(128, buf.readVarInt()));
            List<MaterialLine> materials = new ArrayList<>(materialCount);
            for (int i = 0; i < materialCount; i++) {
                materials.add(new MaterialLine(buf.readUtf(256), buf.readVarInt(), buf.readVarInt()));
            }
            return new BlueprintDataS2C(name, sizeX, sizeY, sizeZ, blocks, materials);
        }

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ActionResultS2C(boolean success, String message) implements CustomPacketPayload {
        public static final Type<ActionResultS2C> TYPE = new Type<>(id("action_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ActionResultS2C> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {
                buf.writeBoolean(value.success());
                buf.writeUtf(value.message(), 256);
            }, buf -> new ActionResultS2C(buf.readBoolean(), buf.readUtf(256)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
