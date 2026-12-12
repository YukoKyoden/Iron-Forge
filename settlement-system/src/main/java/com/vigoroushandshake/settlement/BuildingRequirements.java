package com.vigoroushandshake.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server-side validation for settlement registration anchors.
 * A marker remains registered while its needs are being met, but only
 * validated structures count toward progression and defensive capacity.
 */
public final class BuildingRequirements {
    private static final int HORIZONTAL_SCAN = 4;
    private static final int BELOW_SCAN = 1;
    private static final int ABOVE_SCAN = 5;

    private BuildingRequirements() {}
    private static final Map<ServerLevel, java.util.LinkedHashSet<Long>> dirty = new java.util.WeakHashMap<>();
    private static final Map<ServerLevel, Integer> cursors = new java.util.WeakHashMap<>();
    public static void queueNearby(ServerLevel level, BlockPos changed, SettlementData data) {
        SettlementData.Settlement s = data.findAt(level.dimension().location(), changed);
        if (s == null) return;
        for (long key : s.buildings.keySet()) {
            BlockPos a = BlockPos.of(key);
            if (Math.abs(a.getX()-changed.getX()) <= 5 && Math.abs(a.getY()-changed.getY()) <= 7
                && Math.abs(a.getZ()-changed.getZ()) <= 5)
                dirty.computeIfAbsent(level, k -> new java.util.LinkedHashSet<>()).add(key);
        }
    }
    public static void tickValidation(ServerLevel level, SettlementData data, boolean reconcile) {
        var queue = dirty.computeIfAbsent(level, k -> new java.util.LinkedHashSet<>());
        if (reconcile) {
            List<Long> anchors = new ArrayList<>();
            for (var s : data.all()) if (s.dimension.equals(level.dimension().location())) anchors.addAll(s.buildings.keySet());
            if (!anchors.isEmpty()) {
                int i = Math.floorMod(cursors.getOrDefault(level, 0), anchors.size());
                queue.add(anchors.get(i));
                cursors.put(level, i+1);
            }
        }
        for (int i=0; i<2 && !queue.isEmpty(); i++) {
            long key=queue.iterator().next(); queue.remove(key);
            BlockPos pos=BlockPos.of(key);
            var s=data.findAt(level.dimension().location(), pos);
            if (s==null || !level.hasChunkAt(pos)) continue;
            String type=s.buildingTypeAt(pos);
            if (type==null) continue;
            if (!level.hasChunkAt(pos.offset(-4,0,-4)) || !level.hasChunkAt(pos.offset(4,0,4))
                || !level.hasChunkAt(pos.offset(-4,0,4)) || !level.hasChunkAt(pos.offset(4,0,-4))) continue;
            Result result=evaluate(level,s,pos,type);
            if (data.setBuildingActive(s,pos,result.complete())) SettlementNetworking.sendTownCenterToMembers(level.getServer(),s);
        }
    }

    public record Result(boolean complete, String message) {}

