package com.vigoroushandshake.settlement;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SettlementEvents {
    private static int serverTickCounter;
    private static final Map<ResourceLocation, Set<Long>> PENDING_BUILDING_REFRESH = new HashMap<>();
    private SettlementEvents() {}

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState state = event.getPlacedBlock();
        BlockPos pos = event.getPos();
        SettlementData data = SettlementData.get(level.getServer());

        if (state.is(SettlementBlocks.CORE.get())) {
            if (data.primaryForPlayer(player.getUUID()) != null || data.overlaps(level.dimension().location(), pos, SettlementTier.HAVEN)) {
                rejectPlacement(event, player, "You already own a settlement or this territory overlaps another.");
                return;
            }
            String name = player.getGameProfile().getName() + "'s Outpost";
            SettlementData.Settlement settlement = data.create(player.getUUID(), name, level.dimension().location(), pos);
            player.sendSystemMessage(Component.literal("Settlement founded: " + settlement.name + ". Right-click the Town Center or press M to manage it."));
            SettlementNetworking.sendKingdomMapToAll(level.getServer());
            return;
        }

        SettlementData.Settlement settlement = data.findAt(level.dimension().location(), pos);
        if (settlement != null && !settlement.isMember(player.getUUID()) && !player.hasPermissions(2)) {
            rejectPlacement(event, player, "This territory is protected by " + settlement.name + ".");
            return;
        }

        String type = state.is(SettlementBlocks.DEFENSE.get()) ? "defense"
            : state.is(SettlementBlocks.INDUSTRY.get()) ? "industry"
            : state.is(SettlementBlocks.LIVING.get()) ? "living"
            : state.is(SettlementBlocks.WATCHTOWER.get()) ? "watchtower"
            : state.is(SettlementBlocks.GATEHOUSE.get()) ? "gatehouse"
            : state.is(SettlementBlocks.BALLISTA.get()) ? "ballista"
            : state.is(SettlementBlocks.TRAP.get()) ? "trap"
            : state.is(SettlementBlocks.FARM.get()) ? "farm"
            : state.is(SettlementBlocks.BLACKSMITH.get()) ? "blacksmith"
            : state.is(SettlementBlocks.MINE.get()) ? "mine"
            : state.is(SettlementBlocks.WORKSHOP.get()) ? "workshop"
            : state.is(SettlementBlocks.BARRACKS.get()) ? "barracks"
            : state.is(SettlementBlocks.PALACE.get()) ? "palace" : null;
        if (type == null || !BuildingType.supported(type)) {
            BuildingRequirements.queueNearby(level, pos, data);
            return;
        }
        if (settlement == null || !data.canManage(settlement, player.getUUID())) {
            rejectPlacement(event, player, "Building markers must be placed inside a settlement you manage.");
            return;
        }
        if (type.equals("watchtower") && !data.canPlaceWatchtower(settlement, pos)) {
            int spacing = settlement.tier().next().watchtowerSpacing;
            rejectPlacement(event, player, "Watchtowers must be at least " + spacing + " blocks apart.");
            return;
        }
        if (!data.addBuilding(settlement, pos, type)) {
            rejectPlacement(event, player, "This settlement has reached its building or defense capacity.");
            return;
        }
        if (type.equals("watchtower") || type.equals("ballista")) {
            int towerCost=SettlementBlueprintConstructionData.towerCost(settlement);
            if (!SettlementBlueprintConstructionData.get(level.getServer()).startTower(player, settlement, pos, type)) {
                data.removeBuilding(level.dimension().location(), pos);
                rejectPlacement(event, player, "Tower construction needs "+towerCost+" planks in the Town Center inventory, clear space, and an empty construction queue.");
                return;
            }
            player.sendSystemMessage(Component.literal((type.equals("ballista") ? "Ballista tower" : "Watchtower")
                + " scaffold construction started. "+towerCost+" planks were reserved from the Town Center inventory."));
            SettlementNetworking.sendTownCenterToMembers(level.getServer(), settlement);
            return;
        }
        BuildingRequirements.refreshNearby(level, pos, data);
        BuildingRequirements.Result needs = BuildingRequirements.evaluate(level, settlement, pos, type);
        SettlementNetworking.sendBuildingNeeds(player,settlement,pos);
        player.sendSystemMessage(Component.literal(needs.complete()
            ? "Building activated: " + type + ". " + needs.message()
            : "Building registered but pending: " + type + ". " + needs.message()));
        SettlementNetworking.sendKingdomMapToAll(level.getServer());
        SettlementNetworking.sendTownCenterToMembers(level.getServer(), settlement);
    }

    private static void rejectPlacement(BlockEvent.EntityPlaceEvent event, ServerPlayer player, String message) {
        event.setCanceled(true);
        player.sendSystemMessage(Component.literal(message));
    }

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        BlockState state = event.getState();
        SettlementData data = SettlementData.get(((ServerLevel) player.level()).getServer());
        SettlementData.Settlement settlement = data.findAt(player.level().dimension().location(), event.getPos());
        if (state.is(SettlementBlocks.CORE.get())) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal("Use /settlement disband to remove your settlement core."));
            return;
        }
        if (settlement != null && !settlement.isMember(player.getUUID()) && !player.hasPermissions(2)) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal("This territory is protected by " + settlement.name + "."));
            return;
        }
        boolean marker = state.is(SettlementBlocks.DEFENSE.get()) || state.is(SettlementBlocks.INDUSTRY.get())
            || state.is(SettlementBlocks.LIVING.get()) || state.is(SettlementBlocks.WATCHTOWER.get())
            || state.is(SettlementBlocks.GATEHOUSE.get()) || state.is(SettlementBlocks.BALLISTA.get())
            || state.is(SettlementBlocks.TRAP.get()) || state.is(SettlementBlocks.FARM.get())
            || state.is(SettlementBlocks.BLACKSMITH.get()) || state.is(SettlementBlocks.MINE.get())
            || state.is(SettlementBlocks.WORKSHOP.get()) || state.is(SettlementBlocks.BARRACKS.get())
            || state.is(SettlementBlocks.PALACE.get());
        if (marker) {
            if (settlement != null && !data.canManage(settlement, player.getUUID()) && !player.hasPermissions(2)) {
                event.setCanceled(true);
                player.sendSystemMessage(Component.literal("Only the owner or a steward can remove registered settlement structures."));
                return;
            }
            if (state.is(SettlementBlocks.WATCHTOWER.get()) || state.is(SettlementBlocks.BALLISTA.get())) {
                SettlementBlueprintConstructionData construction = SettlementBlueprintConstructionData.get(player.server);
                if (!construction.removeStructure(settlement, event.getPos(), player.server)) {
                    event.setCanceled(true);
                    player.sendSystemMessage(Component.literal("Load the whole tower and Town Center area before removing its base block. The tower stays intact until its pieces can be safely removed and any reserved materials returned."));
                    return;
                }
            }
            data.removeBuilding(player.level().dimension().location(), event.getPos());
            SettlementNetworking.sendKingdomMapToAll(player.server);
            if (settlement != null) SettlementNetworking.sendTownCenterToMembers(player.server, settlement);
            return;
        }
        PENDING_BUILDING_REFRESH.computeIfAbsent(player.level().dimension().location(), ignored -> new HashSet<>())
            .add(event.getPos().asLong());
    }

    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        SettlementDifficulty.onFinalizeSpawn(event);
    }

    public static void onAdvancementEarned(AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement settlement = data.primaryForPlayer(player.getUUID());
        if (settlement == null) return;
        recordAdvancementMilestone(data, settlement, event.getAdvancement().id().getPath());
        SettlementNetworking.sendTownCenterToMembers(player.server, settlement);
    }

    /** Import already-earned vanilla milestones when a player joins a kingdom after making progress. */
    public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        SettlementData data = SettlementData.get(player.server);
        syncPlayerMilestones(player, data.primaryForPlayer(player.getUUID()));
    }

    public static void syncPlayerMilestones(ServerPlayer player, SettlementData.Settlement settlement) {
        if (player == null || settlement == null) return;
        SettlementData data = SettlementData.get(player.server);
        boolean changed = false;
        var progress = player.server.getPlayerList().getPlayerAdvancements(player);
        for (var advancement : player.server.getAdvancements().getAllAdvancements()) {
            String path = advancement.id().getPath();
            if (!isWorldMilestonePath(path)) continue;
            if (progress.getOrStartProgress(advancement).isDone()) {
                changed |= recordAdvancementMilestone(data, settlement, path);
            }
        }
        var stats = player.server.getPlayerList().getPlayerStats(player);
        if (!settlement.hasAchievement("wither_defeated")
                && stats.getValue(Stats.ENTITY_KILLED.get(EntityType.WITHER)) > 0) {
            data.recordAchievement(settlement, "wither_defeated");
            changed = true;
        }
        if (!settlement.hasAchievement("ender_dragon_defeated")
                && stats.getValue(Stats.ENTITY_KILLED.get(EntityType.ENDER_DRAGON)) > 0) {
            data.recordAchievement(settlement, "ender_dragon_defeated");
            changed = true;
        }
        if (changed) SettlementNetworking.sendTownCenterToMembers(player.server, settlement);
    }

    private static boolean isWorldMilestonePath(String path) {
        return path.contains("fortress") || path.contains("bastion") || path.contains("ancient_city")
            || path.contains("elytra") || path.contains("end_city") || path.contains("kill_wither")
            || path.contains("kill_dragon");
    }

    private static boolean recordAdvancementMilestone(SettlementData data, SettlementData.Settlement settlement, String path) {
        String milestone = null;
        if (path.endsWith("find_fortress") || path.contains("nether_fortress")) milestone = "nether_fortress";
        else if (path.endsWith("loot_bastion") || path.contains("bastion")) milestone = "bastion";
        else if (path.endsWith("kill_mob_near_sculk_catalyst") || path.contains("ancient_city")) milestone = "ancient_city";
        else if (path.endsWith("elytra") || path.contains("end_city")) milestone = "end_city";
        else if (path.endsWith("kill_wither")) milestone = "wither_defeated";
        else if (path.endsWith("kill_dragon") || (path.contains("end/") && path.contains("dragon"))) milestone = "ender_dragon_defeated";
        if (milestone == null || settlement.hasAchievement(milestone)) return false;
        data.recordAchievement(settlement, milestone);
        return true;
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        SettlementRaidManager.recordRaidDeath(event.getEntity());
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        SettlementRaidManager.recordRecruitKill(killer, event.getEntity());
        SettlementEconomy economy = SettlementEconomy.get(killer.server);
        if (event.getEntity() instanceof Pillager) economy.recordPillagerKill(killer.getUUID());
        if (event.getEntity() instanceof ServerPlayer target) economy.claimBounty(killer, target);
        String milestone = event.getEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss ? "wither_defeated"
            : event.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon ? "ender_dragon_defeated" : null;
        if (milestone != null) {
            SettlementData data = SettlementData.get(killer.server);
            SettlementData.Settlement kingdom = data.primaryForPlayer(killer.getUUID());
            if (kingdom != null) {
                data.recordAchievement(kingdom, milestone);
                for (ServerPlayer member : killer.server.getPlayerList().getPlayers()) {
                    if (kingdom.isMember(member.getUUID()) && member.level().dimension().location().equals(event.getEntity().level().dimension().location())
                        && member.distanceToSqr(event.getEntity()) <= 128.0D * 128.0D) {
                        data.recordAchievement(kingdom, milestone);
                    }
                }
                SettlementNetworking.sendKingdomMapToAll(killer.server);
                SettlementNetworking.sendTownCenterToMembers(killer.server, kingdom);
            }
        }
    }

    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        var mob = event.getEntity();
        int coins = mob.getTags().contains(SettlementDifficulty.INVADER_TAG) ? 8
            : mob.getTags().contains(SettlementDifficulty.CHAMPION_TAG) ? 4
            : mob.getTags().contains(SettlementDifficulty.ELITE_TAG) ? 1 : 0;
        if (coins > 0) event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY() + 0.2D, mob.getZ(),
            new ItemStack(SettlementBlocks.SILVER_COIN.get(), Math.min(16, coins + level.random.nextInt(3)))));
        if (mob.getTags().contains(SettlementDifficulty.INVADER_TAG) && level.random.nextFloat() < 0.2F) {
            event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY() + 0.2D, mob.getZ(), new ItemStack(Items.DIAMOND)));
        }
        int tier = -1;
        for (int i = 0; i < SettlementTier.values().length; i++) {
            if (mob.getTags().contains("settlement_system_tier_" + i)) { tier = i; break; }
        }
        boolean elite = mob.getTags().contains(SettlementDifficulty.ELITE_TAG);
        boolean champion = mob.getTags().contains(SettlementDifficulty.CHAMPION_TAG);
        boolean invader = mob.getTags().contains(SettlementDifficulty.INVADER_TAG);
        float weaponChance = tier == 1 && elite ? 0.03F
            : tier >= 5 && invader ? 0.30F
            : tier >= 4 && champion ? 0.08F : 0.0F;
        if (weaponChance > 0.0F && level.random.nextFloat() < weaponChance) {
            ItemStack weapon = simplySwordsWeapon(tier >= 5, level);
            if (!weapon.isEmpty()) event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY() + 0.2D, mob.getZ(), weapon));
        }
    }

    private static ItemStack simplySwordsWeapon(boolean rare, ServerLevel level) {
        java.util.List<net.minecraft.world.item.Item> candidates = new java.util.ArrayList<>();
        java.util.List<net.minecraft.world.item.Item> fallback = new java.util.ArrayList<>();
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals("simplyswords")) continue;
            String path = id.getPath();
            if (!(path.contains("sword") || path.contains("katana") || path.contains("rapier")
                || path.contains("spear") || path.contains("dagger") || path.contains("glaive")
                || path.contains("scythe") || path.contains("saber") || path.contains("claymore")
                || path.contains("halberd") || path.contains("greataxe") || path.contains("cutlass"))) continue;
            fallback.add(item);
            boolean isRare = path.contains("runic") || path.contains("legendary") || path.contains("unique")
                || path.contains("mythic") || path.contains("awakened");
            if (!rare || isRare) candidates.add(item);
        }
        if (candidates.isEmpty() && rare) candidates = fallback;
        if (candidates.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(candidates.get(level.random.nextInt(candidates.size())));
    }

    /** A registered Mine gives a modest local mining-speed bonus; it never tracks mined resources. */
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getState().is(BlockTags.MINEABLE_WITH_PICKAXE)) return;
        BlockPos pos = event.getPosition().orElse(null);
        if (pos == null) return;
        ServerLevel level = player.serverLevel();
        SettlementData.Settlement settlement = SettlementData.get(level.getServer())
            .findAt(level.dimension().location(), pos);
        if (settlement == null || settlement.count("mine") == 0) return;
        boolean nearMine = settlement.positions("mine").stream().anyMatch(mine ->
            (mine.getX() - pos.getX()) * (mine.getX() - pos.getX())
            + (mine.getZ() - pos.getZ()) * (mine.getZ() - pos.getZ()) <= 24 * 24);
        if (nearMine) event.setNewSpeed(event.getNewSpeed() * 1.15F);
    }

    /** A registered Farm gently improves crop growth nearby without tracking harvests or food stores. */
    public static void onCropGrow(CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getState().getBlock() instanceof CropBlock)
                || level.random.nextFloat() >= 0.15F) return;
        BlockPos cropPos = event.getPos();
        SettlementData.Settlement settlement = SettlementData.get(level.getServer())
            .findAt(level.dimension().location(), cropPos);
        if (settlement == null || settlement.count("farm") == 0) return;
        boolean nearFarm = settlement.positions("farm").stream().anyMatch(farm ->
            (farm.getX() - cropPos.getX()) * (farm.getX() - cropPos.getX())
            + (farm.getZ() - cropPos.getZ()) * (farm.getZ() - cropPos.getZ()) <= 24 * 24);
        if (nearFarm) event.setResult(CropGrowEvent.Pre.Result.GROW);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator() || player.tickCount % 20 != 0) return;
        SettlementData data = SettlementData.get(player.server);
        SettlementData.Settlement home = data.homeOf(player.getUUID());
        if (home == null || !home.dimension.equals(player.level().dimension().location())) return;
        if (!SettlementMath.inside(home.center.getX(), home.center.getZ(), player.blockPosition().getX(), player.blockPosition().getZ(), home.territoryRadius())) return;

        // Benefits come only from the player's single Home Settlement; other memberships never stack.
        if (home.count("living") > 0) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, false, false));
        if (home.count("industry") > 0) player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 40, 0, true, false, false));
    }

    private static final Map<MinecraftServer, Set<UUID>> CORE_UPDATES = new java.util.WeakHashMap<>();
    public static void queueCoreUpdate(MinecraftServer server, UUID id) {
        CORE_UPDATES.computeIfAbsent(server, k -> new HashSet<>()).add(id);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        SettlementData data = SettlementData.get(server);
        Set<UUID> changedKingdoms = CORE_UPDATES.remove(server);
        if (changedKingdoms == null) changedKingdoms = new HashSet<>();
        for (Map.Entry<ResourceLocation, Set<Long>> entry : PENDING_BUILDING_REFRESH.entrySet()) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, entry.getKey()));
            if (level == null) continue;
            for (long packed : entry.getValue()) {
                BlockPos changedPos = BlockPos.of(packed);
                BuildingRequirements.queueNearby(level, changedPos, data);
            }
        }
        PENDING_BUILDING_REFRESH.clear();
        for (UUID kingdomId : changedKingdoms) {
            SettlementData.Settlement affected = data.get(kingdomId);
            if (affected != null) SettlementNetworking.sendTownCenterToMembers(server, affected);
        }
        for (ServerLevel level : server.getAllLevels()) BuildingRequirements.tickValidation(level, data, serverTickCounter % 20 == 0);
        SettlementBlueprintConstructionData.get(server).tick(server);
        SettlementRaidManager.tick(server);
        if (++serverTickCounter % 20 != 0) return;
        // Periodic loaded-chunk reconciliation catches changes made by explosions, commands, or other mods.
        if (serverTickCounter % 200 == 0) {

            SettlementNetworking.sendKingdomMapToAll(server);
        }
        // Upgrade cores placed by pre-vault versions without loading their chunks.
        for (SettlementData.Settlement settlement : data.all()) {
            ServerLevel coreLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, settlement.dimension));
            if (coreLevel == null || !coreLevel.hasChunkAt(settlement.center)) continue;
            if (coreLevel.getBlockState(settlement.center).is(SettlementBlocks.CORE.get())
                && coreLevel.getBlockEntity(settlement.center) == null) {
                coreLevel.setBlock(settlement.center, Blocks.AIR.defaultBlockState(), 3);
                coreLevel.setBlock(settlement.center, SettlementBlocks.CORE.get().defaultBlockState(), 3);
            }
        }
        data.updateRaids(server);
    }
}
