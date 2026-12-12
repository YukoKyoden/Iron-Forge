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
        BlockPos min = anchor.offset(-HORIZONTAL_SCAN, -BELOW_SCAN, -HORIZONTAL_SCAN);
        BlockPos max = anchor.offset(HORIZONTAL_SCAN, ABOVE_SCAN, HORIZONTAL_SCAN);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(anchor) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.BEDS)) beds++;
            if (state.getLightEmission() >= 8) lights++;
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
            Result result = evaluate(level, settlement, anchor, entry.getValue());
            if (!result.complete()) pending.add(entry.getValue() + ": " + result.message());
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
