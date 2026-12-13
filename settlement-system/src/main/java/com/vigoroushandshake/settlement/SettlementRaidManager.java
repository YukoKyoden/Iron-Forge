package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.EventHooks;
public final class SettlementRaidManager {
    private static final String DATA_NAME = "vigorous_handshake_pve_raids";
    private static final Map<UUID, Raid> RAIDS = new LinkedHashMap<>();
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static int tickCounter;
    private static final int SPAWN_SEARCH_RINGS = 6;
    private static final int SPAWN_SAMPLES_PER_RING = 48;
    private static final int SPAWN_SURFACE_SCAN_DEPTH = 48;
    private static final int MAX_SURFACES_PER_COLUMN = 3;
    private static final int MAX_SPAWN_CANDIDATE_ATTEMPTS = 64;
    private static final int MAX_DEBUG_PARTICLES = 32;
    private SettlementRaidManager() {}

    public static boolean startStandard(ServerPlayer player, SettlementData.Settlement settlement) {
        if (player == null || settlement == null) return false;
        MinecraftServer server = player.server;
        RaidStore.get(server);
        SettlementData data = SettlementData.get(server);
        if (!data.canManage(settlement, player.getUUID()) || settlement.coreIntegrity() <= 0.0F
            || RAIDS.values().stream().anyMatch(r -> r.settlement.equals(settlement.id))) return false;
        int waves = settlement.tier().raidWaves;
        if (waves <= 0) return false;
        long now = server.overworld().getGameTime();
        int towers = settlement.count("watchtower");
        Raid raid = new Raid(UUID.randomUUID(), settlement.id, player.getUUID(), settlement.dimension,
            now, 600L + towers * 200L, 0, waves, settlement.tier().ordinal(), false, 0L, 0L);
        raid.campaignRank = Math.min(15, settlement.tier() == SettlementTier.PINNACLE
            ? Math.max(0, settlement.raidWins() - 40) : settlement.tierRaidVictories());
        RAIDS.put(raid.id, raid);
        syncBossBar(server, settlement, raid);
        syncRaidHud(server, settlement, raid);
        notifySettlement(server, settlement, "A raid is approaching! " + waves
            + " waves will test your Town Center. Preparation time: " + (30 + towers * 10) + " seconds.");
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, settlement.dimension));
        if (level != null) level.playSound(null, settlement.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0F, 1.0F);
        save(server);
        return true;
    }

    public static boolean startPromotion(ServerPlayer player, SettlementData.Settlement settlement) {
        MinecraftServer server = player.server;
        RaidStore.get(server);
        SettlementData data = SettlementData.get(server);
        if (settlement == null || !data.canUpgrade(settlement)
            || !SettlementCosts.contributionsComplete(settlement, settlement.tier().next())
            || RAIDS.values().stream().anyMatch(r -> r.settlement.equals(settlement.id))) return false;
        SettlementTier next = settlement.tier().next();
        int waves = next.raidWaves + 1;
        if (waves <= 0) return false;
        long now = server.overworld().getGameTime();
        int towers = settlement.count("watchtower");
        Raid raid = new Raid(UUID.randomUUID(), settlement.id, player.getUUID(), settlement.dimension,
            now, 600L + towers * 200L, 0, waves, next.ordinal(), true, 0L, 0L);
        RAIDS.put(raid.id, raid);
        syncBossBar(server, settlement, raid);
        syncRaidHud(server, settlement, raid);
        notifySettlement(server, settlement, "A promotion raid is approaching! " + waves
            + " waves will test your Town Center. Preparation time: " + (30 + towers * 10) + " seconds.");
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, settlement.dimension));
        if (level != null) level.playSound(null, settlement.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0F, 1.0F);
        save(server);
        return true;
    }

    public static boolean isActive(MinecraftServer server, SettlementData.Settlement settlement) {
        RaidStore.get(server);
        return settlement != null && RAIDS.values().stream().anyMatch(r -> r.settlement.equals(settlement.id));
    }

    public static void tick(MinecraftServer server) {
        if (++tickCounter % 20 != 0) return;
        RaidStore.get(server);
        if (RAIDS.isEmpty()) return;
        SettlementData data = SettlementData.get(server);
        long now = server.overworld().getGameTime();
        Iterator<Raid> iterator = RAIDS.values().iterator();
        while (iterator.hasNext()) {
            Raid raid = iterator.next();
            SettlementData.Settlement settlement = data.get(raid.settlement);
            if (settlement == null) { removeBossBar(raid); iterator.remove(); save(server); continue; }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, raid.dimension));
            if (level == null) continue;
            syncBossBar(server, settlement, raid);
            syncRaidHud(server, settlement, raid);
            if (!hasNearbyMember(server, settlement)) continue;
            raid.activeTicks += 20L;

            if (raid.activeTicks > 36000L) {
                fail(server, data, settlement, raid, "The raid timed out. Repair the Town Center and try again.");
                iterator.remove(); save(server); continue;
            }

            if (raid.wave == 0) {
                raid.nextActionAt = Math.max(0L, raid.nextActionAt - 20L);
                if (raid.nextActionAt > 0L) { syncBossBar(server, settlement, raid); save(server); continue; }
                raid.wave = 1;
                SpawnResult spawnResult = spawnWave(server, level, settlement, raid);
                if (spawnResult.spawned() == 0) {
                    fail(server, data, settlement, raid, spawnResult.failure());
                    iterator.remove(); save(server); continue;
                }
                raid.lastWaveSpawned = now;
                raid.nextActionAt = now + 1200L;
                level.playSound(null, settlement.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0F, 1.0F);
                notifySettlement(server, settlement, "Wave 1/" + raid.totalWaves + " has arrived!");
                save(server);
                continue;
            }

            if (raid.wave > 0) {
                List<Mob> mobs = activeMobs(level, settlement, raid);
                runDefenses(level, settlement, raid, mobs, now);
                if(raid.wave==raid.totalWaves&&raid.activeTicks%100==0)runCommanderAbility(level,settlement,raid,mobs);
                float coreDamage = 0.0F;
                for (Mob mob : mobs) {
                    if (!mob.isAlive()) continue;
                    double coreDistance = mob.distanceToSqr(settlement.center.getX() + 0.5D,
                        settlement.center.getY() + 0.5D, settlement.center.getZ() + 0.5D);
                    if (coreDistance <= 9.0D && (mob.getTarget() == null || !mob.getTarget().isAlive())
                        && level.clip(new net.minecraft.world.level.ClipContext(mob.getEyePosition(),
                            net.minecraft.world.phys.Vec3.atCenterOf(settlement.center),
                            net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, mob)).getBlockPos().equals(settlement.center)) {
                        mob.getNavigation().stop();
                        mob.getLookControl().setLookAt(settlement.center.getX()+0.5D, settlement.center.getY()+0.5D, settlement.center.getZ()+0.5D);
                        if (now - raid.lastCoreHit >= 40L) {
                            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                            coreDamage += (2.0F + raid.targetTier * 0.65F)
                                * (mob.getType()==EntityType.RAVAGER ? 2.5F : mob.getType()==EntityType.VINDICATOR ? 1.5F : 1.0F);
                        }
                        continue;
                    }
                    if (mob.getTarget() == null || !mob.getTarget().isAlive()) {
                        if (mob.getTags().contains(raid.pendingRouteTag())) {
                            // Ground navigation cannot search until the mob has entered the level
                            // and completed a world tick that establishes its grounded state.
                            if (!mob.onGround() && !mob.isInWater()) continue;
                            ApproachPath route = findApproachPath(level, mob, settlement, null);
                            if (route != null && mob.getNavigation().moveTo(route.path(),
                                    1.0D)) {
                                mob.removeTag(raid.pendingRouteTag());
                                sendRaidDebugParticle(server, level, settlement, route.target(),
                                    ParticleTypes.HAPPY_VILLAGER, new SpawnDiagnostics());
                            } else if (mob.tickCount >= 200) {
                                raid.routeFailures++;
                                mob.discard();
                                if (raid.routeFailures == 1) {
                                    notifySettlement(server, settlement,
                                        "A raider could not establish a real ground path to the Town Center. "
                                        + "It was removed safely; no wall bypass or teleport was used.");
                                }
                            }
                        } else if (mob.getNavigation().isDone() || mob.tickCount % 40 == 0) {
                            ApproachPath route = findApproachPath(level, mob, settlement, null);
                            if (route != null) {
                                mob.getNavigation().moveTo(route.path(), 1.0D);
                            }
                        }
                    }
                }
                if (coreDamage > 0 && now - raid.lastCoreHit >= 40L) {
                    raid.lastCoreHit = now;
                    float before = settlement.coreIntegrity();
                    boolean destroyed = data.damageCore(settlement, Math.min(coreDamage, 18.0F + raid.targetTier * 5.0F));
                    float after = settlement.coreIntegrity();
                    level.sendParticles(ParticleTypes.CRIT, settlement.center.getX()+0.5, settlement.center.getY()+0.8, settlement.center.getZ()+0.5, 12, 0.35, 0.35, 0.35, 0.08);
                    level.playSound(null, settlement.center, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35F, 0.85F);
                    if (before >= settlement.maxCoreIntegrity() - 0.01F) {
                        notifySettlement(server, settlement, "Raiders have reached the Town Center!");
                    } else if (before > settlement.maxCoreIntegrity() * 0.5F && after <= settlement.maxCoreIntegrity() * 0.5F) {
                        notifySettlement(server, settlement, "Warning: Town Center integrity is below 50%!");
                    } else if (before > settlement.maxCoreIntegrity() * 0.25F && after <= settlement.maxCoreIntegrity() * 0.25F) {
                        notifySettlement(server, settlement, "Critical: Town Center integrity is below 25%!");
                    }
                    if (destroyed) {
                        fail(server, data, settlement, raid, "The Town Center was overwhelmed. The settlement remains protected, but the promotion raid was lost.");
                        iterator.remove(); save(server); continue;
                    }
                }
                if (mobs.isEmpty() && now - raid.lastWaveSpawned >= 40L && raid.waveDeaths+raid.routeFailures>=raid.waveSpawned) {
                    if (raid.waveSpawned > 0 && raid.routeFailures > 0) {
                        fail(server, data, settlement, raid,
                            "The raid failed because one or more spawned raiders could not establish a safe ground route. "
                            + "The Town Center and settlement defenses were left intact.");
                        iterator.remove(); save(server); continue;
                    }
                    if (raid.wave >= raid.totalWaves) {
                        win(server, data, settlement, raid);
                        iterator.remove(); save(server); continue;
                    }
                    if(raid.intermission==0){
                        raid.intermission=400;
                        notifySettlement(server,settlement,"Wave cleared. Next assault in 20 seconds.");
                        save(server);continue;
                    }
                    raid.intermission=Math.max(0,raid.intermission-20);
                    if(raid.intermission>0){save(server);continue;}
                    raid.wave++;
                    SpawnResult spawnResult = spawnWave(server, level, settlement, raid);
                    if (spawnResult.spawned() == 0) {
                        fail(server, data, settlement, raid, spawnResult.failure());
                        iterator.remove(); save(server); continue;
                    }
                    raid.lastWaveSpawned = now;
                    raid.nextActionAt = now + 1200L;
                    level.playSound(null, settlement.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0F, 1.0F);
                    notifySettlement(server, settlement, "Wave " + raid.wave + "/" + raid.totalWaves + " is approaching!");
                    save(server);
                }
            }
        }
    }

    private static SpawnResult spawnWave(MinecraftServer server, ServerLevel level,
                                  SettlementData.Settlement settlement, Raid raid) {
        int style = raidStyle(raid);
        int requested = Math.min(40, 6 + raid.targetTier * 2 + (raid.wave - 1) * 3
            + raid.campaignRank / 2 + (raid.promotion ? 3 : 0) + (style == 0 ? 3 : 0));
        int spawned = 0;
        SettlementData data = SettlementData.get(server);
        SpawnDiagnostics diagnostics = new SpawnDiagnostics();
        Set<BlockPos> reservedSpawns = new HashSet<>();

        for (int i = 0; i < requested; i++) {
            EntityType<? extends Mob> type = mobFor(raid, i);
            List<BlockPos> candidates = findSpawnCandidates(level, data, settlement, raid,
                i, requested, reservedSpawns, server, diagnostics);
            int attempts = 0;

            for (BlockPos candidate : candidates) {
                if (attempts++ >= MAX_SPAWN_CANDIDATE_ATTEMPTS) break;
                diagnostics.spawnCandidatesTried++;

                Mob mob = type.create(level);
                if (mob == null) {
                    diagnostics.entityCreationFailures++;
                    break;
                }

                mob.moveTo(candidate.getX() + 0.5D, candidate.getY(), candidate.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
                mob.addTag(SettlementDifficulty.RAID_TAG);
                mob.addTag(raid.tag());
                EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(candidate),
                    MobSpawnType.EVENT, null);
                SettlementDifficulty.applyRaidMob(mob, SettlementTier.values()[Math.max(0,
                    Math.min(SettlementTier.values().length - 1, raid.targetTier))]);
                AttributeInstance campaignHealth = mob.getAttribute(Attributes.MAX_HEALTH);
                if (campaignHealth != null) {
                    campaignHealth.setBaseValue(Math.min(180D, campaignHealth.getBaseValue() *
                        (1.0D + raid.campaignRank * 0.035D + (raid.promotion ? 0.18D : 0D))));
                    mob.setHealth((float)campaignHealth.getValue());
                }
                AttributeInstance followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
                if (followRange != null) followRange.setBaseValue(128.0D);

                if (!isSafeSpawnPosition(level, mob, mob.blockPosition())) {
                    diagnostics.preSpawnCollisionRejections++;
                    if (diagnostics.preSpawnCollisionRejections <= 3) {
                        sendRaidDebugParticle(server, level, settlement, candidate, ParticleTypes.SMOKE, diagnostics);
                    }
                    mob.discard();
                    continue;
                }

                mob.addTag(raid.pendingRouteTag());
                mob.setPersistenceRequired();
                if (mob instanceof net.minecraft.world.entity.monster.Zombie || mob instanceof net.minecraft.world.entity.monster.AbstractSkeleton) {
                    if (mob.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) {
                        mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHAINMAIL_HELMET));
                        mob.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0.0F);
                    }
                }
                if (raid.wave == raid.totalWaves && i == 0) {
                    mob.addTag(raid.tag()+"_commander");
                    mob.setCustomName(Component.literal(styleName(raid)+" Commander"));
                    mob.setCustomNameVisible(true);
                    AttributeInstance commanderHealth = mob.getAttribute(Attributes.MAX_HEALTH);
                    if (commanderHealth != null) {
                        commanderHealth.setBaseValue(Math.min(180D, commanderHealth.getBaseValue()*1.5D));
                        mob.setHealth((float)commanderHealth.getValue());
                    }
                }

                if (!level.addFreshEntity(mob)) {
                    diagnostics.entityAddFailures++;
                    mob.discard();
                    continue;
                }

                // Spawn hooks can alter an entity after insertion. Validate its real, in-world
                // bounding box and rebuild its route from its actual position before counting it.
                if (!mob.isAlive() || !isSafeSpawnPosition(level, mob, mob.blockPosition())) {
                    diagnostics.postSpawnCollisionRejections++;
                    if (diagnostics.postSpawnCollisionRejections <= 3) {
                        sendRaidDebugParticle(server, level, settlement, mob.blockPosition(),
                            ParticleTypes.SMOKE, diagnostics);
                    }
                    mob.discard();
                    continue;
                }

                reservedSpawns.add(candidate);
                spawned++;
                diagnostics.spawned++;
                sendRaidDebugParticle(server, level, settlement, candidate, ParticleTypes.END_ROD, diagnostics);
                break;
            }
        }

        if (spawned == 0) {
            return new SpawnResult(0, diagnostics.failureMessage());
        }

        raid.waveSpawned = spawned;
        raid.waveDeaths = 0;
        raid.routeFailures = 0;
        notifySettlement(server, settlement, "Wave "+raid.wave+": "+styleName(raid)+" — "+spawned+" raiders approaching.");
        return new SpawnResult(spawned, "");
    }

    private static List<BlockPos> findSpawnCandidates(ServerLevel level, SettlementData data,
            SettlementData.Settlement settlement, Raid raid, int index, int count,
            Set<BlockPos> reservedSpawns, MinecraftServer server, SpawnDiagnostics diagnostics) {
        List<BlockPos> candidates = new ArrayList<>();
        int targetRadius = raid.promotion
            ? SettlementTier.values()[Math.max(0, Math.min(SettlementTier.values().length - 1, raid.targetTier))].radius
            : settlement.territoryRadius();
        int spawnBoundary = Math.min(targetRadius, 96);
        double rotation = ((raid.id.getLeastSignificantBits() & 0xFFFFL) / 65536.0D)
            * Math.PI * 2.0D + raid.wave * 0.173D
            + Math.PI * 2.0D * index / Math.max(1, count);
        Set<Long> visitedColumns = new HashSet<>();

        for (int ring = 0; ring < SPAWN_SEARCH_RINGS; ring++) {
            int radius = SettlementMath.raidSpawnRadius(spawnBoundary, ring, SPAWN_SEARCH_RINGS);
            for (int sample = 0; sample < SPAWN_SAMPLES_PER_RING; sample++) {
                // Golden-angle spacing makes even the first few candidates cover the full valley.
                double angle = rotation + sample * (Math.PI * (3.0D - Math.sqrt(5.0D)))
                    + ring * 0.37D;
                int x = settlement.center.getX() + (int)Math.round(Math.cos(angle) * radius);
                int z = settlement.center.getZ() + (int)Math.round(Math.sin(angle) * radius);
                long columnKey = ((long)x << 32) ^ (z & 0xFFFFFFFFL);
                if (!visitedColumns.add(columnKey)) continue;
                diagnostics.columnsChecked++;

                BlockPos columnProbe = new BlockPos(x, settlement.center.getY(), z);
                if (!level.hasChunkAt(columnProbe)) {
                    diagnostics.unloadedColumns++;
                    continue;
                }

                // Keep the assault ring close enough to stay in loaded terrain. Larger kingdoms
                // allow raiders to approach from their outer districts instead of requiring chunks
                // beyond a 256-block claim to be loaded.
                SettlementData.Settlement claimAtColumn = data.findAt(level.dimension().location(), columnProbe);
                if (SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                        x, z, spawnBoundary + 8)
                    || (claimAtColumn != null && !claimAtColumn.id.equals(settlement.id))) {
                    diagnostics.claimRejectedColumns++;
                    continue;
                }

                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int scanTop = Math.min(surfaceY, level.getMaxBuildHeight() - 3);
                int scanBottom = Math.max(level.getMinBuildHeight() + 1,
                    scanTop - SPAWN_SURFACE_SCAN_DEPTH);
                List<BlockPos> surfaces = new ArrayList<>(MAX_SURFACES_PER_COLUMN);
                BlockPos lowestSurface = null;
                int lastAddedY = Integer.MAX_VALUE;

                // A heightmap can land on a tree trunk, ledge or overhang. Probe downward as
                // well so a usable valley floor or lower terrace is not hidden by high terrain.
                for (int y = scanTop; y >= scanBottom; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getFluidState(pos).isEmpty()
                        || !level.getFluidState(pos.above()).isEmpty()) continue;
                    BlockPos below = pos.below();
                    if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;

                    lowestSurface = pos;
                    if ((surfaces.isEmpty() || lastAddedY - y >= 8)
                        && surfaces.size() < MAX_SURFACES_PER_COLUMN - 1) {
                        surfaces.add(pos);
                        lastAddedY = y;
                    }
                }

                if (lowestSurface != null && !surfaces.contains(lowestSurface)) {
                    surfaces.add(lowestSurface);
                }
                if (surfaces.isEmpty()) {
                    diagnostics.noWalkableSurfaceColumns++;
                    if (diagnostics.noWalkableSurfaceColumns <= 3) {
                        sendRaidDebugParticle(server, level, settlement,
                            new BlockPos(x, Math.max(level.getMinBuildHeight() + 1, scanTop), z),
                            ParticleTypes.SMOKE, diagnostics);
                    }
                    continue;
                }

                for (BlockPos pos : surfaces) {
                    SettlementData.Settlement claimAtSurface = data.findAt(level.dimension().location(), pos);
                    if ((claimAtSurface != null && !claimAtSurface.id.equals(settlement.id))
                        || isNearReservedSpawn(pos, reservedSpawns)) {
                        diagnostics.claimRejectedColumns++;
                        continue;
                    }
                    candidates.add(pos);
                    diagnostics.safeGroundCandidates++;
                }
            }
        }

        candidates.sort(Comparator
            .comparingInt((BlockPos pos) -> Math.abs(pos.getY() - settlement.center.getY()))
            .thenComparingDouble(pos -> horizontalDistanceSquared(pos, settlement.center)));
        return candidates;
    }

    private static double horizontalDistanceSquared(BlockPos a, BlockPos b) {
        double dx = (double)a.getX() - b.getX();
        double dz = (double)a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static boolean isNearReservedSpawn(BlockPos candidate, Set<BlockPos> reservedSpawns) {
        for (BlockPos reserved : reservedSpawns) {
            long dx = (long)candidate.getX() - reserved.getX();
            long dz = (long)candidate.getZ() - reserved.getZ();
            if (dx * dx + dz * dz < 64L) return true;
        }
        return false;
    }

    private static boolean isSafeSpawnPosition(ServerLevel level, Mob mob, BlockPos feetPosition) {
        if (feetPosition.getY() <= level.getMinBuildHeight()
            || feetPosition.getY() + Math.ceil(mob.getBbHeight()) >= level.getMaxBuildHeight()) return false;
        BlockPos below = feetPosition.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        int fluidCheckHeight = Math.max(1, (int)Math.ceil(mob.getBbHeight()));
        for (int dy = 0; dy < fluidCheckHeight; dy++) {
            if (!level.getFluidState(feetPosition.above(dy)).isEmpty()) return false;
        }
        return level.noCollision(mob, mob.getBoundingBox());
    }

    private static ApproachPath findApproachPath(ServerLevel level, Mob mob,
            SettlementData.Settlement settlement, SpawnDiagnostics diagnostics) {
        List<BlockPos> targets = new ArrayList<>();
        for (int[] offset : SettlementMath.raidApproachOffsets()) {
            int x = settlement.center.getX() + offset[0];
            int z = settlement.center.getZ() + offset[1];
            if (!level.hasChunkAt(new BlockPos(x, settlement.center.getY(), z))) continue;
            // Use each approach column's actual surface height. This handles sloped ground,
            // terraces and valley floors rather than assuming the core's Y level surrounds it.
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos target = new BlockPos(x, y, z);
            if (y <= level.getMinBuildHeight() + 1
                || !level.getFluidState(target).isEmpty()
                || !level.getBlockState(target.below()).isFaceSturdy(level, target.below(), Direction.UP)) continue;
            AABB targetBox = mob.getBoundingBox().move(
                target.getX() + 0.5D - mob.getX(),
                target.getY() - mob.getY(),
                target.getZ() + 0.5D - mob.getZ());
            if (!level.noCollision(mob, targetBox)) continue;
            targets.add(target);
        }
        BlockPos from = mob.blockPosition();
        targets.sort(Comparator.comparingDouble(target -> from.distSqr(target)));

        for (BlockPos target : targets) {
            if (diagnostics != null) diagnostics.pathChecks++;
            Path path = mob.getNavigation().createPath(target, 0);
            if (path != null && path.canReach()) return new ApproachPath(path, target);
            if (diagnostics != null) diagnostics.unreachableRouteTargets++;
        }
        return null;
    }

    private static void sendRaidDebugParticle(MinecraftServer server, ServerLevel level,
            SettlementData.Settlement settlement, BlockPos pos, ParticleOptions particle,
            SpawnDiagnostics diagnostics) {
        if (diagnostics.debugParticles >= MAX_DEBUG_PARTICLES) return;
        diagnostics.debugParticles++;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!settlement.isMember(player.getUUID()) || player.level() != level) continue;
            level.sendParticles(player, particle, true,
                pos.getX() + 0.5D, pos.getY() + 0.65D, pos.getZ() + 0.5D,
                2, 0.12D, 0.12D, 0.12D, 0.01D);
        }
    }

    private record ApproachPath(Path path, BlockPos target) {}
    private record SpawnResult(int spawned, String failure) {}

    private static final class SpawnDiagnostics {
        int columnsChecked;
        int unloadedColumns;
        int claimRejectedColumns;
        int noWalkableSurfaceColumns;
        int safeGroundCandidates;
        int spawnCandidatesTried;
        int preSpawnCollisionRejections;
        int candidatesWithoutRoute;
        int unreachableRouteTargets;
        int entityCreationFailures;
        int entityAddFailures;
        int postSpawnCollisionRejections;
        int postSpawnRouteFailures;
        int navigationStartFailures;
        int spawned;
        int debugParticles;
        int pathChecks;

        String successMessage(int requested, int deployed) {
            return "Raid spawn check: spawned " + deployed + "/" + requested
                + " raiders on safe ground; checked " + columnsChecked + " terrain columns and found "
                + safeGroundCandidates + " ground candidates. End Rod marks spawn points; "
                + "raiders validate their ground routes after their first world tick.";
        }

        String failureMessage() {
            String counts = " Diagnostics: " + columnsChecked + " terrain columns checked ("
                + unloadedColumns + " unloaded, " + noWalkableSurfaceColumns + " without solid footing, "
                + claimRejectedColumns + " protected/overlapping), " + safeGroundCandidates
                + " ground candidates, " + preSpawnCollisionRejections + " mob-collision rejects, "
                + candidatesWithoutRoute + " unreachable candidates, " + postSpawnCollisionRejections
                + " post-spawn collision rejects, " + postSpawnRouteFailures + " post-spawn route failures, "
                + entityAddFailures + " entity-add rejects and " + pathChecks + " path checks.";
            if (safeGroundCandidates == 0) {
                return "Raid spawn failed: no safe, loaded ground was found outside the next-tier territory. "
                    + "No walls or terraforming are required. Keep the surrounding valley chunks loaded and retry."
                    + counts;
            }
            if (postSpawnRouteFailures > 0 || postSpawnCollisionRejections > 0
                || navigationStartFailures > 0) {
                return "Raid spawn failed: routes looked valid before insertion, but one or more entities "
                    + "failed their in-world collision or navigation check. No raiders were retained."
                    + counts;
            }
            if (preSpawnCollisionRejections > 0) {
                return "Raid spawn failed: candidate terrain existed, but mob-sized collision checks rejected "
                    + "the available positions. No terrain was changed."
                    + counts;
            }
            return "Raid spawn failed: no raider entity could be added to the world. Check the server log "
                + "for spawn-event rejection details." + counts;
        }
    }

    @SuppressWarnings("unchecked")
    /** Stable seed-based assault rosters, with additional factions unlocked by tier. */
    private static int raidStyle(Raid raid) {
        int available = Math.min(8, 4 + raid.targetTier);
        return Math.floorMod(raid.id.hashCode() + raid.wave + raid.campaignRank, available);
    }
    private static String styleName(Raid raid) {
        return switch(raidStyle(raid)) {
            case 0 -> "Undead horde";
            case 1 -> "Illager company";
            case 2 -> "Spider swarm";
            case 3 -> "Bone legion";
            case 4 -> "Mixed warband";
            case 5 -> "Nether legion";
            case 6 -> "Siege beasts";
            default -> "Dark legion";
        };
    }
    private static EntityType<? extends Mob> mobFor(Raid raid, int index) {
        int style = raidStyle(raid);
        boolean finalWave = raid.wave == raid.totalWaves;
        if (finalWave && index == 0) {
            return switch(style) {
                case 0 -> EntityType.HUSK;
                case 1 -> raid.targetTier >= 4 ? EntityType.EVOKER : EntityType.VINDICATOR;
                case 2 -> EntityType.SPIDER;
                case 3 -> EntityType.SKELETON;
                case 4 -> EntityType.VINDICATOR;
                case 5 -> EntityType.WITHER_SKELETON;
                case 6 -> EntityType.RAVAGER;
                default -> EntityType.EVOKER;
            };
        }
        return switch(style) {
            case 0 -> index%5==0 ? EntityType.SKELETON : index%3==0 ? EntityType.HUSK : EntityType.ZOMBIE;
            case 1 -> index%4==0 && raid.wave>=2 ? EntityType.VINDICATOR : EntityType.PILLAGER;
            case 2 -> index%4==0 ? EntityType.SKELETON : index%5==0 && raid.targetTier>=1 ? EntityType.CAVE_SPIDER : EntityType.SPIDER;
            case 3 -> index%4==0 ? EntityType.HUSK : raid.targetTier>=2 && index%5==0 ? EntityType.STRAY : EntityType.SKELETON;
            case 4 -> switch(index%5) {case 0 -> EntityType.VINDICATOR;case 1 -> EntityType.HUSK;case 2 -> EntityType.SKELETON;case 3 -> EntityType.WITCH;default -> EntityType.PILLAGER;};
            case 5 -> index%4==0 ? EntityType.WITHER_SKELETON : index%3==0 ? EntityType.ZOMBIE : EntityType.HUSK;
            case 6 -> index%7==0 ? EntityType.RAVAGER : index%4==0 ? EntityType.VINDICATOR : EntityType.PILLAGER;
            default -> index%8==0 ? EntityType.EVOKER : index%5==0 ? EntityType.WITCH : index%3==0 ? EntityType.WITHER_SKELETON : EntityType.STRAY;
        };
    }

    private static boolean hasNearbyMember(MinecraftServer server, SettlementData.Settlement settlement) {
        double range = settlement.territoryRadius() + 96.0D;
        double rangeSquared = range * range;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (settlement.isMember(player.getUUID())
                && player.level().dimension().location().equals(settlement.dimension)
                && player.distanceToSqr(settlement.center.getX() + 0.5D,
                    settlement.center.getY() + 0.5D, settlement.center.getZ() + 0.5D) <= rangeSquared) return true;
        }
        return false;
    }

    private static int raidSpawnBoundary(SettlementData.Settlement settlement, Raid raid) {
        int targetRadius = raid.promotion
            ? SettlementTier.values()[Math.max(0, Math.min(SettlementTier.values().length - 1, raid.targetTier))].radius
            : settlement.territoryRadius();
        return Math.min(targetRadius, 96);
    }

    private static List<Mob> activeMobs(ServerLevel level, SettlementData.Settlement settlement, Raid raid) {
        int radius = raidSpawnBoundary(settlement, raid) + 160;
        AABB area = new AABB(settlement.center).inflate(radius, 48.0D, radius);
        return level.getEntitiesOfClass(Mob.class, area, mob -> mob.getTags().contains(raid.tag()) && mob.isAlive());
    }

    private static void runDefenses(ServerLevel level, SettlementData.Settlement settlement,
                                    Raid raid, List<Mob> mobs, long now) {
        if (mobs.isEmpty()) return;
        List<BlockPos> ballistas = settlement.positions("ballista");
        if (!ballistas.isEmpty() && now - raid.lastBallistaTick >= 30L) {
            raid.lastBallistaTick = now;
            for (BlockPos pos : ballistas) {
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(SettlementBlocks.BALLISTA.get())) continue;
                if(!BuildingRequirements.evaluate(level,settlement,pos,"ballista").complete())continue;
                int upgrade = settlement.ballistaLevel(pos);
                double range = switch (upgrade) {
                    case 2 -> 26.0D;
                    case 3 -> 34.0D;
                    case 4 -> 42.0D;
                    default -> 18.0D;
                };
                float damage = switch (upgrade) {
                    case 2 -> 7.0F;
                    case 3 -> 10.0F;
                    case 4 -> 14.0F;
                    default -> 4.0F;
                };
                BlockPos firingPosition = new BlockPos(pos.getX(), settlement.towerPlatformY(pos) + 1, pos.getZ());
                Mob target = defenseTarget(level,mobs,firingPosition,settlement.center,range);
                if (target != null) {
                    target.hurt(level.damageSources().magic(), damage);
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.8D,
                        target.getZ(), 4 + upgrade * 2, 0.2D, 0.2D, 0.2D, 0.05D);
                }
            }
        }

    }

    private static void runCommanderAbility(ServerLevel level,SettlementData.Settlement s,Raid raid,List<Mob> mobs){
        for(Mob commander:mobs){
            if(!commander.isAlive()||!commander.getTags().contains(raid.tag()+"_commander"))continue;
            int style=raidStyle(raid);
            int affected=0;
            for(Mob ally:mobs){
                if(!ally.isAlive()||ally.distanceToSqr(commander)>144D||affected>=12)continue;
                switch(style){
                    case 0 -> ally.heal(2F+raid.targetTier*0.5F);
                    case 1 -> ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,100,0));
                    case 2 -> ally.addEffect(new MobEffectInstance(MobEffects.JUMP,100,0));
                    case 3 -> ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,100,0));
                    case 4 -> ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,100,0));
                    case 5 -> ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,120,0));
                    case 6 -> ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,100,1));
                    default -> ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION,100,1));
                }
                affected++;
            }
            if(style==2||style==5||style==6||style==7){
                for(ServerPlayer p:level.players()){
                    if(!s.isMember(p.getUUID())||p.isCreative()||p.isSpectator()||p.distanceToSqr(commander)>36D||!commander.hasLineOfSight(p))continue;
                    switch(style){
                        case 2 -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,0));
                        case 5 -> p.addEffect(new MobEffectInstance(MobEffects.WITHER,60,0));
                        case 6 -> p.knockback(0.75D,commander.getX()-p.getX(),commander.getZ()-p.getZ());
                        default -> p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,80,0));
                    }
                }
            }
            level.sendParticles(ParticleTypes.ENCHANT,commander.getX(),commander.getY()+1,commander.getZ(),24,1,0.8,1,0.1);
        }
    }

    public static void recordRaidDeath(net.minecraft.world.entity.LivingEntity entity){
        if(!(entity.level() instanceof ServerLevel level)||!entity.getTags().contains(SettlementDifficulty.RAID_TAG))return;
        RaidStore.get(level.getServer());
        for(Raid raid:RAIDS.values()){
            if(!entity.getTags().contains(raid.tag()))continue;
            if(entity.getTags().contains(raid.tag()+"_death_counted"))return;
            entity.addTag(raid.tag()+"_death_counted");
            raid.waveDeaths=Math.min(raid.waveSpawned,raid.waveDeaths+1);
            save(level.getServer());return;
        }
    }

    private static Mob defenseTarget(ServerLevel level,List<Mob> mobs,BlockPos firing,BlockPos core,double range) {
        Mob best=null; double distance=Double.MAX_VALUE;
        var origin=net.minecraft.world.phys.Vec3.atCenterOf(firing);
        for(Mob mob:mobs){
            if(!mob.isAlive()||mob.distanceToSqr(origin.x,origin.y,origin.z)>range*range)continue;
            double d=mob.distanceToSqr(core.getX()+0.5,core.getY()+0.5,core.getZ()+0.5);
            if(d>=distance)continue;
            if(level.clip(new net.minecraft.world.level.ClipContext(origin,mob.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,mob)).getType()
                !=net.minecraft.world.phys.HitResult.Type.MISS)continue;
            best=mob;distance=d;
        }
        return best;
    }

    private static Mob nearestHorizontal(List<Mob> mobs, BlockPos pos, double range) {
        Mob closest = null;
        double best = range * range;
        for (Mob mob : mobs) {
            double dx = mob.getX() - (pos.getX() + 0.5D);
            double dz = mob.getZ() - (pos.getZ() + 0.5D);
            double horizontal = dx * dx + dz * dz;
            if (horizontal < best && Math.abs(mob.getY() - pos.getY()) <= 24.0D) {
                best = horizontal;
                closest = mob;
            }
        }
        return closest;
    }

    private static Mob nearest(List<Mob> mobs, BlockPos pos, double range) {
        Mob closest = null;
        double best = range * range;
        for (Mob mob : mobs) {
            double distance = mob.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            if (distance < best) { best = distance; closest = mob; }
        }
        return closest;
    }

    public static void recordRecruitKill(ServerPlayer player, net.minecraft.world.entity.Entity entity) {
        SettlementData data = SettlementData.get(player.server);
        for (Raid raid : RAIDS.values()) {
            if (!entity.getTags().contains(raid.tag())) continue;
            SettlementData.Settlement s = data.get(raid.settlement);
            if (s != null && s.isMember(player.getUUID())) data.recruitRaidKill(player, s, raid.id);
            break;
        }
    }

    private static void win(MinecraftServer server, SettlementData data,
                            SettlementData.Settlement settlement, Raid raid) {
        removeBossBar(raid);
        clearRaidHud(server, settlement);
        data.recordRaidVictory(settlement);
        int coinReward = 3 + raid.targetTier * 3 + raid.campaignRank + (raid.promotion?8:0);
        for (java.util.UUID memberId : settlement.members.keySet()) {
            ServerPlayer member = server.getPlayerList().getPlayer(memberId);
            if (member != null && member.level().dimension().location().equals(settlement.dimension)
                    && member.distanceToSqr(settlement.center.getX() + 0.5D, settlement.center.getY() + 0.5D,
                        settlement.center.getZ() + 0.5D) <= 128.0D * 128.0D) {
                data.recruitRaidWin(member, settlement, raid.id);
                SettlementEconomy.giveCoins(member, coinReward);
                member.giveExperiencePoints(8 + raid.targetTier*6 + raid.campaignRank*2);
                KingdomGearEvents.raidReward(member, raid.targetTier);
            }
        }
        if (raid.promotion && data.upgrade(settlement)) {
            SettlementEconomy.get(server).recordSettlementDefense(settlement);
            data.clearPromotionPaid(settlement);
            int experienceReward = 15 * raid.targetTier;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (settlement.isMember(player.getUUID())
                    && player.level().dimension().location().equals(settlement.dimension)) {
                    player.giveExperiencePoints(experienceReward);
                }
            }
            notifySettlement(server, settlement, "VICTORY! " + settlement.name + " has advanced to "
                + settlement.tier().label + ". Members earned " + experienceReward + " XP.");
        } else if (raid.promotion) {
            notifySettlement(server, settlement, "VICTORY! The settlement survived the promotion challenge, but another requirement changed before advancement. Your project materials remain invested.");
        } else {
            SettlementEconomy.get(server).recordSettlementDefense(settlement);
            notifySettlement(server, settlement, "VICTORY! The settlement survived every wave. Preparation raids: "
                + settlement.tierRaidVictories() + "/" + settlement.tier().standardRaidsRequired()
                + ". Renown: " + data.renownLabel(settlement) + ".");
        }
        SettlementNetworking.sendKingdomMapToAll(server);
        SettlementNetworking.sendTownCenterToMembers(server, settlement);
        removeRaidMobs(server, settlement, raid);
    }

    private static void fail(MinecraftServer server, SettlementData data,
                             SettlementData.Settlement settlement, Raid raid, String message) {
        removeBossBar(raid);
        clearRaidHud(server, settlement);
        notifySettlement(server, settlement, message + " Current Town Center integrity: "
            + Math.round(settlement.coreIntegrity()) + "/" + Math.round(settlement.maxCoreIntegrity()) + ".");
        SettlementNetworking.sendTownCenterToMembers(server, settlement);
        removeRaidMobs(server, settlement, raid);
    }

    private static void syncBossBar(MinecraftServer server, SettlementData.Settlement settlement, Raid raid) {
        ServerBossEvent bar = BARS.computeIfAbsent(raid.id, id -> new ServerBossEvent(
            Component.literal(settlement.name + " — Raid approaching"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
        String phase = raid.wave == 0 ? "Preparation (" + Math.max(0L, raid.nextActionAt / 20L) + "s)" : raid.intermission>0?"Next wave in "+raid.intermission/20+"s":"Wave " + raid.wave + "/" + raid.totalWaves;
        bar.setName(Component.literal(settlement.name + " — " + phase + " — Town Center "
            + Math.round(settlement.coreIntegrity()) + "/" + Math.round(settlement.maxCoreIntegrity())));
        bar.setProgress(Math.max(0.0F, Math.min(1.0F, settlement.coreIntegrity() / settlement.maxCoreIntegrity())));
        bar.setVisible(true);
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (settlement.isMember(online.getUUID()) && online.level().dimension().location().equals(settlement.dimension)) {
                if (!bar.getPlayers().contains(online)) bar.addPlayer(online);
            } else if (bar.getPlayers().contains(online)) {
                bar.removePlayer(online);
            }
        }
    }

    private static void removeBossBar(Raid raid) {
        ServerBossEvent bar = BARS.remove(raid.id);
        if (bar != null) {
            bar.setVisible(false);
            bar.removeAllPlayers();
        }
    }

    private static void removeRaidMobs(MinecraftServer server, SettlementData.Settlement settlement, Raid raid) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, raid.dimension));
        if (level == null) return;
        int radius = raidSpawnBoundary(settlement, raid) + 160;
        AABB area = new AABB(settlement.center).inflate(radius, 48.0D, radius);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m.getTags().contains(raid.tag()))) mob.discard();
    }

    private static void syncRaidHud(MinecraftServer server, SettlementData.Settlement settlement, Raid raid) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, raid.dimension));
        int enemies = level == null ? 0 : activeMobs(level, settlement, raid).size();
        long now = server.overworld().getGameTime();
        String phase = raid.wave == 0 ? "Preparation" : raid.intermission>0?"Intermission":"Wave " + raid.wave;
        int seconds = raid.wave == 0 ? (int)Math.max(0L, raid.nextActionAt / 20L) : raid.intermission/20;
        SettlementNetworking.RaidHudS2C status = new SettlementNetworking.RaidHudS2C(true,
            settlement.name, phase, raid.wave, raid.totalWaves, Math.round(settlement.coreIntegrity()),
            Math.round(settlement.maxCoreIntegrity()), enemies, seconds);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (settlement.isMember(player.getUUID())
                && player.level().dimension().location().equals(settlement.dimension)) {
                SettlementNetworking.sendRaidHud(player, status);
            }
        }
    }

    private static void clearRaidHud(MinecraftServer server, SettlementData.Settlement settlement) {
        SettlementNetworking.RaidHudS2C inactive = new SettlementNetworking.RaidHudS2C(false,
            settlement.name, "", 0, 0, Math.round(settlement.coreIntegrity()),
            Math.round(settlement.maxCoreIntegrity()), 0, 0);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (settlement.isMember(player.getUUID())
                && player.level().dimension().location().equals(settlement.dimension)) {
                SettlementNetworking.sendRaidHud(player, inactive);
            }
        }
    }

    private static void notifySettlement(MinecraftServer server, SettlementData.Settlement settlement, String message) {
        String upper = message.toUpperCase(Locale.ROOT);
        int tone = upper.contains("VICTORY") ? 1
            : upper.contains("CRITICAL") || upper.contains("FAILED") || upper.contains("OVERWHELMED") ? 3
            : upper.contains("WARNING") || upper.contains("APPROACH") ? 2 : 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!settlement.isMember(player.getUUID())) continue;
            player.sendSystemMessage(Component.literal("[Settlement Raid] " + message));
            SettlementNetworking.sendNotice(player, "SETTLEMENT RAID", message, tone);
        }
    }

    private static void save(MinecraftServer server) {
        RaidStore.get(server).set(RAIDS);
    }

    private static final class RaidStore extends net.minecraft.world.level.saveddata.SavedData {
        private static final String NAME = DATA_NAME;
        private static RaidStore current;
        private final Map<UUID, Raid> saved = new LinkedHashMap<>();
        static RaidStore get(MinecraftServer server) {
            RaidStore store = server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(RaidStore::new, RaidStore::load), NAME);
            store.saved.clear();
            store.saved.putAll(RAIDS);
            return store;
        }
        void set(Map<UUID, Raid> raids) {
            saved.clear(); saved.putAll(raids); setDirty();
        }
        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Raid r : saved.values()) {
                CompoundTag t = new CompoundTag();
                t.putUUID("id", r.id); t.putUUID("settlement", r.settlement); t.putUUID("owner", r.owner);
                t.putString("dimension", r.dimension.toString()); t.putLong("startedAt", r.startedAt);
                t.putLong("nextActionAt", r.nextActionAt); t.putInt("wave", r.wave); t.putInt("totalWaves", r.totalWaves);
                t.putInt("targetTier", r.targetTier); t.putBoolean("promotion", r.promotion);
                t.putLong("lastWaveSpawned", r.lastWaveSpawned); t.putLong("lastCoreHit", r.lastCoreHit);
                t.putLong("lastBallistaTick", r.lastBallistaTick); t.putLong("lastTrapTick", r.lastTrapTick);
                t.putLong("activeTicks", r.activeTicks);
                t.putInt("waveSpawned", r.waveSpawned);t.putInt("waveDeaths",r.waveDeaths);
                t.putInt("campaignRank", r.campaignRank);t.putInt("intermission",r.intermission);
                t.putInt("routeFailures", r.routeFailures);
                list.add(t);
            }
            tag.putInt("schemaVersion", 2);
            tag.put("raids", list);
            return tag;
        }
        static RaidStore load(CompoundTag tag, HolderLookup.Provider registries) {
            RaidStore store = new RaidStore();
            boolean legacy = !tag.contains("schemaVersion");
            ListTag list = tag.getList("raids", Tag.TAG_COMPOUND);
            for (int i=0;i<list.size();i++) {
                CompoundTag t=list.getCompound(i);
                Raid r = new Raid(t.getUUID("id"),t.getUUID("settlement"),t.getUUID("owner"),
                    ResourceLocation.parse(t.getString("dimension")),t.getLong("startedAt"),t.getLong("nextActionAt"),
                    t.getInt("wave"),t.getInt("totalWaves"),legacy
                        ? (t.getBoolean("promotion")
                            ? switch (t.getInt("targetTier")) {
                                case 1 -> SettlementTier.FRONTIER.ordinal();
                                case 2 -> SettlementTier.ASCENT.ordinal();
                                case 3 -> SettlementTier.SUMMIT.ordinal();
                                default -> SettlementTier.fromLegacyOrdinal(t.getInt("targetTier")).ordinal();
                              }
                            : SettlementTier.fromLegacyOrdinal(t.getInt("targetTier")).ordinal())
                        : Math.max(0, Math.min(SettlementTier.values().length - 1, t.getInt("targetTier"))),t.getBoolean("promotion"),
                    t.getLong("lastWaveSpawned"),t.getLong("lastCoreHit"));
                r.lastBallistaTick=t.getLong("lastBallistaTick"); r.lastTrapTick=t.getLong("lastTrapTick");
                r.activeTicks=t.getLong("activeTicks");
                r.intermission=Math.max(0,Math.min(400,t.getInt("intermission")));
                r.campaignRank=Math.max(0,Math.min(15,t.getInt("campaignRank")));
                r.waveSpawned=t.getInt("waveSpawned"); r.waveDeaths=t.getInt("waveDeaths"); r.routeFailures=t.getInt("routeFailures");
                store.saved.put(r.id,r);
                RAIDS.put(r.id,r);
            }
            return store;
        }
    }

    private static final class Raid {
        final UUID id, settlement, owner;
        final ResourceLocation dimension;
        final long startedAt;
        long nextActionAt;
        int wave;
        final int totalWaves, targetTier;
        final boolean promotion;
        long lastWaveSpawned, lastCoreHit, lastBallistaTick, lastTrapTick, activeTicks;
        int waveSpawned, waveDeaths, routeFailures, campaignRank, intermission;
        Raid(UUID id, UUID settlement, UUID owner, ResourceLocation dimension, long startedAt,
             long nextActionAt, int wave, int totalWaves, int targetTier, boolean promotion,
             long lastWaveSpawned, long lastCoreHit) {
            this.id=id; this.settlement=settlement; this.owner=owner; this.dimension=dimension;
            this.startedAt=startedAt; this.nextActionAt=nextActionAt; this.wave=wave;
            this.totalWaves=totalWaves; this.targetTier=targetTier; this.promotion=promotion;
            this.lastWaveSpawned=lastWaveSpawned; this.lastCoreHit=lastCoreHit;
        }
        String tag() { return "vh_raid_" + id.toString().replace("-", ""); }
        String pendingRouteTag() { return tag() + "_pending_route"; }
    }
}