    public static Result evaluate(ServerLevel level, SettlementData.Settlement settlement,
                                  BlockPos anchor, String type) {
        if (level == null || settlement == null || anchor == null || type == null) {
            return new Result(false, "Waiting for the structure to load.");
        }
        if (type.equals("watchtower")) {
            return towerFrame(level, settlement, anchor, false)
                ? new Result(true, "Watchtower frame complete.")
                : new Result(false, "Needs a 3x3 tower, 5 blocks tall, with four oak-fence posts, a plank support, top deck and ladder.");
        }
        if (type.equals("ballista")) {
            return towerFrame(level, settlement, anchor, true)
                ? new Result(true, "Ballista tower frame and mount complete.")
                : new Result(false, "Needs the same 3x3 x 5 tower frame with a target block in the center of the top deck.");
        }

        int beds = 0, lights = 0, storage = 0, furnaces = 0, workstations = 0;
        int armory = 0, gates = 0, triggers = 0, mechanisms = 0;
        int farmland = 0, crops = 0, mineBlocks = 0, laddersOrRails = 0, anvils = 0;
        int smithingTables = 0, secondaryWorkstations = 0, armorStands = 0, bells = 0, palaceBlocks = 0;
        BlockPos min = anchor.offset(-HORIZONTAL_SCAN, -BELOW_SCAN, -HORIZONTAL_SCAN);
        BlockPos max = anchor.offset(HORIZONTAL_SCAN, ABOVE_SCAN, HORIZONTAL_SCAN);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(anchor) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.BEDS)) beds++;
            if (state.getLightEmission() >= 8) lights++;
            if (state.is(Blocks.FARMLAND)) farmland++;
            if (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
                || state.is(Blocks.BEETROOTS) || state.is(Blocks.PUMPKIN_STEM) || state.is(Blocks.MELON_STEM)
                || state.is(Blocks.SWEET_BERRY_BUSH)) crops++;
            if (state.is(Blocks.STONE) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.COBBLED_DEEPSLATE)) mineBlocks++;
            if (state.is(Blocks.LADDER) || state.is(Blocks.RAIL) || state.is(Blocks.POWERED_RAIL)) laddersOrRails++;
            if (state.is(Blocks.ANVIL) || state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL)) anvils++;
            if (state.is(Blocks.SMITHING_TABLE)) smithingTables++;
            if (state.is(Blocks.STONECUTTER) || state.is(Blocks.LOOM) || state.is(Blocks.CARTOGRAPHY_TABLE)) secondaryWorkstations++;

            if (state.is(Blocks.BELL)) bells++;
            if (state.is(Blocks.QUARTZ_BLOCK) || state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.STONE_BRICKS)
                || state.is(Blocks.GOLD_BLOCK)) palaceBlocks++;
            if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.BARREL)) storage++;
            if (state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER)) furnaces++;
            if (isWorkstation(state)) workstations++;
            if (isArmoryBlock(state)) armory++;
            if (state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES)) gates++;
            if (state.is(BlockTags.PRESSURE_PLATES) || state.is(Blocks.TRIPWIRE_HOOK) || state.is(Blocks.LEVER)) triggers++;
            if (state.is(Blocks.DISPENSER) || state.is(Blocks.DROPPER) || state.is(Blocks.PISTON)
                || state.is(Blocks.STICKY_PISTON) || state.is(Blocks.TNT) || state.is(Blocks.OBSERVER)) mechanisms++;
        }

        return switch (type) {
            case "living" -> beds > 0 && lights > 0
                ? new Result(true, "Living building complete.")
                : new Result(false, missing(beds == 0 ? "a bed" : null, lights == 0 ? "a light source" : null));
            case "farm" -> farmland > 0 && crops > 0 && lights > 0
                ? new Result(true, "Farm plot complete.")
                : new Result(false, missing(farmland == 0 ? "farmland" : null, crops == 0 ? "a planted crop" : null,
                    lights == 0 ? "a light source" : null));
            case "blacksmith" -> furnaces > 0 && anvils > 0 && smithingTables > 0 && storage > 0
                ? new Result(true, "Blacksmith complete.")
                : new Result(false, missing(furnaces == 0 ? "a furnace or blast furnace" : null,
                    anvils == 0 ? "an anvil" : null, smithingTables == 0 ? "a smithing table" : null,
                    storage == 0 ? "a chest or barrel" : null));
            case "mine" -> mineBlocks >= 4 && laddersOrRails > 0 && storage > 0
                ? new Result(true, "Mine entrance and workings complete.")
                : new Result(false, missing(mineBlocks < 4 ? "four stone/deepslate blocks" : null,
                    laddersOrRails == 0 ? "a ladder or rail" : null, storage == 0 ? "a chest or barrel" : null));
            case "workshop" -> workstations > 0 && secondaryWorkstations > 0 && storage > 0
                ? new Result(true, "Workshop complete.")
                : new Result(false, missing(workstations == 0 ? "a crafting table" : null,
                    secondaryWorkstations == 0 ? "a stonecutter, loom, or cartography table" : null,
                    storage == 0 ? "a chest or barrel" : null));
            case "barracks" -> beds >= 2 && storage > 0 && armory > 0
                ? new Result(true, "Barracks complete.")
                : new Result(false, missing(beds < 2 ? "two beds" : null,
                    storage == 0 ? "a chest or barrel" : null,
                    armory == 0 ? "an anvil, grindstone, smithing table, iron bars, chain, or target" : null));
            case "palace" -> bells > 0 && beds > 0 && palaceBlocks >= 4
                ? new Result(true, "Palace complete.")
                : new Result(false, missing(bells == 0 ? "a bell" : null, beds == 0 ? "a bed" : null,
                    palaceBlocks < 4 ? "four stone brick, quartz, polished andesite, or gold blocks" : null));
            case "industry" -> furnaces > 0 && workstations > 0 && storage > 0
                ? new Result(true, "Industry building complete.")
                : new Result(false, missing(furnaces == 0 ? "a furnace, blast furnace, or smoker" : null,
                    workstations == 0 ? "a crafting/workstation block" : null, storage == 0 ? "a chest or barrel" : null));
            case "defense" -> storage > 0 && armory > 0
                ? new Result(true, "Defense building complete.")
                : new Result(false, missing(storage == 0 ? "a chest or barrel" : null,
                    armory == 0 ? "an anvil, grindstone, smithing table, fletching table, or target" : null));
            case "gatehouse" -> gates > 0
                ? new Result(true, "Gatehouse entrance registered.")
                : new Result(false, "Needs a door or fence gate within 4 blocks.");
            case "trap" -> triggers > 0 && mechanisms > 0
                ? new Result(true, "Trap mechanism complete.")
                : new Result(false, missing(triggers == 0 ? "a pressure plate, tripwire hook, or lever" : null,
                    mechanisms == 0 ? "a dispenser, dropper, piston, observer, or TNT" : null));
            default -> new Result(false, "Unknown building registration type.");
        };
    }

    private static String missing(String... needs) {
        List<String> values = new ArrayList<>();
        for (String need : needs) if (need != null) values.add(need);
        if (values.isEmpty()) return "Missing required building features.";
        return "Needs " + String.join(" and ", values) + " within 4 blocks.";
    }

    private static boolean isWorkstation(BlockState state) {
        return state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.ANVIL)
            || state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL)
            || state.is(Blocks.SMITHING_TABLE) || state.is(Blocks.STONECUTTER)
            || state.is(Blocks.LOOM) || state.is(Blocks.CARTOGRAPHY_TABLE)
            || state.is(Blocks.FLETCHING_TABLE) || state.is(Blocks.GRINDSTONE)
            || state.is(Blocks.BREWING_STAND) || state.is(Blocks.ENCHANTING_TABLE);
    }

    private static boolean isArmoryBlock(BlockState state) {
        return state.is(Blocks.ANVIL) || state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL)
            || state.is(Blocks.GRINDSTONE) || state.is(Blocks.SMITHING_TABLE)
            || state.is(Blocks.FLETCHING_TABLE) || state.is(Blocks.TARGET);
    }

    private static boolean towerFrame(ServerLevel level, SettlementData.Settlement settlement,
                                      BlockPos anchor, boolean requireBallistaMount) {
        int platformY = settlement.towerPlatformY(anchor);
        if (platformY != anchor.getY() + 5) return false;

        // Four simple corner posts, each four blocks high.
        for (int x : new int[]{-1, 1}) {
            for (int z : new int[]{-1, 1}) {
                for (int y = 1; y <= 4; y++) {
                    BlockPos post = anchor.offset(x, y, z);
                    if (!level.hasChunkAt(post) || !level.getBlockState(post).is(Blocks.OAK_FENCE)) return false;
                }
            }
        }

        // Center support column behind the ladder.
        for (int y = 1; y <= 4; y++) {
            BlockPos support = anchor.offset(0, y, 0);
            if (!level.hasChunkAt(support) || !level.getBlockState(support).is(Blocks.OAK_PLANKS)) return false;
        }
        for (int y = 1; y <= 5; y++) {
            BlockPos ladderPos = anchor.offset(0, y, -1);
            if (!level.hasChunkAt(ladderPos) || !level.getBlockState(ladderPos).is(Blocks.LADDER)) return false;
        }

        // 3x3 top deck: ladder exit at the front, ballista mount in the center.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos deck = new BlockPos(anchor.getX() + x, platformY, anchor.getZ() + z);
                if (!level.hasChunkAt(deck)) return false;
                if (x == 0 && z == -1) {
                    if (!level.getBlockState(deck).is(Blocks.LADDER)) return false;
                } else if (requireBallistaMount && x == 0 && z == 0) {
                    if (!level.getBlockState(deck).is(Blocks.TARGET)) return false;
                } else if (!level.getBlockState(deck).is(Blocks.OAK_PLANKS)) return false;
            }
        }
        return true;
    }

    public static void refreshNearby(ServerLevel level, BlockPos changed, SettlementData data) {
        if (level == null || changed == null || data == null) return;
        for (SettlementData.Settlement settlement : data.all()) {
            if (!settlement.dimension.equals(level.dimension().location())) continue;
            for (Map.Entry<Long, String> entry : settlement.buildings.entrySet()) {
                BlockPos anchor = BlockPos.of(entry.getKey());
                if (Math.abs(anchor.getX() - changed.getX()) > 5
                    || Math.abs(anchor.getY() - changed.getY()) > 7
                    || Math.abs(anchor.getZ() - changed.getZ()) > 5
                    || !level.hasChunkAt(anchor)) continue;
                Result result = evaluate(level, settlement, anchor, entry.getValue());
                data.setBuildingActive(settlement, anchor, result.complete());
            }
        }
    }

    public static void refreshAllLoaded(ServerLevel level, SettlementData data) {
        if (level == null || data == null) return;
        for (SettlementData.Settlement settlement : data.all()) {
            if (!settlement.dimension.equals(level.dimension().location())) continue;
            for (Map.Entry<Long, String> entry : settlement.buildings.entrySet()) {
                BlockPos anchor = BlockPos.of(entry.getKey());
                if (!level.hasChunkAt(anchor)) continue;
                Result result = evaluate(level, settlement, anchor, entry.getValue());
                data.setBuildingActive(settlement, anchor, result.complete());
            }
        }
    }

    public static String summary(ServerLevel level, SettlementData.Settlement settlement) {
        if (level == null || settlement == null) return "Building requirements are unavailable.";
        List<String> pending = new ArrayList<>();
        for (Map.Entry<Long, String> entry : settlement.buildings.entrySet()) {
            BlockPos anchor = BlockPos.of(entry.getKey());
            if (!level.hasChunkAt(anchor)) continue;
            if (!settlement.buildingActive(anchor)) pending.add(entry.getValue() + ": right-click marker for requirements");
        }
        if (pending.isEmpty()) return "All loaded registration blocks meet their requirements.";
        String text = "Pending structures — " + String.join(" | ", pending);
        return text.length() > 240 ? text.substring(0, 237) + "..." : text;
    }

    public static String describe(ServerLevel level, SettlementData.Settlement settlement, BlockPos pos) {
        if (settlement == null) return "This block is not registered to a settlement.";
        String type = settlement.buildingTypeAt(pos);
        if (type == null) return "This block is not a registered settlement building.";
        Result result = evaluate(level, settlement, pos, type);
        return (result.complete() ? "ACTIVE " : "PENDING ") + type.toUpperCase(java.util.Locale.ROOT) + ": " + result.message();
    }
}
