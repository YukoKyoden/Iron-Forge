package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.Rotation;

public final class SettlementBlueprintData extends SavedData {
    private static final String DATA_NAME = "vigorous_handshake_blueprints";
    public static final int MAX_BLUEPRINTS_PER_SETTLEMENT = 24;
    public static final int MAX_AXIS_SIZE = 32;
    public static final int MAX_BLOCKS = 4096;
    private final Map<UUID, LinkedHashMap<String, Blueprint>> blueprints = new LinkedHashMap<>();

    public static SettlementBlueprintData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SettlementBlueprintData::new, SettlementBlueprintData::load), DATA_NAME);
    }

    public Blueprint capture(ServerPlayer player, SettlementData.Settlement settlement,
                             String requestedName, BlockPos first, BlockPos second) {
        if (settlement == null || first == null || second == null
            || !settlement.dimension.equals(player.level().dimension().location())) return null;
        String name = requestedName == null ? "" : requestedName.trim();
        if (!name.matches("[A-Za-z0-9_-]{1,24}")) return null;

        int minX = Math.min(first.getX(), second.getX());
        int minY = Math.min(first.getY(), second.getY());
        int minZ = Math.min(first.getZ(), second.getZ());
        int sizeX = Math.abs(first.getX() - second.getX()) + 1;
        int sizeY = Math.abs(first.getY() - second.getY()) + 1;
        int sizeZ = Math.abs(first.getZ() - second.getZ()) + 1;
        if (sizeX > MAX_AXIS_SIZE || sizeY > MAX_AXIS_SIZE || sizeZ > MAX_AXIS_SIZE
            || (long) sizeX * sizeY * sizeZ > 32768L) return null;

        String key = name.toLowerCase(Locale.ROOT);
        LinkedHashMap<String, Blueprint> owned = blueprints.computeIfAbsent(settlement.id, ignored -> new LinkedHashMap<>());
        if (!owned.containsKey(key) && owned.size() >= MAX_BLUEPRINTS_PER_SETTLEMENT) return null;

        ServerLevel level = player.serverLevel();
        List<BlockEntry> entries = new ArrayList<>();
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                BlockPos column = new BlockPos(minX + x, minY, minZ + z);
                if (!SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                    column.getX(), column.getZ(), settlement.territoryRadius())) return null;
                for (int y = 0; y < sizeY; y++) {
                    BlockPos samplePos = new BlockPos(minX + x, minY + y, minZ + z);
                    if (!level.hasChunkAt(samplePos)) return null;
                    BlockState state = level.getBlockState(samplePos);
                    if (state.isAir() || state.hasBlockEntity() || state.getBlock().asItem() == Items.AIR) continue;
                    entries.add(BlockEntry.from(x, y, z, state));
                    if (entries.size() > MAX_BLOCKS) return null;
                }
            }
        }
        if (entries.isEmpty()) return null;

        boolean alongX = sizeX >= sizeZ;
        Blueprint blueprint = new Blueprint(name, sizeX, sizeY, sizeZ, alongX, List.copyOf(entries));
        owned.put(key, blueprint);
        setDirty();
        player.sendSystemMessage(Component.literal("Blueprint '" + name + "' captured: "
            + entries.size() + " blocks, " + sizeX + " x " + sizeY + " x " + sizeZ
            + ". Containers and block-entity blocks are excluded to protect inventories and avoid copying machine data."));
        return blueprint;
    }

    public Blueprint get(UUID settlement, String name) {
        if (settlement == null || name == null) return null;
        Map<String, Blueprint> owned = blueprints.get(settlement);
        return owned == null ? null : owned.get(name.toLowerCase(Locale.ROOT));
    }

    public List<String> names(UUID settlement) {
        Map<String, Blueprint> owned = blueprints.get(settlement);
        if (owned == null) return List.of();
        return owned.values().stream().map(Blueprint::name).toList();
    }

    public boolean delete(UUID settlement, String name) {
        Map<String, Blueprint> owned = blueprints.get(settlement);
        if (owned == null || name == null) return false;
        boolean removed = owned.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (owned.isEmpty()) blueprints.remove(settlement);
        if (removed) setDirty();
        return removed;
    }

    public boolean rename(UUID settlement, String oldName, String newName) {
        Map<String, Blueprint> owned = blueprints.get(settlement);
        if (owned == null || oldName == null || newName == null) return false;
        String clean = newName.trim();
        if (!clean.matches("[A-Za-z0-9_-]{1,24}")) return false;
        String oldKey = oldName.toLowerCase(Locale.ROOT);
        String newKey = clean.toLowerCase(Locale.ROOT);
        Blueprint previous = owned.get(oldKey);
        if (previous == null || (!oldKey.equals(newKey) && owned.containsKey(newKey))) return false;
        owned.remove(oldKey);
        owned.put(newKey, new Blueprint(clean, previous.sizeX(), previous.sizeY(), previous.sizeZ(),
            previous.alongX(), previous.blocks()));
        setDirty();
        return true;
    }

    public void remove(UUID settlement) {
        if (blueprints.remove(settlement) != null) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag settlements = new ListTag();
        for (Map.Entry<UUID, LinkedHashMap<String, Blueprint>> settlementEntry : blueprints.entrySet()) {
            CompoundTag settlementTag = new CompoundTag();
            settlementTag.putUUID("settlement", settlementEntry.getKey());
            ListTag list = new ListTag();
            for (Blueprint blueprint : settlementEntry.getValue().values()) {
                CompoundTag b = new CompoundTag();
                b.putString("name", blueprint.name);
                b.putInt("sizeX", blueprint.sizeX);
                b.putInt("sizeY", blueprint.sizeY);
                b.putInt("sizeZ", blueprint.sizeZ);
                b.putBoolean("alongX", blueprint.alongX);
                ListTag blocks = new ListTag();
                for (BlockEntry entry : blueprint.blocks) blocks.add(entry.save());
                b.put("blocks", blocks);
                list.add(b);
            }
            settlementTag.put("blueprints", list);
            settlements.add(settlementTag);
        }
        tag.put("settlements", settlements);
        return tag;
    }

    public static SettlementBlueprintData load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementBlueprintData data = new SettlementBlueprintData();
        ListTag settlements = tag.getList("settlements", Tag.TAG_COMPOUND);
        for (int i = 0; i < settlements.size(); i++) {
            CompoundTag settlementTag = settlements.getCompound(i);
            UUID id = settlementTag.getUUID("settlement");
            LinkedHashMap<String, Blueprint> owned = new LinkedHashMap<>();
            ListTag list = settlementTag.getList("blueprints", Tag.TAG_COMPOUND);
            for (int j = 0; j < list.size(); j++) {
                CompoundTag b = list.getCompound(j);
                ListTag blocksTag = b.getList("blocks", Tag.TAG_COMPOUND);
                List<BlockEntry> blocks = new ArrayList<>();
                for (int k = 0; k < blocksTag.size(); k++) blocks.add(BlockEntry.load(blocksTag.getCompound(k)));
                String name = b.getString("name");
                Blueprint blueprint = new Blueprint(name, b.getInt("sizeX"), b.getInt("sizeY"),
                    b.getInt("sizeZ"), b.getBoolean("alongX"), List.copyOf(blocks));
                owned.put(name.toLowerCase(Locale.ROOT), blueprint);
            }
            if (!owned.isEmpty()) data.blueprints.put(id, owned);
        }
        return data;
    }

    public static BlockState resolveState(String blockId, Map<String, String> properties, Rotation rotation) {
        Block block;
        try {
            block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(blockId));
        } catch (RuntimeException ignored) {
            return Blocks.AIR.defaultBlockState();
        }
        if (block == Blocks.AIR) return Blocks.AIR.defaultBlockState();
        BlockState state = block.defaultBlockState();
        for (Map.Entry<String, String> propertyEntry : properties.entrySet()) {
            Property<?> property = block.getStateDefinition().getProperty(propertyEntry.getKey());
            if (property != null) state = applyProperty(state, property, propertyEntry.getValue());
        }
        return state.rotate(rotation);
    }

    private static <T extends Comparable<T>> BlockState applyProperty(
        BlockState state, Property<T> property, String valueName) {
        Optional<T> value = property.getValue(valueName);
        return value.map(v -> state.setValue(property, v)).orElse(state);
    }

    private static <T extends Comparable<T>> String propertyValue(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    public record Blueprint(String name, int sizeX, int sizeY, int sizeZ, boolean alongX, List<BlockEntry> blocks) {
        public int length() { return alongX ? sizeX : sizeZ; }
        public int width() { return alongX ? sizeZ : sizeX; }
    }

    public record BlockEntry(int x, int y, int z, String blockId, Map<String, String> properties) {
        static BlockEntry from(int x, int y, int z, BlockState state) {
            Map<String, String> properties = new LinkedHashMap<>();
            for (Property<?> property : state.getProperties()) {
                properties.put(property.getName(), propertyValueUnchecked(state, property));
            }
            return new BlockEntry(x, y, z,
                BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), Map.copyOf(properties));
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        private static String propertyValueUnchecked(BlockState state, Property property) {
            return property.getName((Comparable) state.getValue(property));
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("x", x); tag.putInt("y", y); tag.putInt("z", z);
            tag.putString("block", blockId);
            CompoundTag props = new CompoundTag();
            for (Map.Entry<String, String> entry : properties.entrySet()) props.putString(entry.getKey(), entry.getValue());
            tag.put("properties", props);
            return tag;
        }

        static BlockEntry load(CompoundTag tag) {
            Map<String, String> properties = new LinkedHashMap<>();
            CompoundTag props = tag.getCompound("properties");
            for (String key : props.getAllKeys()) properties.put(key, props.getString(key));
            return new BlockEntry(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"),
                tag.getString("block"), Map.copyOf(properties));
        }
    }
}
