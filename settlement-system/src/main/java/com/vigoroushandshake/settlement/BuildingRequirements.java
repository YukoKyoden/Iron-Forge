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

    public record Need(String itemId, String label, int required, int placed) {}
    public record Result(boolean complete, String message, List<Need> needs) {
        public Result(boolean complete, String message) { this(complete,message,List.of()); }
    }
    private static Need need(String item,String label,int required,int placed) {
        return new Need("minecraft:"+item,label,required,Math.min(required,placed));
    }

    public static Result evaluate(ServerLevel level, SettlementData.Settlement settlement,
                                  BlockPos anchor, String type) {
        if (level == null || settlement == null || anchor == null || type == null) {
            return new Result(false, "Waiting for the structure to load.");
        }
        if (type.equals("watchtower") || type.equals("ballista")) {
            boolean ballista=type.equals("ballista");
            int posts=0, planks=0, ladder=0, mount=0;
            for(int dx:new int[]{-1,1}) for(int dz:new int[]{-1,1}) for(int dy=1;dy<=4;dy++)
                if(level.hasChunkAt(anchor.offset(dx,dy,dz))&&level.getBlockState(anchor.offset(dx,dy,dz)).is(Blocks.OAK_FENCE)) posts++;
            for(int dy=1;dy<=4;dy++) if(level.getBlockState(anchor.above(dy)).is(Blocks.OAK_PLANKS)) planks++;
            for(int dy=1;dy<=5;dy++) if(level.getBlockState(anchor.offset(0,dy,-1)).is(Blocks.LADDER)) ladder++;
            for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) {
                if(dx==0&&dz==-1)continue;
                BlockPos p=anchor.offset(dx,5,dz);if(!level.hasChunkAt(p))continue;
                if(ballista&&dx==0&&dz==0){if(level.getBlockState(p).is(Blocks.TARGET))mount++;}
                else if(level.getBlockState(p).is(Blocks.OAK_PLANKS))planks++;
            }
            List<Need> needs=new ArrayList<>(List.of(need("oak_fence","Corner posts",16,posts),
                need("oak_planks","Support and deck",ballista?11:12,planks),need("ladder","Ladder",5,ladder)));
            if(ballista)needs.add(need("target","Ballista mount",1,mount));
            boolean complete=towerFrame(level,settlement,anchor,ballista);
            return new Result(complete,complete?"Tower operational.":"Complete or repair the tower frame.",needs);
        }

        if(type.equals("living")) return house(level,settlement,anchor);
        if(type.equals("blacksmith")) return forge(level,anchor,settlement.tier().ordinal()+1);
        int beds = 0, lights = 0, storage = 0, furnaces = 0, workstations = 0;
        int armory = 0, gates = 0, triggers = 0, mechanisms = 0;
        int farmland = 0, crops = 0, mineBlocks = 0, laddersOrRails = 0, anvils = 0;
        int smithingTables = 0, secondaryWorkstations = 0, armorStands = 0, bells = 0, palaceBlocks = 0;
        BlockPos min = anchor.offset(-HORIZONTAL_SCAN, -BELOW_SCAN, -HORIZONTAL_SCAN);
        BlockPos max = anchor.offset(HORIZONTAL_SCAN, ABOVE_SCAN, HORIZONTAL_SCAN);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.equals(anchor) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.BEDS) && state.hasProperty(net.minecraft.world.level.block.BedBlock.PART) && state.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD) beds++;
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

        Result status = switch (type) {
            case "living" -> beds > 0 && lights > 0
                ? new Result(true, "Living building complete.")
                : new Result(false, missing(beds == 0 ? "a bed" : null, lights == 0 ? "a light source" : null));
            case "farm" -> farmland >= 4 && crops >= 4
                ? new Result(true, "Farm plot complete.")
                : new Result(false, missing(farmland < 4 ? "four farmland blocks" : null, crops < 4 ? "four planted crops" : null));
            case "blacksmith" -> furnaces > 0 && anvils > 0 && smithingTables > 0
                ? new Result(true, "Blacksmith complete.")
                : new Result(false, missing(furnaces == 0 ? "a furnace or blast furnace" : null,
                    anvils == 0 ? "an anvil" : null, smithingTables == 0 ? "a smithing table" : null));
            case "mine" -> mineBlocks >= 4 && laddersOrRails > 0 && storage > 0
                ? new Result(true, "Mine entrance and workings complete.")
                : new Result(false, missing(mineBlocks < 4 ? "four stone/deepslate blocks" : null,
                    laddersOrRails == 0 ? "a ladder or rail" : null, storage == 0 ? "a chest or barrel" : null));
            case "workshop" -> workstations > 0 && secondaryWorkstations > 0
                ? new Result(true, "Workshop complete.")
                : new Result(false, missing(workstations == 0 ? "a crafting table" : null,
                    secondaryWorkstations == 0 ? "a stonecutter, loom, or cartography table" : null));
            case "barracks" -> beds >= 2 && armory > 0
                ? new Result(true, "Barracks complete.")
                : new Result(false, missing(beds < 2 ? "two beds" : null,
                    armory == 0 ? "an anvil, grindstone, smithing table, fletching table, or target" : null));
            case "palace" -> bells > 0 && palaceBlocks >= 4
                ? new Result(true, "Palace complete.")
                : new Result(false, missing(bells == 0 ? "a bell" : null,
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
        List<Need> needs = switch(type) {
            case "living" -> List.of(need("white_bed","Bed",1,beds),need("torch","Light source",1,lights));
            case "farm" -> List.of(need("iron_hoe","Tilled farmland",4,farmland),need("wheat_seeds","Planted crops",4,crops));
            case "blacksmith" -> List.of(need("furnace","Furnace / smoker",1,furnaces),need("anvil","Anvil",1,anvils),need("smithing_table","Smithing table",1,smithingTables));
            case "mine" -> List.of(need("stone","Stone / deepslate",4,mineBlocks),need("ladder","Ladder / rail",1,laddersOrRails),need("chest","Chest / barrel",1,storage));
            case "workshop" -> List.of(need("crafting_table","Workstation",1,workstations),need("stonecutter","Secondary station",1,secondaryWorkstations));
            case "barracks" -> List.of(need("white_bed","Beds",2,beds),need("grindstone","Armory station",1,armory));
            case "palace" -> List.of(need("bell","Bell",1,bells),need("stone_bricks","Decorative blocks",4,palaceBlocks));
            case "industry" -> List.of(need("furnace","Furnace",1,furnaces),need("crafting_table","Workstation",1,workstations),need("chest","Storage",1,storage));
            case "defense" -> List.of(need("chest","Storage",1,storage),need("grindstone","Armory station",1,armory));
            case "gatehouse" -> List.of(need("oak_door","Door / gate",1,gates));
            case "trap" -> List.of(need("lever","Trigger",1,triggers),need("dispenser","Mechanism",1,mechanisms));
            default -> List.of();
        };
        return new Result(status.complete(),status.message(),needs);
    }

    private static Result house(ServerLevel level,SettlementData.Settlement settlement,BlockPos anchor) {
        // Marker must be inside a single enclosed room; closed or open doors form the boundary.
        var seen=new java.util.HashSet<BlockPos>();
        var queue=new java.util.ArrayDeque<BlockPos>();
        BlockPos start=anchor.above();
        queue.add(start);seen.add(start);
        int beds=0,lights=0,doors=0,floor=0;boolean enclosed=true;
        var doorPositions=new java.util.HashSet<BlockPos>();
        while(!queue.isEmpty()){
            BlockPos p=queue.remove();
            if(!level.hasChunkAt(p)||Math.abs(p.getX()-anchor.getX())>7||Math.abs(p.getZ()-anchor.getZ())>7
                ||p.getY()<anchor.getY()||p.getY()>anchor.getY()+5||seen.size()>384){enclosed=false;break;}
            BlockState state=level.getBlockState(p);
            if(state.is(BlockTags.BEDS)&&state.hasProperty(net.minecraft.world.level.block.BedBlock.PART)
                &&state.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD)beds++;
            if(state.getLightEmission()>=8)lights++;
            if(p.getY()==anchor.getY()+1&&!level.getBlockState(p.below()).getCollisionShape(level,p.below()).isEmpty())floor++;
            for(var d:net.minecraft.core.Direction.values()){
                BlockPos q=p.relative(d);if(!level.hasChunkAt(q)){enclosed=false;continue;}
                BlockState s=level.getBlockState(q);
                if(s.is(BlockTags.DOORS)){doorPositions.add(q);continue;}
                if(s.getLightEmission()>=8)lights++;
                if(s.is(SettlementBlocks.LIVING.get())&&!q.equals(anchor))enclosed=false;
                if(s.is(BlockTags.BEDS)||s.getCollisionShape(level,q).isEmpty()){
                    if(seen.add(q))queue.add(q);
                }
            }
        }
        doors=doorPositions.size();
        var needs=List.of(need("white_bed","Bed",1,beds),need("torch","Light source",1,lights),
            need("oak_door","Door",1,doors),need("oak_planks","Enclosed floor tiles",9,floor),
            need("stone_bricks","Walls and roof",1,enclosed?1:0));
        boolean complete=enclosed&&beds>0&&lights>0&&doors>0&&floor>=9;
        return new Result(complete,complete?"House registered.":"Requires a separate enclosed room, roof, door, bed, light and at least nine floor tiles.",needs);
    }
    public static Result forge(ServerLevel level,BlockPos anchor,int tier) {
        int furnace=0,craft=0,blast=0,anvil=0,smith=0,table=0,shelves=0,obsidian=0,end=0;
        for(BlockPos p:BlockPos.betweenClosed(anchor.offset(-4,-1,-4),anchor.offset(4,5,4))){
            if(!level.hasChunkAt(p))continue;BlockState s=level.getBlockState(p);
            if(s.is(Blocks.FURNACE))furnace++;
            if(s.is(Blocks.CRAFTING_TABLE))craft++;
            if(s.is(Blocks.BLAST_FURNACE))blast++;
            if(s.is(Blocks.ANVIL)||s.is(Blocks.CHIPPED_ANVIL)||s.is(Blocks.DAMAGED_ANVIL))anvil++;
            if(s.is(Blocks.SMITHING_TABLE))smith++;
            if(s.is(Blocks.ENCHANTING_TABLE))table++;
            if(s.is(Blocks.BOOKSHELF))shelves++;
            if(s.is(Blocks.OBSIDIAN))obsidian++;
            if(s.is(Blocks.END_STONE_BRICKS))end++;
        }
        var needs=new ArrayList<Need>();
        needs.add(need("furnace","Furnace",1,furnace));needs.add(need("crafting_table","Crafting table",1,craft));
        if(tier>=2){needs.add(need("blast_furnace","Blast furnace",1,blast));needs.add(need("anvil","Anvil",1,anvil));}
        if(tier>=3)needs.add(need("smithing_table","Smithing table",1,smith));
        if(tier>=4)needs.add(need("obsidian","Forge reinforcement",8,obsidian));
        if(tier>=5){needs.add(need("enchanting_table","Enchanting table",1,table));needs.add(need("bookshelf","Bookshelves",15,shelves));}
        if(tier>=6)needs.add(need("end_stone_bricks","End forge reinforcement",16,end));
        boolean complete=needs.stream().allMatch(n->n.placed()>=n.required());
        return new Result(complete,complete?"Blacksmith level "+tier+" operational.":"Blacksmith level "+tier+" requirements incomplete.",needs);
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
