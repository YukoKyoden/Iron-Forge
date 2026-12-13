package com.vigoroushandshake.settlement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.UUID;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SettlementNetworking {
    private static final String NETWORK_VERSION = "8";
    private static Consumer<CustomPacketPayload> clientPayloadHandler = payload -> {};

    private SettlementNetworking() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SettlementSystem.ID, path);
    }

    public static void setClientPayloadHandler(Consumer<CustomPacketPayload> handler) {
        clientPayloadHandler = handler == null ? payload -> {} : handler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION);
        registrar.playToServer(RequestBlueprintListC2S.TYPE, RequestBlueprintListC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> requestList(payload, context)));
        registrar.playToServer(SaveBlueprintC2S.TYPE, SaveBlueprintC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> saveBlueprint(payload, context)));
        registrar.playToServer(DeleteBlueprintC2S.TYPE, DeleteBlueprintC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> deleteBlueprint(payload, context)));
        registrar.playToServer(RequestBlueprintDataC2S.TYPE, RequestBlueprintDataC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> requestBlueprintData(payload, context)));
        registrar.playToServer(PlaceBlueprintC2S.TYPE, PlaceBlueprintC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> placeBlueprint(payload, context)));
        registrar.playToServer(RequestTownCenterC2S.TYPE, RequestTownCenterC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> requestTownCenter(payload, context)));
        registrar.playToServer(TownCenterActionC2S.TYPE, TownCenterActionC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> townCenterAction(payload, context)));
        registrar.playToServer(RenameBlueprintC2S.TYPE, RenameBlueprintC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> renameBlueprint(payload, context)));
        registrar.playToServer(UpgradeBallistaC2S.TYPE, UpgradeBallistaC2S.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> upgradeBallista(payload, context)));

        registrar.playToClient(GearStatusS2C.TYPE, GearStatusS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(BlueprintListS2C.TYPE, BlueprintListS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(BlueprintDataS2C.TYPE, BlueprintDataS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(ActionResultS2C.TYPE, ActionResultS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(TownCenterDataS2C.TYPE, TownCenterDataS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(KingdomMapDataS2C.TYPE, KingdomMapDataS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(RaidHudS2C.TYPE, RaidHudS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(BuildingNeedsS2C.TYPE, BuildingNeedsS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(NoticeS2C.TYPE, NoticeS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
        registrar.playToClient(BallistaDataS2C.TYPE, BallistaDataS2C.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientPayloadHandler.accept(payload)));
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
        String safeMessage = message == null ? "" : message.substring(0, Math.min(240, message.length()));
        PacketDistributor.sendToPlayer(player, new ActionResultS2C(success, safeMessage));
        sendNotice(player, success ? "SETTLEMENT UPDATED" : "ACTION NEEDED", safeMessage, success ? 1 : 2);
    }

    private static void sendList(ServerPlayer player, SettlementData.Settlement settlement) {
        SettlementBlueprintData data = SettlementBlueprintData.get(player.server);
        List<BlueprintSummary> summaries = data.names(settlement.id).stream().map(name -> {
            SettlementBlueprintData.Blueprint blueprint = data.get(settlement.id, name);
            return new BlueprintSummary(name, blueprint.sizeX(), blueprint.sizeY(), blueprint.sizeZ(), blueprint.blocks().size());
        }).toList();
        PacketDistributor.sendToPlayer(player, new BlueprintListS2C(summaries));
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

    private static void renameBlueprint(RenameBlueprintC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = managedSettlement(player);
        if (settlement == null) {
            result(player, false, "Only settlement owners and stewards can rename blueprints.");
            return;
        }
        boolean renamed = SettlementBlueprintData.get(player.server).rename(settlement.id, payload.oldName(), payload.newName());
        result(player, renamed, renamed ? "Blueprint renamed to '" + payload.newName() + "'." : "That name is invalid or already in use.");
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
            result(player, false, "Construction couldn't start. Check that your personal inventory has the required materials and no other project is running.");
            return;
        }
        result(player, true, "Construction started: " + placements.size() + " blocks reserved from your inventory.");
    }

    public static void openBallista(ServerPlayer player, BlockPos pos) {
        if (player == null || pos == null || !player.serverLevel().hasChunkAt(pos)
            || !player.serverLevel().getBlockState(pos).is(SettlementBlocks.BALLISTA.get())
            || player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement settlement = data.findAt(player.level().dimension().location(), pos);
        if (settlement == null || !settlement.isMember(player.getUUID()) || !data.isBuildingActive(settlement, pos)) {
            result(player, false, "This ballista tower is not active or is not available to you.");
            return;
        }
        int level = settlement.ballistaLevel(pos);
        int range = ballistaRange(level);
        int damage = ballistaDamage(level);
        int nextRange = level >= 4 ? range : ballistaRange(level + 1);
        int nextDamage = level >= 4 ? damage : ballistaDamage(level + 1);
        Map<String, Integer> cost = level >= 4 ? Map.of() : ballistaUpgradeCost(level);
        boolean canManage = data.canManage(settlement, player.getUUID());
        boolean canAfford = level < 4 && SettlementBlueprintConstructionData.hasMaterials(player.getInventory(), cost);
        PacketDistributor.sendToPlayer(player, new BallistaDataS2C(pos.getX(), pos.getY(), pos.getZ(),
            settlement.towerPlatformY(pos), level, 4, range, damage, nextRange, nextDamage,
            level >= 4 ? "Maximum upgrade reached" : describeBallistaCost(cost), canManage, canAfford));
    }

    private static void upgradeBallista(UpgradeBallistaC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        BlockPos pos = new BlockPos(payload.x(), payload.y(), payload.z());
        if (!player.serverLevel().hasChunkAt(pos)
            || !player.serverLevel().getBlockState(pos).is(SettlementBlocks.BALLISTA.get())
            || player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) {
            result(player, false, "Move closer to the ballista upgrade block.");
            return;
        }
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement settlement = data.findAt(player.level().dimension().location(), pos);
        if (settlement == null || !settlement.isMember(player.getUUID()) || !data.canManage(settlement, player.getUUID())
            || !data.isBuildingActive(settlement, pos)) {
            result(player, false, "Only settlement owners and stewards can upgrade an active ballista.");
            return;
        }
        int level = settlement.ballistaLevel(pos);
        if (level >= 4) {
            result(player, false, "This ballista is already at maximum level.");
            openBallista(player, pos);
            return;
        }
        Map<String, Integer> cost = ballistaUpgradeCost(level);
        if (!SettlementBlueprintConstructionData.consumeMaterials(player.getInventory(), cost)) {
            result(player, false, "Your personal inventory does not have the required ballista upgrade materials.");
            openBallista(player, pos);
            return;
        }
        data.setBallistaLevel(settlement, pos, level + 1);
        result(player, true, "Ballista upgraded to level " + (level + 1) + ".");
        openBallista(player, pos);
    }

    private static Map<String, Integer> ballistaUpgradeCost(int currentLevel) {
        return switch (currentLevel) {
            case 1 -> Map.of("minecraft:iron_ingot", 16, "minecraft:copper_ingot", 8);
            case 2 -> Map.of("minecraft:iron_ingot", 24, "minecraft:gold_ingot", 8);
            case 3 -> Map.of("minecraft:gold_ingot", 16, "minecraft:diamond", 4);
            default -> Map.of();
        };
    }

    private static int ballistaRange(int level) {
        return switch (level) { case 2 -> 26; case 3 -> 34; case 4 -> 42; default -> 18; };
    }

    private static int ballistaDamage(int level) {
        return switch (level) { case 2 -> 7; case 3 -> 10; case 4 -> 14; default -> 4; };
    }

    private static String describeBallistaCost(Map<String, Integer> cost) {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : cost.entrySet()) {
            String item = entry.getKey().substring(entry.getKey().indexOf(':') + 1).replace('_', ' ');
            parts.add(entry.getValue() + " " + item);
        }
        return String.join(" + ", parts);
    }

    public static void sendNotice(ServerPlayer player, String title, String message, int tone) {
        if (player == null) return;
        String safeTitle = title == null ? "SETTLEMENT" : title.substring(0, Math.min(64, title.length()));
        String safeMessage = message == null ? "" : message.substring(0, Math.min(240, message.length()));
        PacketDistributor.sendToPlayer(player, new NoticeS2C(safeTitle, safeMessage, tone));
    }

    public static void sendRaidHud(ServerPlayer player, RaidHudS2C status) {
        PacketDistributor.sendToPlayer(player, status);
    }

    private static String projectStatus(ServerPlayer player, SettlementData.Settlement settlement) {
        String status = SettlementBlueprintConstructionData.get(player.server).status(settlement);
        return status.length() > 240 ? status.substring(0, 240) : status;
    }

    public static void sendTownCenterToMembers(MinecraftServer server, SettlementData.Settlement settlement) {
        if (server == null || settlement == null) return;
        List<ServerPlayer> onlineMembers = new ArrayList<>();
        for (UUID memberId : List.copyOf(settlement.members.keySet())) {
            ServerPlayer member = server.getPlayerList().getPlayer(memberId);
            if (member != null && member.level().dimension().location().equals(settlement.dimension)) onlineMembers.add(member);
        }
        if (onlineMembers.isEmpty()) return;
        for (ServerPlayer member : onlineMembers) sendTownCenter(member, settlement, false);
    }

    public static void sendTownCenter(ServerPlayer player, SettlementData.Settlement settlement) {
        sendTownCenter(player, settlement, true);
    }

    private static void sendTownCenter(ServerPlayer player, SettlementData.Settlement settlement, boolean refreshBuildings) {
        if (player == null || settlement == null || !settlement.isMember(player.getUUID())
            || !settlement.dimension.equals(player.level().dimension().location())) return;
        SettlementData data = SettlementData.get(player.server);
        SettlementTier next = settlement.tier().next();
        boolean owner = settlement.owner.equals(player.getUUID());
        boolean canManage = data.canManage(settlement, player.getUUID());
        List<MemberInfo> members = new ArrayList<>();
        for (Map.Entry<java.util.UUID, String> entry : settlement.members.entrySet()) {
            ServerPlayer online = player.server.getPlayerList().getPlayer(entry.getKey());
            String memberName = online == null ? entry.getKey().toString().substring(0, 8) : online.getGameProfile().getName();
            members.add(new MemberInfo(entry.getKey().toString(), memberName, data.isRecruit(settlement, entry.getKey()) ? "RECRUIT" : "MEMBER".equals(entry.getValue()) ? "CITIZEN" : entry.getValue()));
        }
        members.sort(java.util.Comparator.comparing((MemberInfo m) -> !m.role().equals("OWNER"))
            .thenComparing(m -> m.name().toLowerCase(java.util.Locale.ROOT)));
        
        String buildingStatus = BuildingRequirements.summary(player.serverLevel(), settlement) + "  •  "
            + SettlementProgression.status(data, settlement);
        if (buildingStatus.length() > 500) buildingStatus = buildingStatus.substring(0, 497) + "...";
        boolean activeRaid = SettlementRaidManager.isActive(player.server, settlement);
        boolean paid = next != settlement.tier() && SettlementCosts.contributionsComplete(settlement, next);
        int prosperityScore = data.prosperityScore(settlement);
        int renownScore = data.renownScore(settlement);
        List<String> progressionRequirements = SettlementProgression.checklist(data, settlement, next);
        int corePlanks = player.serverLevel().getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity core
            ? core.availablePlanks() : 0;
        int towerCount = settlement.count("watchtower") + settlement.count("ballista");
        PacketDistributor.sendToPlayer(player, new TownCenterDataS2C(
            settlement.name, settlement.tier().label, next == settlement.tier() ? "MAX TIER" : next.label,
            settlement.tier().threatDescription,
            next == settlement.tier() ? "Maximum tier reached" : SettlementCosts.describe(next, settlement),
            projectStatus(player, settlement), buildingStatus,
            settlement.territoryRadius(), settlement.memberCount(), settlement.tier().memberLimit,
            settlement.buildingCount(), settlement.tier().buildingLimit,
            settlement.defenseStructureCount(), settlement.tier().defenseCapacity,
            settlement.count("defense"), settlement.count("industry"), settlement.count("living"),
            settlement.count("watchtower"), settlement.tier().requiredWatchtowers,
            Math.round(settlement.coreIntegrity()), Math.round(settlement.maxCoreIntegrity()),
            settlement.raidWins(), settlement.raidDefenses(), settlement.tierRaidVictories(),
            settlement.tier().standardRaidsRequired(), settlement.treasuryValue(), data.prosperityLabel(settlement), data.renownLabel(settlement),
            prosperityScore, renownScore,
            settlement.center.getX(), settlement.center.getY(), settlement.center.getZ(),
            owner, canManage, data.canUpgrade(settlement) && SettlementCosts.contributionsComplete(settlement, next)
                && !activeRaid && settlement.coreIntegrity() > 0,
            activeRaid, data.isHome(player.getUUID(), settlement),
            settlement.playerRaidsEnabled(), settlement.scheduledRaidsOptIn(), paid, refreshBuildings,
            progressionRequirements, corePlanks, towerCount, members));
        sendKingdomMapToPlayer(player);
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sendKingdomMapToPlayer(player);
    }

    public static void sendKingdomMapToAll(MinecraftServer server) {
        if (server == null) return;
        SettlementData data = SettlementData.get(server);
        List<KingdomInfo> entries = new ArrayList<>();
        for (SettlementData.Settlement settlement : data.all()) {
            entries.add(new KingdomInfo(settlement.name, settlement.dimension.toString(),
                settlement.center.getX(), settlement.center.getZ(), settlement.territoryRadius(),
                settlement.tier().label, data.prosperityLabel(settlement), data.renownLabel(settlement),
                data.prosperityScore(settlement), data.renownScore(settlement)));
        }
        KingdomMapDataS2C payload = new KingdomMapDataS2C(entries);
        for (ServerPlayer online : server.getPlayerList().getPlayers()) PacketDistributor.sendToPlayer(online, payload);
    }

    public static void sendKingdomMapToPlayer(ServerPlayer player) {
        if (player == null) return;
        SettlementData data = SettlementData.get(player.server);
        List<KingdomInfo> entries = new ArrayList<>();
        for (SettlementData.Settlement settlement : data.all()) {
            entries.add(new KingdomInfo(settlement.name, settlement.dimension.toString(),
                settlement.center.getX(), settlement.center.getZ(), settlement.territoryRadius(),
                settlement.tier().label, data.prosperityLabel(settlement), data.renownLabel(settlement),
                data.prosperityScore(settlement), data.renownScore(settlement)));
        }
        PacketDistributor.sendToPlayer(player, new KingdomMapDataS2C(entries));
    }

    private static SettlementData.Settlement settlementForUi(ServerPlayer player, BlockPos requested) {
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement settlement = data.findAt(player.level().dimension().location(), requested);
        if (settlement != null && settlement.isMember(player.getUUID())) return settlement;
        SettlementData.Settlement home = data.homeOf(player.getUUID());
        if (home != null && home.dimension.equals(player.level().dimension().location())) return home;
        SettlementData.Settlement owned = data.ownedBy(player.getUUID());
        if (owned != null && owned.dimension.equals(player.level().dimension().location())) return owned;
        return null;
    }

    private static void requestTownCenter(RequestTownCenterC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData.Settlement settlement = settlementForUi(player, new BlockPos(payload.x(), payload.y(), payload.z()));
        if (settlement == null) {
            result(player, false, "You need to belong to a settlement in this dimension to open its management panel.");
            return;
        }
        sendTownCenter(player, settlement);
    }

    private static void townCenterAction(TownCenterActionC2S payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        SettlementData data = SettlementData.get(player.server);
        BlockPos corePos = new BlockPos(payload.x(), payload.y(), payload.z());
        SettlementData.Settlement settlement = data.findAt(player.level().dimension().location(), corePos);
        if (settlement == null || !settlement.center.equals(corePos) || !settlement.isMember(player.getUUID())) {
            result(player, false, "That Town Center is unavailable to you.");
            return;
        }
        int action = payload.action();
        boolean ok = false;
        String message = "That action is not available.";
        switch (action) {
            case 0 -> {
                if (player.distanceToSqr(corePos.getX() + 0.5D, corePos.getY() + 0.5D, corePos.getZ() + 0.5D) > 64.0D
                    || !player.serverLevel().hasChunkAt(corePos)
                    || !(player.serverLevel().getBlockEntity(corePos) instanceof SettlementCoreBlockEntity core)
                    || !core.canOpen(player)) {
                    message = "Stand next to the Town Center to open its shared inventory.";
                } else {
                    player.openMenu((SettlementCoreBlockEntity) player.serverLevel().getBlockEntity(corePos));
                    ok = true;
                    message = "Opening the shared Town Center inventory.";
                }
            }
            case 1 -> {
                if (!settlement.owner.equals(player.getUUID())) message = "Only the owner can rename the settlement.";
                else if (payload.target().isBlank() || payload.target().length() > 32) message = "Name must be 1–32 characters.";
                else {
                    data.rename(settlement, payload.target().trim());
                    ok = true; message = "Settlement renamed to " + settlement.name + ".";
                }
            }
            case 2 -> {
                if (!data.canManage(settlement, player.getUUID())) message = "Only the owner or a steward can invite members.";
                else {
                    ServerPlayer target = player.server.getPlayerList().getPlayerByName(payload.target());
                    if (target == null) message = "That player is not online.";
                    else if (!KingdomInvitations.invite(player, target, settlement)) message = "That player already belongs to a kingdom, has an invitation, or the settlement is full.";
                    else { ok = true; message = "Invitation sent to " + target.getGameProfile().getName() + "."; }
                }
            }
            case 3 -> {
                if (!data.canManage(settlement, player.getUUID())) message = "Only the owner or a steward can remove members.";
                else {
                    try {
                        java.util.UUID targetId = java.util.UUID.fromString(payload.target());
                        String targetRole = data.memberRole(settlement, targetId);
                        if (targetRole == null) message = "That member was not found.";
                        else if ("OWNER".equals(targetRole)) message = "The owner cannot be removed.";
                        else if ("STEWARD".equals(targetRole) && !settlement.owner.equals(player.getUUID())) message = "Only the owner can remove another steward.";
                        else {
                            ok = data.removeMember(settlement, targetId);
                            message = ok ? "Member removed." : "Could not remove that member.";
                        }
                    } catch (IllegalArgumentException ignored) { message = "Invalid member selection."; }
                }
            }
            case 4 -> {
                if (!settlement.owner.equals(player.getUUID())) message = "Only the owner can change steward roles.";
                else {
                    try {
                        java.util.UUID targetId = java.util.UUID.fromString(payload.target());
                        String role = payload.enabled() ? "STEWARD" : "MEMBER";
                        ok = data.setMemberRole(settlement, targetId, role);
                        message = ok ? "Member role updated to " + role.toLowerCase(java.util.Locale.ROOT) + "." : "Could not update that member.";
                    } catch (IllegalArgumentException ignored) { message = "Invalid member selection."; }
                }
            }
            case 5 -> {
                ok = data.setHome(player.getUUID(), settlement);
                message = ok ? settlement.name + " is now your Home Settlement." : "Could not set your Home Settlement.";
            }
            case 6 -> {
                if (!settlement.owner.equals(player.getUUID())) message = "Only the owner can start a promotion.";
                else {
                    SettlementTier next = settlement.tier().next();
                    if (next == settlement.tier()) message = "This kingdom has reached Pinnacle.";
                    else if (!data.canUpgrade(settlement)) message = "Kingdom requirements are incomplete: " + SettlementProgression.status(data, settlement);
                    else if (!SettlementCosts.contributionsComplete(settlement, next)) message = "Contribute the remaining project materials through the Town Center. " + SettlementCosts.contributionSummary(settlement, next);
                    else if (settlement.coreIntegrity() <= 0.0F) message = "Repair the Town Center before attempting promotion.";
                    else if (SettlementRaidManager.isActive(player.server, settlement)) message = "A settlement raid is already active.";
                    else {
                        ok = SettlementRaidManager.startPromotion(player, settlement);
                        message = ok ? "Promotion defense started. The contributed materials are committed to this project."
                            : "Could not start the promotion defense. Your project materials remain invested.";
                    }
                }
            }
            case 7 -> {
                if (!data.canManage(settlement, player.getUUID())) message = "Only the owner or a steward can repair the Town Center.";
                else if (settlement.coreIntegrity() >= settlement.maxCoreIntegrity()) message = "The Town Center is already fully repaired.";
                else if (!SettlementCosts.payRepair(player, 8)) message = "Repairing requires 8 iron ingots and 3 XP levels.";
                else {
                    data.repairCore(settlement, 50.0F);
                    ok = true; message = "Town Center repaired to " + Math.round(settlement.coreIntegrity())
                        + "/" + Math.round(settlement.maxCoreIntegrity()) + " integrity.";
                }
            }
            case 8 -> {
                if (!settlement.isMember(player.getUUID())) message = "Only settlement members can set this as home.";
                else {
                    ok = data.setHome(player.getUUID(), settlement);
                    message = ok ? "Home Settlement updated." : "Could not update Home Settlement.";
                }
            }
            case 9 -> {
                if (!settlement.owner.equals(player.getUUID())) message = "Only the owner can change raid settings.";
                else {
                    data.setPlayerRaids(settlement, payload.enabled());
                    ok = true; message = "Player raid challenges " + (payload.enabled() ? "enabled." : "disabled.");
                }
            }
            case 10 -> {
                if (!settlement.owner.equals(player.getUUID())) message = "Only the owner can change raid settings.";
                else {
                    data.setScheduledRaids(settlement, payload.enabled());
                    ok = true; message = "Scheduled raid opt-in " + (payload.enabled() ? "enabled." : "disabled.");
                }
            }
            case 11 -> {
                if (!data.canManage(settlement, player.getUUID())) message = "Only managers can manage construction.";
                else {
                    boolean resumed = SettlementBlueprintConstructionData.get(player.server).resume(settlement);
                    ok = resumed; message = resumed ? "Construction resumed." : "No paused project was found.";
                }
            }
            case 12 -> {
                if (!data.canManage(settlement, player.getUUID())) message = "Only managers can manage construction.";
                else {
                    SettlementBlueprintConstructionData projects = SettlementBlueprintConstructionData.get(player.server);
                    boolean hasProject = projects.hasProject(settlement);
                    ok = hasProject && projects.cancel(settlement, player.server);
                    message = ok ? "Construction cancelled. Unplaced reserved materials were returned."
                        : hasProject ? "Load the Town Center chunk before cancelling so reserved materials can be returned."
                        : "No active construction project.";
                }
            }
            case 13 -> {
                if (!settlement.owner.equals(player.getUUID())) message = "Only the owner can disband the settlement.";
                else if (SettlementRaidManager.isActive(player.server, settlement)) message = "You cannot disband during an active raid.";
                else message = "Use /settlement disband for the final confirmation.";
            }
            case 14 -> {
                if (settlement.owner.equals(player.getUUID())) message = "Owners cannot leave their own settlement. Use the disband command.";
                else {
                    ok = data.removeMember(settlement, player.getUUID());
                    message = ok ? "You left " + settlement.name + "." : "Could not leave this settlement.";
                }
            }
            case 15 -> {
                if (!data.canManage(settlement, player.getUUID())) message = "Only the owner or a steward can start a raid.";
                else if (settlement.coreIntegrity() <= 0.0F) message = "Repair the Town Center before starting another raid.";
                else {
                    ok = SettlementRaidManager.startStandard(player, settlement);
                    message = ok ? "Raid started. Defend your Town Center!" : "A raid is already active or could not be started.";
                }
            }
            case 16 -> {
                int contributed = SettlementCosts.contribute(player, data, settlement);
                ok = contributed > 0;
                message = ok ? "Added " + contributed + " items to the " + settlement.tier().next().label
                    + " upgrade project. " + SettlementCosts.contributionSummary(settlement, settlement.tier().next())
                    : "Stand near the Core as a manager and deposit the missing upgrade materials. " + SettlementCosts.contributionSummary(settlement, settlement.tier().next());
            }
            case 17 -> {
                int contributed = KingdomGearEvents.citizenshipSupplies(player, data, settlement);
                ok = contributed > 0;
                message = ok ? "Contributed " + contributed + " iron ingots as citizenship supplies." :
                    "No citizenship supplies needed, or not enough iron ingots in your inventory.";
            }
            default -> {}
        }
        result(player, ok, message);
        if ((action != 0 && action != 14) || !ok) sendTownCenterToMembers(player.server, settlement);
    }


    public record GearStatusS2C(int tier, boolean recruit, boolean enabled, String status, int x2, int x3, int x4, int x5) implements CustomPacketPayload {
        public static final Type<GearStatusS2C> TYPE = new Type<>(id("gear_status"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GearStatusS2C> STREAM_CODEC = StreamCodec.of(
            (b,v) -> { b.writeVarInt(v.tier); b.writeBoolean(v.recruit); b.writeBoolean(v.enabled); b.writeUtf(v.status,256);
                b.writeVarInt(v.x2); b.writeVarInt(v.x3); b.writeVarInt(v.x4); b.writeVarInt(v.x5); },
            b -> new GearStatusS2C(b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readUtf(256),
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
        public int xp(int t) { return switch(t) { case 2 -> x2; case 3 -> x3; case 4 -> x4; case 5 -> x5; default -> 0; }; }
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

    public record BlueprintListS2C(List<BlueprintSummary> blueprints) implements CustomPacketPayload {
        public static final Type<BlueprintListS2C> TYPE = new Type<>(id("blueprint_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintListS2C> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {
                buf.writeVarInt(value.blueprints().size());
                for (BlueprintSummary blueprint : value.blueprints()) {
                    buf.writeUtf(blueprint.name(), 24); buf.writeVarInt(blueprint.sizeX());
                    buf.writeVarInt(blueprint.sizeY()); buf.writeVarInt(blueprint.sizeZ()); buf.writeVarInt(blueprint.blocks());
                }
            }, buf -> {
                int count = Math.max(0, Math.min(24, buf.readVarInt()));
                List<BlueprintSummary> blueprints = new ArrayList<>(count);
                for (int i = 0; i < count; i++) blueprints.add(new BlueprintSummary(buf.readUtf(24),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
                return new BlueprintListS2C(List.copyOf(blueprints));
            });
        public BlueprintListS2C { blueprints = List.copyOf(blueprints); }
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record RenameBlueprintC2S(String oldName, String newName) implements CustomPacketPayload {
        public static final Type<RenameBlueprintC2S> TYPE = new Type<>(id("rename_blueprint"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RenameBlueprintC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> { buf.writeUtf(value.oldName(), 24); buf.writeUtf(value.newName(), 24); },
                buf -> new RenameBlueprintC2S(buf.readUtf(24), buf.readUtf(24)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record RequestTownCenterC2S(int x, int y, int z) implements CustomPacketPayload {
        public static final Type<RequestTownCenterC2S> TYPE = new Type<>(id("request_town_center"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestTownCenterC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> { buf.writeInt(value.x()); buf.writeInt(value.y()); buf.writeInt(value.z()); },
                buf -> new RequestTownCenterC2S(buf.readInt(), buf.readInt(), buf.readInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record TownCenterActionC2S(int action, int x, int y, int z, String target, boolean enabled) implements CustomPacketPayload {
        public static final Type<TownCenterActionC2S> TYPE = new Type<>(id("town_center_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TownCenterActionC2S> STREAM_CODEC =
            StreamCodec.of((buf, value) -> {
                buf.writeVarInt(value.action()); buf.writeInt(value.x()); buf.writeInt(value.y()); buf.writeInt(value.z());
                buf.writeUtf(value.target(), 64); buf.writeBoolean(value.enabled());
            }, buf -> new TownCenterActionC2S(buf.readVarInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readUtf(64), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record BlueprintSummary(String name, int sizeX, int sizeY, int sizeZ, int blocks) {}
    public record MemberInfo(String uuid, String name, String role) {}

    public record TownCenterDataS2C(String name, String tier, String nextTier, String difficultyDescription,
        String promotionCost, String projectStatus, String buildingStatus, int radius, int memberCount, int memberLimit,
        int buildingCount, int buildingLimit, int defenseStructures, int defenseCapacity, int defense, int industry,
        int living, int watchtowers, int requiredWatchtowers, int coreHealth, int maxCoreHealth, int raidWins,
        int raidDefenses, int raidProgress, int raidGoal, int treasuryValue, String prosperity, String renown,
        int prosperityScore, int renownScore,
        int coreX, int coreY, int coreZ, boolean owner, boolean canManage, boolean canUpgrade,
        boolean raidActive, boolean home, boolean playerRaids, boolean scheduledRaids, boolean promotionPaid, boolean openScreen,
        List<String> progressionRequirements, int corePlanks, int towerCount, List<MemberInfo> members) implements CustomPacketPayload {
        public static final Type<TownCenterDataS2C> TYPE = new Type<>(id("town_center_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TownCenterDataS2C> STREAM_CODEC =
            StreamCodec.of(TownCenterDataS2C::encode, TownCenterDataS2C::decode);
        public TownCenterDataS2C {
            progressionRequirements = List.copyOf(progressionRequirements);
            members = List.copyOf(members);
        }
        private static void encode(RegistryFriendlyByteBuf b, TownCenterDataS2C v) {
            b.writeUtf(v.name(), 64); b.writeUtf(v.tier(), 24); b.writeUtf(v.nextTier(), 24);
            b.writeUtf(v.difficultyDescription(), 128); b.writeUtf(v.promotionCost(), 160); b.writeUtf(v.projectStatus(), 256); b.writeUtf(v.buildingStatus(), 512);
            b.writeVarInt(v.radius()); b.writeVarInt(v.memberCount()); b.writeVarInt(v.memberLimit());
            b.writeVarInt(v.buildingCount()); b.writeVarInt(v.buildingLimit());
            b.writeVarInt(v.defenseStructures()); b.writeVarInt(v.defenseCapacity());
            b.writeVarInt(v.defense()); b.writeVarInt(v.industry()); b.writeVarInt(v.living());
            b.writeVarInt(v.watchtowers()); b.writeVarInt(v.requiredWatchtowers());
            b.writeVarInt(v.coreHealth()); b.writeVarInt(v.maxCoreHealth());
            b.writeVarInt(v.raidWins()); b.writeVarInt(v.raidDefenses());
            b.writeVarInt(v.raidProgress()); b.writeVarInt(v.raidGoal()); b.writeVarInt(v.treasuryValue());
            b.writeUtf(v.prosperity(), 32); b.writeUtf(v.renown(), 32);
            b.writeVarInt(v.prosperityScore()); b.writeVarInt(v.renownScore());
            b.writeInt(v.coreX()); b.writeInt(v.coreY()); b.writeInt(v.coreZ());
            b.writeBoolean(v.owner()); b.writeBoolean(v.canManage()); b.writeBoolean(v.canUpgrade());
            b.writeBoolean(v.raidActive()); b.writeBoolean(v.home()); b.writeBoolean(v.playerRaids());
            b.writeBoolean(v.scheduledRaids()); b.writeBoolean(v.promotionPaid()); b.writeBoolean(v.openScreen());
            b.writeVarInt(v.progressionRequirements().size());
            for (String line : v.progressionRequirements()) b.writeUtf(line, 128);
            b.writeVarInt(v.corePlanks()); b.writeVarInt(v.towerCount());
            b.writeVarInt(v.members().size());
            for (MemberInfo m : v.members()) { b.writeUtf(m.uuid(), 36); b.writeUtf(m.name(), 32); b.writeUtf(m.role(), 16); }
        }
        private static TownCenterDataS2C decode(RegistryFriendlyByteBuf b) {
            String name=b.readUtf(64), tier=b.readUtf(24), next=b.readUtf(24), difficulty=b.readUtf(128), cost=b.readUtf(160), project=b.readUtf(256), buildingStatus=b.readUtf(512);
            int radius=b.readVarInt(), memberCount=b.readVarInt(), memberLimit=b.readVarInt();
            int buildingCount=b.readVarInt(), buildingLimit=b.readVarInt(), defenseStructures=b.readVarInt(), defenseCapacity=b.readVarInt();
            int defense=b.readVarInt(), industry=b.readVarInt(), living=b.readVarInt(), towers=b.readVarInt(), requiredTowers=b.readVarInt();
            int health=b.readVarInt(), maxHealth=b.readVarInt(), wins=b.readVarInt(), defenses=b.readVarInt();
            int raidProgress=b.readVarInt(), raidGoal=b.readVarInt(), treasuryValue=b.readVarInt();
            String prosperity=b.readUtf(32), renown=b.readUtf(32);
            int prosperityScore=b.readVarInt(), renownScore=b.readVarInt();
            int x=b.readInt(), y=b.readInt(), z=b.readInt();
            boolean owner=b.readBoolean(), manage=b.readBoolean(), upgrade=b.readBoolean(), raid=b.readBoolean();
            boolean home=b.readBoolean(), playerRaids=b.readBoolean(), scheduled=b.readBoolean(), paid=b.readBoolean(), openScreen=b.readBoolean();
            int requirementCount=Math.max(0,Math.min(48,b.readVarInt()));
            List<String> requirements=new ArrayList<>(requirementCount);
            for(int i=0;i<requirementCount;i++) requirements.add(b.readUtf(128));
            int corePlanks=b.readVarInt(), towerCount=b.readVarInt();
            int count=Math.max(0,Math.min(32,b.readVarInt())); List<MemberInfo> members=new ArrayList<>(count);
            for(int i=0;i<count;i++) members.add(new MemberInfo(b.readUtf(36),b.readUtf(32),b.readUtf(16)));
            return new TownCenterDataS2C(name,tier,next,difficulty,cost,project,buildingStatus,radius,memberCount,memberLimit,buildingCount,buildingLimit,
                defenseStructures,defenseCapacity,defense,industry,living,towers,requiredTowers,health,maxHealth,wins,defenses,
                raidProgress,raidGoal,treasuryValue,prosperity,renown,prosperityScore,renownScore,
                x,y,z,owner,manage,upgrade,raid,home,playerRaids,scheduled,paid,openScreen,requirements,corePlanks,towerCount,members);
        }
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record KingdomInfo(String name, String dimension, int centerX, int centerZ, int radius,
                              String tier, String prosperity, String renown, int prosperityScore, int renownScore) {}

    public record KingdomMapDataS2C(List<KingdomInfo> settlements) implements CustomPacketPayload {
        public static final Type<KingdomMapDataS2C> TYPE = new Type<>(id("kingdom_map_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, KingdomMapDataS2C> STREAM_CODEC =
            StreamCodec.of(KingdomMapDataS2C::encode, KingdomMapDataS2C::decode);
        public KingdomMapDataS2C { settlements = List.copyOf(settlements); }
        private static void encode(RegistryFriendlyByteBuf buf, KingdomMapDataS2C value) {
            int count = Math.min(128, value.settlements().size());
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                KingdomInfo info = value.settlements().get(i);
                buf.writeUtf(info.name(), 64); buf.writeUtf(info.dimension(), 128);
                buf.writeInt(info.centerX()); buf.writeInt(info.centerZ());
                buf.writeVarInt(info.radius()); buf.writeUtf(info.tier(), 24);
                buf.writeUtf(info.prosperity(), 32); buf.writeUtf(info.renown(), 32);
                buf.writeVarInt(info.prosperityScore()); buf.writeVarInt(info.renownScore());
            }
        }
        private static KingdomMapDataS2C decode(RegistryFriendlyByteBuf buf) {
            int count = Math.max(0, Math.min(128, buf.readVarInt()));
            List<KingdomInfo> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                entries.add(new KingdomInfo(buf.readUtf(64), buf.readUtf(128), buf.readInt(), buf.readInt(),
                    buf.readVarInt(), buf.readUtf(24), buf.readUtf(32), buf.readUtf(32),
                    buf.readVarInt(), buf.readVarInt()));
            }
            return new KingdomMapDataS2C(entries);
        }
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record RaidHudS2C(boolean active, String settlement, String phase, int wave, int totalWaves,
        int coreHealth, int maxCoreHealth, int enemies, int seconds) implements CustomPacketPayload {
        public static final Type<RaidHudS2C> TYPE = new Type<>(id("raid_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RaidHudS2C> STREAM_CODEC =
            StreamCodec.of((b,v)->{ b.writeBoolean(v.active()); b.writeUtf(v.settlement(),64); b.writeUtf(v.phase(),48);
                b.writeVarInt(v.wave()); b.writeVarInt(v.totalWaves()); b.writeVarInt(v.coreHealth());
                b.writeVarInt(v.maxCoreHealth()); b.writeVarInt(v.enemies()); b.writeVarInt(v.seconds()); },
                b->new RaidHudS2C(b.readBoolean(),b.readUtf(64),b.readUtf(48),b.readVarInt(),b.readVarInt(),
                    b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void sendBuildingNeeds(ServerPlayer player, SettlementData.Settlement s, BlockPos pos) {
        String type=s.buildingTypeAt(pos);
        if(type==null)return;
        BuildingRequirements.Result result=BuildingRequirements.evaluate(player.serverLevel(),s,pos,type);
        PacketDistributor.sendToPlayer(player,new BuildingNeedsS2C(type,result.needs(),result.complete()));
    }
    public record BuildingNeedsS2C(String building,List<BuildingRequirements.Need> needs,boolean complete) implements CustomPacketPayload {
        public static final Type<BuildingNeedsS2C> TYPE=new Type<>(id("building_needs"));
        public static final StreamCodec<RegistryFriendlyByteBuf,BuildingNeedsS2C> STREAM_CODEC=StreamCodec.of((b,v)->{
            b.writeUtf(v.building(),32);b.writeBoolean(v.complete());b.writeVarInt(v.needs().size());
            for(var n:v.needs()){b.writeUtf(n.itemId(),128);b.writeUtf(n.label(),64);b.writeVarInt(n.required());b.writeVarInt(n.placed());}
        },b->{
            String name=b.readUtf(32);boolean complete=b.readBoolean();int count=b.readVarInt();
            if(count<0||count>16)throw new IllegalArgumentException("Invalid building requirements");
            List<BuildingRequirements.Need> rows=new ArrayList<>();
            for(int i=0;i<count;i++)rows.add(new BuildingRequirements.Need(b.readUtf(128),b.readUtf(64),b.readVarInt(),b.readVarInt()));
            return new BuildingNeedsS2C(name,List.copyOf(rows),complete);
        });
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    public record NoticeS2C(String title, String message, int tone) implements CustomPacketPayload {
        public static final Type<NoticeS2C> TYPE = new Type<>(id("ui_notice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, NoticeS2C> STREAM_CODEC =
            StreamCodec.of((b,v)->{ b.writeUtf(v.title(),64); b.writeUtf(v.message(),256); b.writeVarInt(v.tone()); },
                b->new NoticeS2C(b.readUtf(64),b.readUtf(256),b.readVarInt()));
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

    public record UpgradeBallistaC2S(int x, int y, int z) implements CustomPacketPayload {
        public static final Type<UpgradeBallistaC2S> TYPE = new Type<>(id("upgrade_ballista"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeBallistaC2S> STREAM_CODEC =
            StreamCodec.of((b,v)->{ b.writeInt(v.x()); b.writeInt(v.y()); b.writeInt(v.z()); },
                b->new UpgradeBallistaC2S(b.readInt(),b.readInt(),b.readInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record BallistaDataS2C(int x, int y, int z, int platformY, int level, int maxLevel,
        int range, int damage, int nextRange, int nextDamage, String cost, boolean canManage, boolean canAfford)
        implements CustomPacketPayload {
        public static final Type<BallistaDataS2C> TYPE = new Type<>(id("ballista_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BallistaDataS2C> STREAM_CODEC =
            StreamCodec.of((b,v)->{
                b.writeInt(v.x()); b.writeInt(v.y()); b.writeInt(v.z()); b.writeInt(v.platformY());
                b.writeVarInt(v.level()); b.writeVarInt(v.maxLevel()); b.writeVarInt(v.range()); b.writeVarInt(v.damage());
                b.writeVarInt(v.nextRange()); b.writeVarInt(v.nextDamage()); b.writeUtf(v.cost(),128);
                b.writeBoolean(v.canManage()); b.writeBoolean(v.canAfford());
            }, b->new BallistaDataS2C(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readVarInt(),
                b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(128),
                b.readBoolean(),b.readBoolean()));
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
