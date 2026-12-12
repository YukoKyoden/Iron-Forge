package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

public final class SettlementBlueprintConstructionData extends SavedData {
    private static final String DATA_NAME = "vigorous_handshake_blueprint_projects";
    private static final int MAX_PROJECTS = 8;
    private static final int MAX_PLACEMENTS = 12000;
    private static final int BUILD_INTERVAL_TICKS = 10;
    private final Map<UUID, Project> projects = new LinkedHashMap<>();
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
                pos.getX(), pos.getZ(), settlement.tier().radius)) return List.of();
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
                    pos.getX(), pos.getZ(), settlement.tier().radius)) return List.of();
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
        if (player == null || settlement == null || requested == null || requested.isEmpty()
            || requested.size() > MAX_PLACEMENTS || projects.size() >= MAX_PROJECTS
            || projects.values().stream().anyMatch(p -> p.settlement.equals(settlement.id))
            || !SettlementData.get(player.server).canManage(settlement, player.getUUID())) return false;

        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(settlement.dimension)) return false;
        if (!level.hasChunkAt(settlement.center)
            || !level.getBlockState(settlement.center).is(SettlementBlocks.CORE.get())
            || !(level.getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity core)) return false;

        List<Placement> toBuild = new ArrayList<>();
        for (Placement placement : requested) {
            BlockPos pos = BlockPos.of(placement.pos);
            if (!SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                pos.getX(), pos.getZ(), settlement.tier().radius) || !level.isInWorldBounds(pos)
                || !level.hasChunkAt(pos)) return false;
            BlockState desired = placement.resolve();
            if (desired.isAir()) return false;
            if (level.hasChunkAt(pos)) {
                BlockState existing = level.getBlockState(pos);
                if (existing.equals(desired)) continue;
                if (!existing.canBeReplaced()) return false;
            }
            toBuild.add(placement);
        }
        if (toBuild.isEmpty()) return false;
        Map<String, Integer> required = requirements(toBuild);
        if (required.isEmpty() || !core.withdrawMaterials(required)) return false;

        Project project = new Project(UUID.randomUUID(), settlement.id, player.getUUID(), settlement.dimension,
            List.copyOf(toBuild), new LinkedHashMap<>(required), 0, false, "Building");
        projects.put(project.id, project);
        setDirty();
        return true;
    }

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
            if (!(level.getBlockEntity(settlement.center) instanceof SettlementCoreBlockEntity core)) {
                project.paused = true;
                project.pauseReason = "Town Center vault unavailable";
                notifyOwner(server, project.owner, "Construction paused: the Town Center vault is unavailable.");
                setDirty();
                continue;
            }
            if (project.pauseReason.startsWith("waiting for")) project.pauseReason = "Building";
            if (project.index >= project.placements.size()) {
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
            if (existing.equals(desired)) {
                refundOne(core, level, settlement.center, itemId);
                decrement(project.reservedMaterials, itemId);
                project.index++;
            } else if (!existing.canBeReplaced()) {
                project.paused = true;
                project.pauseReason = "obstruction at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
                notifyOwner(server, project.owner, "Construction paused by an obstruction at "
                    + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                    + ". Clear it and use /settlement wall resume.");
                setDirty();
                continue;
            } else if (level.setBlock(pos, desired, 3)) {
                decrement(project.reservedMaterials, itemId);
                project.index++;
            } else {
                project.paused = true;
                project.pauseReason = "block placement was rejected";
                notifyOwner(server, project.owner, "Construction paused: Minecraft rejected a block placement.");
                setDirty();
                continue;
            }

            if (project.index >= project.placements.size()) {
                iterator.remove();
                notifyOwner(server, project.owner, "Blueprint wall construction completed for " + settlement.name + ".");
            }
            setDirty();
        }
    }

    private static void decrement(Map<String, Integer> materials, String itemId) {
        int amount = materials.getOrDefault(itemId, 0);
        if (amount <= 1) materials.remove(itemId);
        else materials.put(itemId, amount - 1);
    }

    private static void refundOne(SettlementCoreBlockEntity core, ServerLevel level, BlockPos corePos, String itemId) {
        Map<String, Integer> overflow = core.depositMaterials(Map.of(itemId, 1));
        dropOverflow(level, corePos, overflow);
    }

    private static boolean refund(Project project, MinecraftServer server) {
        if (project.reservedMaterials.isEmpty()) return true;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, project.dimension));
        if (level == null) return false;
        SettlementData.Settlement settlement = SettlementData.get(server).get(project.settlement);
        BlockPos corePos = settlement == null ? BlockPos.ZERO : settlement.center;
        if (!level.hasChunkAt(corePos)) return false;
        Map<String, Integer> overflow = Map.copyOf(project.reservedMaterials);
        if (level.getBlockEntity(corePos) instanceof SettlementCoreBlockEntity core) {
            overflow = core.depositMaterials(overflow);
        }
        dropOverflow(level, corePos, overflow);
        project.reservedMaterials.clear();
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
                t.getString("pauseReason"));
            data.projects.put(project.id, project);
        }
        return data;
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

        Project(UUID id, UUID settlement, UUID owner, ResourceLocation dimension, List<Placement> placements,
                Map<String, Integer> reservedMaterials, int index, boolean paused, String pauseReason) {
            this.id = id;
            this.settlement = settlement;
            this.owner = owner;
            this.dimension = dimension;
            this.placements = placements;
            this.reservedMaterials = reservedMaterials;
            this.index = index;
            this.paused = paused;
            this.pauseReason = pauseReason == null || pauseReason.isBlank() ? "Building" : pauseReason;
        }
    }
}
