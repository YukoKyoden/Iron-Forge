package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;

public final class SettlementConstructionData extends SavedData {
    private static final String DATA_NAME = "vigorous_handshake_construction";
    private static final String PLAYER_KEY = "settlement_system_wall";
    private static final int MAX_LENGTH = 96;
    private static final int MAX_HEIGHT = 8;
    private final Map<UUID, Project> projects = new LinkedHashMap<>();
    private int tickCounter;

    public static SettlementConstructionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SettlementConstructionData::new, SettlementConstructionData::load), DATA_NAME);
    }

    public static void select(ServerPlayer player, BlockPos pos, boolean second) {
        CompoundTag tag = player.getPersistentData().getCompound(PLAYER_KEY);
        if (!second) tag.remove("pos2");
        tag.putLong(second ? "pos2" : "pos1", pos.asLong());
        tag.putString("dimension", player.level().dimension().location().toString());
        player.getPersistentData().put(PLAYER_KEY, tag);
        BlockPos first = selection(player, false);
        BlockPos last = selection(player, true);
        if (!second) {
            player.displayClientMessage(Component.literal("First corner selected. Sneak + right-click the opposite corner."), true);
        } else if (first != null && last != null) {
            int sx = Math.abs(first.getX() - last.getX()) + 1;
            int sy = Math.abs(first.getY() - last.getY()) + 1;
            int sz = Math.abs(first.getZ() - last.getZ()) + 1;
            player.displayClientMessage(Component.literal("Selection ready: " + sx + " × " + sy + " × " + sz
                + ". Press B to save it in the Blueprint Workshop."), true);
        }
    }

    public static BlockPos selection(ServerPlayer player, boolean second) {
        CompoundTag tag = player.getPersistentData().getCompound(PLAYER_KEY);
        String dim = tag.getString("dimension");
        if (!player.level().dimension().location().toString().equals(dim)) return null;
        String key = second ? "pos2" : "pos1";
        return tag.contains(key) ? BlockPos.of(tag.getLong(key)) : null;
    }

    public static void clearSelection(ServerPlayer player) {
        player.getPersistentData().remove(PLAYER_KEY);
    }

    public static List<BlockPos> plan(BlockPos start, BlockPos end, int height, String style,
                                      Collection<BlockPos> gatehouses) {
        if (start == null || end == null || height < 2 || height > MAX_HEIGHT) return List.of();
        if (style.equals("stone") && height < 3) return List.of();
        if (style.equals("fortified") && height < 4) return List.of();
        List<BlockPos> line = new ArrayList<>();
        int dx = end.getX() - start.getX(), dz = end.getZ() - start.getZ();
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        if (steps < 1 || steps > MAX_LENGTH) return List.of();
        Set<Long> gates = new HashSet<>();
        for (BlockPos gate : gatehouses) gates.add(gate.asLong());
        List<BlockPos> result = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            double t = i / (double)steps;
            int x = (int)Math.round(start.getX() + dx * t);
            int z = (int)Math.round(start.getZ() + dz * t);
            BlockPos base = new BlockPos(x, Math.min(start.getY(), end.getY()), z);
            line.add(base);
            for (int y = 0; y < height; y++) {
                if (style.equals("stone") && y == height - 1 && i % 2 == 1) continue;
                if (style.equals("fortified") && y == height - 1 && i % 4 != 0) continue;
                BlockPos pos = base.above(y);
                boolean doorway = false;
                for (BlockPos gate : gatehouses) {
                    if (gate.getX() == x && gate.getZ() == z
                        && pos.getY() >= gate.getY() && pos.getY() <= gate.getY() + 2) {
                        doorway = true;
                        break;
                    }
                }
                if (!doorway) result.add(pos);
            }
        }
        return result;
    }

    public boolean start(ServerPlayer player, SettlementData.Settlement settlement, List<BlockPos> positions,
                         Block material, String style) {
        if (settlement == null || positions.isEmpty() || material == Blocks.AIR) return false;
        if (projects.size() >= 8 || projects.values().stream().anyMatch(p -> p.settlement.equals(settlement.id))) return false;
        if (positions.size() > MAX_LENGTH * MAX_HEIGHT) return false;
        ServerLevel level = player.serverLevel();
        List<BlockPos> toBuild = new ArrayList<>();
        for (BlockPos pos : positions) {
            if (!SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                    pos.getX(), pos.getZ(), settlement.territoryRadius())) return false;
            if (!level.hasChunkAt(pos)) {
                toBuild.add(pos);
                continue;
            }
            BlockState existing = level.getBlockState(pos);
            if (existing.is(material)) continue;
            if (!existing.canBeReplaced()) return false;
            toBuild.add(pos);
        }
        if (toBuild.isEmpty()) return false;
        Item item = material.asItem();
        int required = toBuild.size();
        if (count(player.getInventory(), item) < required) return false;
        consume(player.getInventory(), item, required);
        Project project = new Project(UUID.randomUUID(), settlement.id, player.getUUID(),
            settlement.dimension, BuiltInRegistries.BLOCK.getKey(material).toString(), style,
            toBuild.stream().map(BlockPos::asLong).toList(), 0, false);
        projects.put(project.id, project);
        setDirty();
        return true;
    }

    public boolean resume(SettlementData.Settlement settlement) {
        if (settlement == null) return false;
        for (Project project : projects.values()) {
            if (project.settlement.equals(settlement.id)) {
                project.paused = false;
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean cancel(SettlementData.Settlement settlement) {
        if (settlement == null) return false;
        boolean removed = projects.values().removeIf(p -> p.settlement.equals(settlement.id));
        if (removed) setDirty();
        return removed;
    }

    public String status(SettlementData.Settlement settlement) {
        if (settlement == null) return "No settlement selected.";
        for (Project p : projects.values()) {
            if (p.settlement.equals(settlement.id)) {
                return p.paused ? "Wall project paused at " + p.index + "/" + p.positions.size() + " blocks."
                    : "Wall project building: " + p.index + "/" + p.positions.size() + " blocks.";
            }
        }
        return "No active wall project.";
    }

    public void tick(MinecraftServer server) {
        if (++tickCounter % 10 != 0 || projects.isEmpty()) return;
        SettlementData settlements = SettlementData.get(server);
        Iterator<Project> iterator = projects.values().iterator();
        while (iterator.hasNext()) {
            Project project = iterator.next();
            if (project.paused) continue;
            SettlementData.Settlement settlement = settlements.get(project.settlement);
            if (settlement == null) { iterator.remove(); setDirty(); continue; }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, project.dimension));
            if (level == null || project.index >= project.positions.size()) {
                if (project.index >= project.positions.size()) iterator.remove();
                setDirty();
                continue;
            }
            BlockPos pos = BlockPos.of(project.positions.get(project.index));
            if (!level.hasChunkAt(pos)) continue;
            BlockState existing = level.getBlockState(pos);
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(project.block));
            if (block == Blocks.AIR) {
                project.paused = true;
                notifyOwner(server, project.owner, "Wall project paused: its saved material is unavailable.");
                setDirty();
                continue;
            }
            if (existing.is(block)) {
                project.index++;
            } else if (!existing.canBeReplaced()) {
                project.paused = true;
                notifyOwner(server, project.owner, "Wall project paused by an obstruction at "
                    + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ". Clear it and use /settlement wall resume.");
                setDirty();
                continue;
            } else {
                level.setBlock(pos, block.defaultBlockState(), 3);
                project.index++;
            }
            if (project.index >= project.positions.size()) {
                iterator.remove();
                notifyOwner(server, project.owner, "Wall construction completed for " + settlement.name + ".");
            }
            setDirty();
        }
    }

    private static int count(Inventory inventory, Item item) {
        int total = 0;
        for (ItemStack stack : inventory.items) if (stack.is(item)) total += stack.getCount();
        for (ItemStack stack : inventory.offhand) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    private static void consume(Inventory inventory, Item item, int amount) {
        int remaining = amount;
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
        inventory.setChanged();
    }

    private static void notifyOwner(MinecraftServer server, UUID owner, String message) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) player.sendSystemMessage(Component.literal("[Settlement Construction] " + message));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Project p : projects.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", p.id); t.putUUID("settlement", p.settlement); t.putUUID("owner", p.owner);
            t.putString("dimension", p.dimension.toString()); t.putString("block", p.block);
            t.putString("style", p.style); t.putInt("index", p.index); t.putBoolean("paused", p.paused);
            ListTag positions = new ListTag();
            for (long pos : p.positions) { CompoundTag entry = new CompoundTag(); entry.putLong("pos", pos); positions.add(entry); }
            t.put("positions", positions);
            list.add(t);
        }
        tag.put("projects", list);
        return tag;
    }

    public static SettlementConstructionData load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementConstructionData data = new SettlementConstructionData();
        ListTag list = tag.getList("projects", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ListTag positionsTag = t.getList("positions", Tag.TAG_COMPOUND);
            List<Long> positions = new ArrayList<>();
            for (int j = 0; j < positionsTag.size(); j++) positions.add(positionsTag.getCompound(j).getLong("pos"));
            Project p = new Project(t.getUUID("id"), t.getUUID("settlement"), t.getUUID("owner"),
                ResourceLocation.parse(t.getString("dimension")), t.getString("block"), t.getString("style"),
                positions, Math.max(0, t.getInt("index")), t.getBoolean("paused"));
            data.projects.put(p.id, p);
        }
        return data;
    }

    private static final class Project {
        final UUID id, settlement, owner;
        final ResourceLocation dimension;
        final String block, style;
        final List<Long> positions;
        int index;
        boolean paused;
        Project(UUID id, UUID settlement, UUID owner, ResourceLocation dimension, String block, String style,
                List<Long> positions, int index, boolean paused) {
            this.id=id; this.settlement=settlement; this.owner=owner; this.dimension=dimension;
            this.block=block; this.style=style; this.positions=positions; this.index=index; this.paused=paused;
        }
    }
}
