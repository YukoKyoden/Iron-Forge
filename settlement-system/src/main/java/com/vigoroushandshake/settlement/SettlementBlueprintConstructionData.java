package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

public final class SettlementBlueprintConstructionData extends SavedData {
    private static final String DATA_NAME = "vigorous_handshake_blueprint_projects";
    private static final int MAX_PROJECTS = 8;
    private static final int MAX_PLACEMENTS = 12000;
    private static final int BUILD_INTERVAL_TICKS = 10;
    private final Map<UUID, Project> projects = new LinkedHashMap<>();
    private final Map<String, List<Placement>> completedTowerBlocks = new LinkedHashMap<>();
    private int tickCounter;

    public static SettlementBlueprintConstructionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SettlementBlueprintConstructionData::new, SettlementBlueprintConstructionData::load), DATA_NAME);
    }

    /**
     * Plans one exact blueprint paste at an anchor block. The anchor is the lower
     * north-west corner of the copied selection; rotation keeps the whole structure
     * in positive local coordinates so the preview and server placement agree.
     */
    public static List<Placement> planSingle(ServerLevel level, SettlementData.Settlement settlement,
                                             SettlementBlueprintData.Blueprint blueprint,
                                             BlockPos anchor, Rotation rotation) {
        if (level == null || settlement == null || blueprint == null || anchor == null || rotation == null) return List.of();
        int sizeX = blueprint.sizeX();
        int sizeZ = blueprint.sizeZ();
        LinkedHashMap<Long, Placement> unique = new LinkedHashMap<>();
        for (SettlementBlueprintData.BlockEntry entry : blueprint.blocks()) {
            int x = entry.x();
            int z = entry.z();
            int rx;
            int rz;
            switch (rotation) {
                case CLOCKWISE_90 -> { rx = sizeZ - 1 - z; rz = x; }
                case CLOCKWISE_180 -> { rx = sizeX - 1 - x; rz = sizeZ - 1 - z; }
                case COUNTERCLOCKWISE_90 -> { rx = z; rz = sizeX - 1 - x; }
                default -> { rx = x; rz = z; }
            }
            BlockPos pos = anchor.offset(rx, entry.y(), rz);
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) return List.of();
            if (!SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                pos.getX(), pos.getZ(), settlement.territoryRadius())) return List.of();
            BlockState state = SettlementBlueprintData.resolveState(entry.blockId(), entry.properties(), rotation);
            if (state.isAir() || state.hasBlockEntity()) return List.of();
            BlockState existing = level.getBlockState(pos);
            if (existing.equals(state)) continue;
            if (!existing.canBeReplaced()) return List.of();
            unique.putIfAbsent(pos.asLong(), Placement.from(pos, state));
            if (unique.size() > MAX_PLACEMENTS) return List.of();
        }
        List<Placement> ordered = new ArrayList<>(unique.values());
        ordered.sort(Comparator.comparingInt((Placement p) -> BlockPos.of(p.pos()).getY())
            .thenComparingInt(p -> p.blockId().equals("minecraft:ladder") ? 1 : 0)
            .thenComparingInt(p -> BlockPos.of(p.pos()).getZ())
            .thenComparingInt(p -> BlockPos.of(p.pos()).getX()));
        return List.copyOf(ordered);
    }

    public static List<Placement> plan(ServerLevel level, SettlementData.Settlement settlement,
                                       SettlementBlueprintData.Blueprint blueprint, BlockPos start, BlockPos end) {
        if (level == null || settlement == null || blueprint == null || start == null || end == null) return List.of();
        double dx = end.getX() - start.getX();
        double dz = end.getZ() - start.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1.0D || distance > 144.0D || blueprint.length() < 1) return List.of();
        double dirX = dx / distance;
        double dirZ = dz / distance;
        double halfWidth = (blueprint.width() - 1) / 2.0D;
        Rotation rotation = routeRotation(blueprint.alongX(), dx, dz);
        LinkedHashMap<Long, Placement> unique = new LinkedHashMap<>();

        for (double moduleStart = 0.0D; moduleStart <= distance + 0.001D; moduleStart += blueprint.length()) {
            for (SettlementBlueprintData.BlockEntry entry : blueprint.blocks()) {
                double localAlong = blueprint.alongX() ? entry.x() : entry.z();
                double localAcross = blueprint.alongX() ? entry.z() : entry.x();
                double along = moduleStart + localAlong;
                if (along > distance + 0.001D) continue;
                double across = localAcross - halfWidth;
                int x = (int)Math.round(start.getX() + dirX * along - dirZ * across);
                int z = (int)Math.round(start.getZ() + dirZ * along + dirX * across);
                if (!level.hasChunkAt(new BlockPos(x, start.getY(), z))) return List.of();
                int baseY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int y = baseY + entry.y();
                BlockPos pos = new BlockPos(x, y, z);
                if (!SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                    pos.getX(), pos.getZ(), settlement.territoryRadius())) return List.of();
                BlockState state = SettlementBlueprintData.resolveState(entry.blockId(), entry.properties(), rotation);
                if (state.isAir()) continue;
                unique.putIfAbsent(pos.asLong(), Placement.from(pos, state));
                if (unique.size() > MAX_PLACEMENTS) return List.of();
            }
        }
        return List.copyOf(unique.values());
    }

    private static Rotation routeRotation(boolean sourceAlongX, double dx, double dz) {
        boolean eastWest = Math.abs(dx) >= Math.abs(dz);
        if (sourceAlongX) {
            if (eastWest) return dx >= 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
            return dz >= 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        }
        if (!eastWest) return dz >= 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
        return dx >= 0 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
    }

    public static Map<String, Integer> requirements(List<Placement> placements) {
        Map<String, Integer> required = new TreeMap<>();
        for (Placement placement : placements) {
            Block block;
            try {
                block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(placement.blockId));
            } catch (RuntimeException ignored) {
                return Map.of();
            }
            Item item = block.asItem();
            if (block == Blocks.AIR || item == Items.AIR) return Map.of();
            String itemId = BuiltInRegistries.ITEM.getKey(item).toString();
            required.merge(itemId, 1, Integer::sum);
        }
        return required;
    }

    public boolean start(ServerPlayer player, SettlementData.Settlement settlement, List<Placement> requested) {
        return startInternal(player, settlement, requested, "", BlockPos.ZERO, -1, List.of(), false);
    }

    /**
     * Places a built-in, resource-funded tower scaffold from one registration block.
     * The marker remains at ground level and becomes the tower's permanent identity.
     */
    public static int towerCost(SettlementData.Settlement settlement) {
        long count=settlement.buildings.values().stream().filter(t->t.equals("watchtower")||t.equals("ballista")).count();
        return 64+32*(int)Math.max(0,count-1);
    }
    public boolean startTower(ServerPlayer player, SettlementData.Settlement settlement,
                              BlockPos anchor, String type) {
        if (player == null || settlement == null || anchor == null
            || (!"watchtower".equals(type) && !"ballista".equals(type))) return false;
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(settlement.dimension) || !level.hasChunkAt(anchor)) return false;

        TowerPlan plan = createTowerPlan(level, settlement, anchor, "ballista".equals(type));
        if (plan == null) return false;
        SettlementData data = SettlementData.get(player.server);
        data.setTowerPlatformY(settlement, anchor, plan.platformY());
        if (plan.placements().isEmpty()) {
            if (!(level.getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity core) || core.withdrawPlanks(towerCost(settlement)).isEmpty()) return false;
            completedTowerBlocks.put(towerKey(settlement.dimension, anchor.asLong()), plan.structureBlocks());
            setDirty();
            BuildingRequirements.refreshNearby(level, anchor, data);
            return data.isBuildingActive(settlement, anchor);
        }
        if (!startInternal(player, settlement, plan.placements(), type, anchor, plan.platformY(),
            plan.structureBlocks(), true)) return false;
        return true;
    }

    private boolean startInternal(ServerPlayer player, SettlementData.Settlement settlement,
                                   List<Placement> requested, String structureType,
                                   BlockPos structureAnchor, int platformY, List<Placement> structureBlocks, boolean plankCost) {
        if (player == null || settlement == null || requested == null || requested.isEmpty()
            || requested.size() > MAX_PLACEMENTS || projects.size() >= MAX_PROJECTS
            || projects.values().stream().anyMatch(p -> p.settlement.equals(settlement.id))
            || !SettlementData.get(player.server).canManage(settlement, player.getUUID())) return false;

        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(settlement.dimension)) return false;
        if (!level.hasChunkAt(settlement.center)
            || !level.getBlockState(settlement.center).is(SettlementBlocks.CORE.get())) return false;

        List<Placement> toBuild = new ArrayList<>();
        for (Placement placement : requested) {
            BlockPos pos = BlockPos.of(placement.pos);
            if (!SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                pos.getX(), pos.getZ(), settlement.territoryRadius()) || !level.isInWorldBounds(pos)
                || !level.hasChunkAt(pos)) return false;
            BlockState desired = placement.resolve();
            if (desired.isAir() || desired.hasBlockEntity()) return false;
            BlockState existing = level.getBlockState(pos);
            if (existing.equals(desired)) continue;
            if (!existing.canBeReplaced()) return false;
            toBuild.add(placement);
        }
        if (toBuild.isEmpty()) return false;
        // Escalating tower cost is paid from the shared Town Center stock.
        // Any vanilla plank type is accepted; the withdrawn wood types are preserved for refunds.
        Map<String, Integer> required;
        if (plankCost) {
            if (!(level.getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity core)) return false;
            required = core.withdrawPlanks(towerCost(settlement));
            if (required.isEmpty()) return false;
        } else {
            required = requirements(toBuild);
            if (required.isEmpty() || !consumeMaterials(player.getInventory(), required)) return false;
        }

        Project project = new Project(UUID.randomUUID(), settlement.id, player.getUUID(), settlement.dimension,
            List.copyOf(toBuild), new LinkedHashMap<>(required), 0, false, "Building",
            structureType, structureAnchor.asLong(), platformY, structureBlocks);
        projects.put(project.id, project);
        setDirty();
        return true;
    }

    private static TowerPlan createTowerPlan(ServerLevel level, SettlementData.Settlement settlement,
                                             BlockPos anchor, boolean ballista) {
        final int platformY = anchor.getY() + 5;
        LinkedHashMap<Long, Placement> toBuild = new LinkedHashMap<>();
        LinkedHashMap<Long, Placement> ownedBlocks = new LinkedHashMap<>();

        // Four corner fence posts, four blocks high.
        for (int x : new int[]{-1, 1}) {
            for (int z : new int[]{-1, 1}) {
                for (int y = 1; y <= 4; y++) {
                    if (!addTowerBlock(level, settlement, anchor, toBuild, ownedBlocks,
                        anchor.offset(x, y, z), Blocks.OAK_FENCE.defaultBlockState())) return null;
                }
            }
        }

        // One simple center support column carries the ladder.
        for (int y = 1; y <= 4; y++) {
            if (!addTowerBlock(level, settlement, anchor, toBuild, ownedBlocks,
                anchor.offset(0, y, 0), Blocks.OAK_PLANKS.defaultBlockState())) return null;
        }

        // Ladder climbs one side of the center support and reaches the top deck.
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y = 1; y <= 5; y++) {
            if (!addTowerBlock(level, settlement, anchor, toBuild, ownedBlocks,
                anchor.offset(0, y, -1), ladder)) return null;
        }

        // A plain 3x3 top deck. The ballista's target mount occupies the center tile.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == -1) continue; // ladder exit
                BlockState state = ballista && x == 0 && z == 0
                    ? Blocks.TARGET.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
                if (!addTowerBlock(level, settlement, anchor, toBuild, ownedBlocks,
                    new BlockPos(anchor.getX() + x, platformY, anchor.getZ() + z), state)) return null;
            }
        }

        List<Placement> ordered = new ArrayList<>(toBuild.values());
        ordered.sort(Comparator.comparingInt((Placement p) -> BlockPos.of(p.pos()).getY())
            .thenComparingInt(p -> BlockPos.of(p.pos()).getZ())
            .thenComparingInt(p -> BlockPos.of(p.pos()).getX()));
        List<Placement> owned = new ArrayList<>(ownedBlocks.values());
        owned.sort(Comparator.comparingInt((Placement p) -> BlockPos.of(p.pos()).getY())
            .thenComparingInt(p -> BlockPos.of(p.pos()).getZ())
            .thenComparingInt(p -> BlockPos.of(p.pos()).getX()));
        return new TowerPlan(List.copyOf(ordered), List.copyOf(owned), platformY);
    }

    private static boolean addTowerBlock(ServerLevel level, SettlementData.Settlement settlement,
                                         BlockPos anchor, Map<Long, Placement> placements,
                                         Map<Long, Placement> ownedBlocks, BlockPos pos, BlockState state) {
        if (pos.equals(anchor) || !level.isInWorldBounds(pos) || !level.hasChunkAt(pos)
            || !SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                pos.getX(), pos.getZ(), settlement.territoryRadius())) return false;
        BlockState existing = level.getBlockState(pos);
        if (!existing.equals(state) && !existing.canBeReplaced()) return false;
        Placement planned = Placement.from(pos, state);
        if (!existing.equals(state)) {
            ownedBlocks.putIfAbsent(pos.asLong(), planned);
            placements.putIfAbsent(pos.asLong(), planned);
        }
        return placements.size() <= MAX_PLACEMENTS;
    }

    public boolean hasStructureProject(SettlementData.Settlement settlement, BlockPos anchor) {
        if (settlement == null || anchor == null) return false;
        return projects.values().stream().anyMatch(project -> project.settlement.equals(settlement.id)
            && !project.structureType.isEmpty() && project.structureAnchor == anchor.asLong());
    }

    private static String towerKey(ResourceLocation dimension, long anchor) {
        return dimension.toString() + "|" + anchor;
    }

    /**
     * Removes the tower owned by its permanent registration block. Only blocks
     * matching the tower's original planned block types are removed; additions
     * made outside the 3x3 footprint are untouched.
     */
    public boolean removeStructure(SettlementData.Settlement settlement, BlockPos anchor, MinecraftServer server) {
        if (settlement == null || anchor == null || server == null) return false;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, settlement.dimension));
        if (level == null) return false;

        Project pending = null;
        for (Project project : projects.values()) {
            if (project.settlement.equals(settlement.id) && !project.structureType.isEmpty()
                && project.structureAnchor == anchor.asLong()) {
                pending = project;
                break;
            }
        }

        String key = towerKey(settlement.dimension, anchor.asLong());
        List<Placement> owned = pending != null ? pending.structureBlocks : completedTowerBlocks.get(key);
        int platformY = pending != null && pending.platformY > 0
            ? pending.platformY : settlement.towerPlatformY(anchor);
        String type = pending != null ? pending.structureType : settlement.buildingTypeAt(anchor);
        if (owned == null || owned.isEmpty()) {
            owned = platformY >= anchor.getY() + 8
                ? legacyTowerBlocks(level, anchor, platformY, "ballista".equals(type)) : List.of();
        }

        if (!allTowerChunksLoaded(level, owned)) return false;
        if (pending != null && !refund(pending, server)) return false;
        removeTowerBlocks(level, owned);
        if (pending != null) {
            projects.remove(pending.id);
            notifyOwner(server, pending.owner, "Tower removed with its registration block. Unplaced materials were returned to the builder or dropped at the Town Center.");
        }
        completedTowerBlocks.remove(key);
        setDirty();
        return true;
    }

    private static boolean allTowerChunksLoaded(ServerLevel level, List<Placement> blocks) {
        for (Placement placement : blocks) {
            if (!level.hasChunkAt(BlockPos.of(placement.pos()))) return false;
        }
        return true;
    }

    private static void removeTowerBlocks(ServerLevel level, List<Placement> blocks) {
        for (Placement placement : blocks) {
            BlockPos pos = BlockPos.of(placement.pos());
            BlockState expected = placement.resolve();
            if (!level.hasChunkAt(pos) || expected.isAir()) continue;
            if (level.getBlockState(pos).getBlock() == expected.getBlock()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** Compatibility cleanup for towers made by 0.6.4 before tower block ownership was saved. */
    private static List<Placement> legacyTowerBlocks(ServerLevel level, BlockPos anchor,
                                                      int platformY, boolean ballista) {
        LinkedHashMap<Long, Placement> blocks = new LinkedHashMap<>();
        int[][] corners = {{-2,-2},{-2,2},{2,-2},{2,2}};
        for (int[] corner : corners) {
            int x = anchor.getX() + corner[0], z = anchor.getZ() + corner[1];
            int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            for (int y = groundY; y < platformY; y++) {
                addLegacyBlock(blocks, new BlockPos(x, y, z), Blocks.OAK_FENCE.defaultBlockState());
            }
        }
        for (int y = anchor.getY() + 1; y < platformY; y++) {
            addLegacyBlock(blocks, new BlockPos(anchor.getX(), y, anchor.getZ() - 1), Blocks.OAK_PLANKS.defaultBlockState());
            addLegacyBlock(blocks, new BlockPos(anchor.getX(), y, anchor.getZ() - 2),
                Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }
        int braceY = Math.min(platformY - 2, anchor.getY() + 4);
        for (int i = -1; i <= 1; i++) {
            addLegacyBlock(blocks, anchor.offset(i, braceY - anchor.getY(), -2), Blocks.OAK_FENCE.defaultBlockState());
            addLegacyBlock(blocks, anchor.offset(i, braceY - anchor.getY(), 2), Blocks.OAK_FENCE.defaultBlockState());
            addLegacyBlock(blocks, anchor.offset(-2, braceY - anchor.getY(), i), Blocks.OAK_FENCE.defaultBlockState());
            addLegacyBlock(blocks, anchor.offset(2, braceY - anchor.getY(), i), Blocks.OAK_FENCE.defaultBlockState());
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (x == 0 && z == -2) continue;
                addLegacyBlock(blocks, new BlockPos(anchor.getX() + x, platformY, anchor.getZ() + z),
                    Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) != 2 && Math.abs(z) != 2) continue;
                if (x == 0 && z == -2) continue;
                addLegacyBlock(blocks, new BlockPos(anchor.getX() + x, platformY + 1, anchor.getZ() + z),
                    Blocks.OAK_FENCE.defaultBlockState());
            }
        }
        if (ballista) {
            addLegacyBlock(blocks, new BlockPos(anchor.getX(), platformY + 1, anchor.getZ()), Blocks.IRON_BLOCK.defaultBlockState());
            addLegacyBlock(blocks, new BlockPos(anchor.getX(), platformY + 2, anchor.getZ()), Blocks.TARGET.defaultBlockState());
            for (int x : new int[]{-1, 1}) {
                addLegacyBlock(blocks, new BlockPos(anchor.getX() + x, platformY + 1, anchor.getZ()), Blocks.IRON_BARS.defaultBlockState());
            }
        }
        return List.copyOf(blocks.values());
    }

    private static void addLegacyBlock(Map<Long, Placement> blocks, BlockPos pos, BlockState state) {
        blocks.putIfAbsent(pos.asLong(), Placement.from(pos, state));
    }

    /** Retained for callers from older builds. */
    public boolean cancelStructure(SettlementData.Settlement settlement, BlockPos anchor, MinecraftServer server) {
        return removeStructure(settlement, anchor, server);
    }

    private record TowerPlan(List<Placement> placements, List<Placement> structureBlocks, int platformY) {}


    public boolean resume(SettlementData.Settlement settlement) {
        if (settlement == null) return false;
        for (Project project : projects.values()) {
            if (project.settlement.equals(settlement.id)) {
                project.paused = false;
                project.pauseReason = "Building";
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean hasProject(SettlementData.Settlement settlement) {
        return settlement != null && projects.values().stream().anyMatch(project -> project.settlement.equals(settlement.id));
    }

    public boolean cancel(SettlementData.Settlement settlement, MinecraftServer server) {
        if (settlement == null) return false;
        Iterator<Project> iterator = projects.values().iterator();
        while (iterator.hasNext()) {
            Project project = iterator.next();
            if (!project.settlement.equals(settlement.id)) continue;
            if (!refund(project, server)) return false;
            iterator.remove();
            setDirty();
            return true;
        }
        return false;
    }

    public String status(SettlementData.Settlement settlement) {
        if (settlement == null) return "No settlement selected.";
        for (Project project : projects.values()) {
            if (!project.settlement.equals(settlement.id)) continue;
            return (project.paused ? "Blueprint construction paused (" + project.pauseReason + "): "
                : (!project.pauseReason.equals("Building") ? "Blueprint construction " + project.pauseReason + ": "
                : "Blueprint construction: ")) + project.index + "/" + project.placements.size() + " blocks.";
        }
        return "No active blueprint construction project.";
    }

    public void tick(MinecraftServer server) {
        if (++tickCounter % BUILD_INTERVAL_TICKS != 0 || projects.isEmpty()) return;
        SettlementData settlements = SettlementData.get(server);
        Iterator<Project> iterator = projects.values().iterator();
        while (iterator.hasNext()) {
            Project project = iterator.next();
            if (project.paused) continue;
            SettlementData.Settlement settlement = settlements.get(project.settlement);
            if (settlement == null) {
                project.paused = true;
                project.pauseReason = "settlement data unavailable";
                setDirty();
                continue;
            }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, project.dimension));
            if (level == null) continue;
            if (!level.hasChunkAt(settlement.center)) {
                project.pauseReason = "waiting for the Town Center chunk";
                continue;
            }
            if (!level.getBlockState(settlement.center).is(SettlementBlocks.CORE.get())) {
                project.paused = true;
                project.pauseReason = "Town Center unavailable";
                notifyOwner(server, project.owner, "Construction paused: the Town Center is missing.");
                setDirty();
                continue;
            }
            if (project.pauseReason.startsWith("waiting for")) project.pauseReason = "Building";
            if (project.index >= project.placements.size()) {
                if (!project.structureType.isEmpty()) {
                    completedTowerBlocks.put(towerKey(project.dimension, project.structureAnchor),
                        List.copyOf(project.structureBlocks));
                    BuildingRequirements.refreshNearby(level, BlockPos.of(project.structureAnchor), settlements);
                    SettlementNetworking.sendTownCenterToMembers(server, settlement);
                    notifyOwner(server, project.owner, (project.structureType.equals("ballista") ? "Ballista tower" : "Watchtower")
                        + " scaffold completed for " + settlement.name + ". You can now build around and above it.");
                } else {
                    notifyOwner(server, project.owner, "Blueprint construction completed for " + settlement.name + ".");
                }
                iterator.remove();
                setDirty();
                continue;
            }

            Placement placement = project.placements.get(project.index);
            BlockPos pos = BlockPos.of(placement.pos);
            if (!level.hasChunkAt(pos)) {
                project.pauseReason = "waiting for an unloaded chunk";
                continue;
            }
            if (project.pauseReason.equals("waiting for an unloaded chunk")) project.pauseReason = "Building";
            BlockState desired = placement.resolve();
            if (desired.isAir()) {
                project.paused = true;
                project.pauseReason = "a blueprint block is no longer registered";
                notifyOwner(server, project.owner, "Construction paused: a blueprint block is missing from the installed mods.");
                setDirty();
                continue;
            }
            BlockState existing = level.getBlockState(pos);
            String itemId = placement.itemId();
            String reservedItemId = project.structureType.isEmpty() ? itemId : firstReservedPlank(project.reservedMaterials);
            if (existing.equals(desired)) {
                if(project.structureType.isEmpty()) {
                    refundProjectOne(project, server, level, settlement.center, reservedItemId);
                    decrement(project.reservedMaterials, reservedItemId);
                }
                project.index++;
            } else if (!existing.canBeReplaced()) {
                project.paused = true;
                project.pauseReason = "obstruction at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                notifyOwner(server, project.owner, "Construction paused by an obstruction at "
                    + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                    + ". Clear it and select Resume construction in the Town Center Buildings tab.");
                setDirty();
                continue;
            } else if (level.setBlock(pos, desired, 3)) {
                decrement(project.reservedMaterials, reservedItemId);
                project.index++;
            } else {
                project.paused = true;
                project.pauseReason = "block placement was rejected";
                notifyOwner(server, project.owner, "Construction paused: Minecraft rejected a block placement.");
                setDirty();
                continue;
            }

            if (project.index >= project.placements.size()) {
                if (!project.structureType.isEmpty()) {
                    completedTowerBlocks.put(towerKey(project.dimension, project.structureAnchor),
                        List.copyOf(project.structureBlocks));
                    BlockPos anchor = BlockPos.of(project.structureAnchor);
                    BuildingRequirements.refreshNearby(level, anchor, settlements);
                    SettlementNetworking.sendTownCenterToMembers(server, settlement);
                    notifyOwner(server, project.owner, (project.structureType.equals("ballista") ? "Ballista tower" : "Watchtower")
                        + " scaffold completed for " + settlement.name + ". You can now build around and above it.");
                } else {
                    notifyOwner(server, project.owner, "Blueprint construction completed for " + settlement.name + ".");
                }
                iterator.remove();
            }
            setDirty();
        }
    }

    private static String firstReservedPlank(Map<String, Integer> materials) {
        for (Map.Entry<String, Integer> entry : materials.entrySet()) {
            if (entry.getValue() <= 0) continue;
            try {
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));
                if (item != Items.AIR && new ItemStack(item).is(ItemTags.PLANKS)) return entry.getKey();
            } catch (RuntimeException ignored) {
                // Skip stale or invalid item identifiers in an older saved project.
            }
        }
        return "minecraft:oak_planks";
    }

    private static void decrement(Map<String, Integer> materials, String itemId) {
        int amount = materials.getOrDefault(itemId, 0);
        if (amount <= 1) materials.remove(itemId);
        else materials.put(itemId, amount - 1);
    }

    private static void refundOne(UUID owner, MinecraftServer server, ServerLevel level, BlockPos corePos, String itemId) {
        returnMaterials(owner, server, level, corePos, Map.of(itemId, 1));
    }

    private static void refundProjectOne(Project project, MinecraftServer server, ServerLevel level,
                                         BlockPos corePos, String itemId) {
        Map<String, Integer> one = Map.of(itemId, 1);
        if (project.structureType.isEmpty()) {
            returnMaterials(project.owner, server, level, corePos, one);
            return;
        }
        if (level.getBlockEntity(corePos) instanceof SettlementCoreBlockEntity core) {
            dropOverflow(level, corePos, core.depositMaterials(one));
        } else {
            dropOverflow(level, corePos, one);
        }
    }

    private static boolean refund(Project project, MinecraftServer server) {
        if (project.reservedMaterials.isEmpty()) return true;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, project.dimension));
        if (level == null) return false;
        SettlementData.Settlement settlement = SettlementData.get(server).get(project.settlement);
        BlockPos corePos = settlement == null ? BlockPos.ZERO : settlement.center;
        if (!level.hasChunkAt(corePos)) return false;
        Map<String, Integer> remaining = Map.copyOf(project.reservedMaterials);
        if (!project.structureType.isEmpty()) {
            if (!(level.getBlockEntity(corePos) instanceof SettlementCoreBlockEntity core)) return false;
            dropOverflow(level, corePos, core.depositMaterials(remaining));
        } else {
            returnMaterials(project.owner, server, level, corePos, remaining);
        }
        project.reservedMaterials.clear();
        return true;
    }

    private static void returnMaterials(UUID ownerId, MinecraftServer server, ServerLevel level,
                                        BlockPos pos, Map<String, Integer> materials) {
        ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
        Map<String, Integer> overflow = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : materials.entrySet()) {
            Item item;
            try { item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey())); }
            catch (RuntimeException ignored) { continue; }
            if (item == Items.AIR || entry.getValue() <= 0) continue;
            int remaining = entry.getValue();
            while (remaining > 0) {
                int count = Math.min(remaining, item.getDefaultMaxStackSize());
                ItemStack stack = new ItemStack(item, count);
                if (owner == null || !owner.getInventory().add(stack)) {
                    overflow.merge(entry.getKey(), stack.getCount(), Integer::sum);
                }
                remaining -= count;
            }
        }
        if (owner != null) owner.getInventory().setChanged();
        dropOverflow(level, pos, overflow);
    }

    public static int available(Inventory inventory, String itemId) {
        Item item;
        try { item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId)); }
        catch (RuntimeException ignored) { return 0; }
        if (item == Items.AIR) return 0;
        int total = 0;
        for (ItemStack stack : inventory.items) if (stack.is(item)) total += stack.getCount();
        for (ItemStack stack : inventory.offhand) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    public static boolean hasMaterials(Inventory inventory, Map<String, Integer> required) {
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            if (available(inventory, entry.getKey()) < entry.getValue()) return false;
        }
        return true;
    }

    public static boolean consumeMaterials(Inventory inventory, Map<String, Integer> required) {
        if (!hasMaterials(inventory, required)) return false;
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            Item item;
            try { item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey())); }
            catch (RuntimeException ignored) { return false; }
            int remaining = entry.getValue();
            for (ItemStack stack : inventory.items) {
                if (remaining <= 0) break;
                if (!stack.is(item)) continue;
                int used = Math.min(remaining, stack.getCount());
                stack.shrink(used);
                remaining -= used;
            }
            for (ItemStack stack : inventory.offhand) {
                if (remaining <= 0) break;
                if (!stack.is(item)) continue;
                int used = Math.min(remaining, stack.getCount());
                stack.shrink(used);
                remaining -= used;
            }
        }
        inventory.setChanged();
        return true;
    }

    private static void dropOverflow(ServerLevel level, BlockPos pos, Map<String, Integer> overflow) {
        for (Map.Entry<String, Integer> entry : overflow.entrySet()) {
            Item item;
            try {
                item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));
            } catch (RuntimeException ignored) {
                continue;
            }
            if (item == Items.AIR || entry.getValue() <= 0) continue;
            int remaining = entry.getValue();
            while (remaining > 0) {
                int count = Math.min(remaining, item.getDefaultMaxStackSize());
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 1.2D,
                    pos.getZ() + 0.5D, new ItemStack(item, count)));
                remaining -= count;
            }
        }
    }

    private static void notifyOwner(MinecraftServer server, UUID owner, String message) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) player.sendSystemMessage(Component.literal("[Settlement Construction] " + message));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Project project : projects.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", project.id);
            t.putUUID("settlement", project.settlement);
            t.putUUID("owner", project.owner);
            t.putString("dimension", project.dimension.toString());
            t.putInt("index", project.index);
            t.putBoolean("paused", project.paused);
            t.putString("pauseReason", project.pauseReason);
            t.putString("structureType", project.structureType);
            t.putLong("structureAnchor", project.structureAnchor);
            t.putInt("platformY", project.platformY);
            ListTag structureBlocks = new ListTag();
            for (Placement placement : project.structureBlocks) structureBlocks.add(placement.save());
            t.put("structureBlocks", structureBlocks);
            ListTag placements = new ListTag();
            for (Placement placement : project.placements) placements.add(placement.save());
            t.put("placements", placements);
            ListTag reserved = new ListTag();
            for (Map.Entry<String, Integer> entry : project.reservedMaterials.entrySet()) {
                CompoundTag item = new CompoundTag();
                item.putString("id", entry.getKey());
                item.putInt("count", entry.getValue());
                reserved.add(item);
            }
            t.put("reserved", reserved);
            list.add(t);
        }
        tag.put("projects", list);
        ListTag towers = new ListTag();
        for (Map.Entry<String, List<Placement>> entry : completedTowerBlocks.entrySet()) {
            CompoundTag tower = new CompoundTag();
            tower.putString("key", entry.getKey());
            ListTag blocks = new ListTag();
            for (Placement placement : entry.getValue()) blocks.add(placement.save());
            tower.put("blocks", blocks);
            towers.add(tower);
        }
        tag.put("completedTowers", towers);
        return tag;
    }

    public static SettlementBlueprintConstructionData load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementBlueprintConstructionData data = new SettlementBlueprintConstructionData();
        ListTag list = tag.getList("projects", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            List<Placement> placements = new ArrayList<>();
            ListTag placementTags = t.getList("placements", Tag.TAG_COMPOUND);
            for (int j = 0; j < placementTags.size(); j++) placements.add(Placement.load(placementTags.getCompound(j)));
            Map<String, Integer> reserved = new LinkedHashMap<>();
            ListTag reservedTags = t.getList("reserved", Tag.TAG_COMPOUND);
            for (int j = 0; j < reservedTags.size(); j++) {
                CompoundTag item = reservedTags.getCompound(j);
                if (item.getInt("count") > 0) reserved.put(item.getString("id"), item.getInt("count"));
            }
            Project project = new Project(t.getUUID("id"), t.getUUID("settlement"), t.getUUID("owner"),
                ResourceLocation.parse(t.getString("dimension")), List.copyOf(placements), reserved,
                Math.max(0, Math.min(placements.size(), t.getInt("index"))), t.getBoolean("paused"),
                t.getString("pauseReason"), t.getString("structureType"),
                t.getLong("structureAnchor"), t.contains("platformY") ? t.getInt("platformY") : -1,
                loadPlacements(t.getList("structureBlocks", Tag.TAG_COMPOUND)));
            data.projects.put(project.id, project);
        }
        ListTag towers = tag.getList("completedTowers", Tag.TAG_COMPOUND);
        for (int i = 0; i < towers.size(); i++) {
            CompoundTag tower = towers.getCompound(i);
            data.completedTowerBlocks.put(tower.getString("key"),
                loadPlacements(tower.getList("blocks", Tag.TAG_COMPOUND)));
        }
        return data;
    }

    private static List<Placement> loadPlacements(ListTag tags) {
        List<Placement> placements = new ArrayList<>();
        for (int i = 0; i < tags.size(); i++) placements.add(Placement.load(tags.getCompound(i)));
        return List.copyOf(placements);
    }

    public record Placement(long pos, String blockId, Map<String, String> properties) {
        static Placement from(BlockPos pos, BlockState state) {
            Map<String, String> properties = new LinkedHashMap<>();
            for (net.minecraft.world.level.block.state.properties.Property<?> property : state.getProperties()) {
                properties.put(property.getName(), propertyValueUnchecked(state, property));
            }
            return new Placement(pos.asLong(), BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                Map.copyOf(properties));
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        private static String propertyValueUnchecked(BlockState state,
            net.minecraft.world.level.block.state.properties.Property property) {
            return property.getName((Comparable) state.getValue(property));
        }

        BlockState resolve() {
            return SettlementBlueprintData.resolveState(blockId, properties, Rotation.NONE);
        }

        String itemId() {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(blockId));
            return BuiltInRegistries.ITEM.getKey(block.asItem()).toString();
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", pos);
            tag.putString("block", blockId);
            CompoundTag props = new CompoundTag();
            for (Map.Entry<String, String> entry : properties.entrySet()) props.putString(entry.getKey(), entry.getValue());
            tag.put("properties", props);
            return tag;
        }

        static Placement load(CompoundTag tag) {
            Map<String, String> properties = new LinkedHashMap<>();
            CompoundTag props = tag.getCompound("properties");
            for (String key : props.getAllKeys()) properties.put(key, props.getString(key));
            return new Placement(tag.getLong("pos"), tag.getString("block"), Map.copyOf(properties));
        }
    }

    private static final class Project {
        final UUID id;
        final UUID settlement;
        final UUID owner;
        final ResourceLocation dimension;
        final List<Placement> placements;
        final Map<String, Integer> reservedMaterials;
        int index;
        boolean paused;
        String pauseReason;
        final String structureType;
        final long structureAnchor;
        final int platformY;
        final List<Placement> structureBlocks;

        Project(UUID id, UUID settlement, UUID owner, ResourceLocation dimension, List<Placement> placements,
                Map<String, Integer> reservedMaterials, int index, boolean paused, String pauseReason,
                String structureType, long structureAnchor, int platformY, List<Placement> structureBlocks) {
            this.id = id;
            this.settlement = settlement;
            this.owner = owner;
            this.dimension = dimension;
            this.placements = placements;
            this.reservedMaterials = reservedMaterials;
            this.index = index;
            this.paused = paused;
            this.pauseReason = pauseReason == null || pauseReason.isBlank() ? "Building" : pauseReason;
            this.structureType = structureType == null ? "" : structureType;
            this.structureAnchor = structureAnchor;
            this.platformY = platformY;
            this.structureBlocks = structureBlocks == null ? List.of() : List.copyOf(structureBlocks);
        }
    }
}
