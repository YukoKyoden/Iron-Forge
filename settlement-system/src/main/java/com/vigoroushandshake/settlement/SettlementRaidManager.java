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
    private SettlementRaidManager() {}

    public static boolean startPromotion(ServerPlayer player, SettlementData.Settlement settlement) {
        MinecraftServer server = player.server;
        RaidStore.get(server);
        if (settlement == null || settlement.tier() == SettlementTier.KINGDOM
            || RAIDS.values().stream().anyMatch(r -> r.settlement.equals(settlement.id))) return false;
        SettlementTier next = settlement.tier().next();
        int waves = next.promotionWaves;
        if (waves <= 0) return false;
        long now = server.overworld().getGameTime();
        int towers = settlement.count("watchtower");
        Raid raid = new Raid(UUID.randomUUID(), settlement.id, player.getUUID(), settlement.dimension,
            now, 600L + towers * 200L, 0, waves, next.ordinal(), true, 0L, 0L);
        RAIDS.put(raid.id, raid);
        syncBossBar(server, settlement, raid);
        notifySettlement(server, settlement, "A promotion raid is approaching! " + waves
            + " waves will test your Town Center. Preparation time: " + (30 + towers * 10) + " seconds.");
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, settlement.dimension));
        if (level != null) level.playSound(null, settlement.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0F, 1.0F);
        if (settlement.positions("gatehouse").isEmpty()) {
            notifySettlement(server, settlement, "Raiders will seek natural paths to the Town Center. If your walls fully enclose it, register a Gatehouse Marker in a clear entrance.");
        }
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
            if (!hasNearbyMember(server, settlement)) continue;
            raid.activeTicks += 20L;

            if (raid.activeTicks > 12000L) {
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
                boolean coreThreat = false;
                for (Mob mob : mobs) {
                    if (!mob.isAlive()) continue;
                    if (mob.distanceToSqr(settlement.center.getX() + 0.5D, settlement.center.getY() + 0.5D,
                            settlement.center.getZ() + 0.5D) <= 16.0D) coreThreat = true;
                    if (mob.getTarget() == null || !mob.getTarget().isAlive()) {
                        BlockPos gate = nearestGatehouse(settlement, mob.blockPosition());
                        BlockPos goal = gate != null && mob.blockPosition().distSqr(gate) > 9.0D ? gate : settlement.center.above();
                        mob.getNavigation().moveTo(goal.getX() + 0.5D,
                            goal.getY() + 0.5D, goal.getZ() + 0.5D, 1.0D);
                    }
                }
                if (coreThreat && now - raid.lastCoreHit >= 40L) {
                    raid.lastCoreHit = now;
                    float before = settlement.coreIntegrity();
                    boolean destroyed = data.damageCore(settlement, 4.0F + raid.targetTier * 2.0F);
                    float after = settlement.coreIntegrity();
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
                if (mobs.isEmpty() && now - raid.lastWaveSpawned >= 40L) {
                    if (raid.wave >= raid.totalWaves) {
                        win(server, data, settlement, raid);
                        iterator.remove(); save(server); continue;
                    }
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
        int count = 1 + raid.wave + raid.targetTier;
        int spawned = 0;
        int safeLocations = 0;
        int pathChecks = 0;
        int unreachablePaths = 0;
        SettlementData data = SettlementData.get(server);
        for (int i = 0; i < count; i++) {
            EntityType<? extends Mob> type = mobFor(raid, i);
            Mob mob = type.create(level);
            if (mob == null) continue;
            AttributeInstance followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
            if (followRange != null) followRange.setBaseValue(128.0D);
            List<BlockPos> candidates = findSpawnCandidates(level, data, settlement, i, count);
            safeLocations += candidates.size();
            BlockPos spawn = null;
            Path reachablePath = null;
            boolean finalized = false;
            for (BlockPos candidate : candidates) {
                mob.moveTo(candidate.getX() + 0.5D, candidate.getY(), candidate.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
                if (!finalized) {
                    EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(candidate), MobSpawnType.EVENT, null);
                    followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
                    if (followRange != null) followRange.setBaseValue(128.0D);
                    finalized = true;
                }
                BlockPos gate = nearestGatehouse(settlement, candidate);
                BlockPos goal = gate == null ? settlement.center.above() : gate;
                pathChecks++;
                Path path = mob.getNavigation().createPath(goal, 0);
                if (path == null || !path.canReach()) {
                    if (gate != null) {
                        pathChecks++;
                        path = mob.getNavigation().createPath(settlement.center.above(), 0);
                    }
                }
                if (path == null || !path.canReach()) {
                    unreachablePaths++;
                    continue;
                }
                spawn = candidate;
                reachablePath = path;
                break;
            }
            if (spawn == null || reachablePath == null) {
                mob.discard();
                continue;
            }
            mob.addTag(raid.tag());
            mob.setPersistenceRequired();
            mob.setCustomName(Component.literal(raid.wave == raid.totalWaves ? "Raid Champion" : "Settlement Raider"));
            mob.setCustomNameVisible(raid.wave == raid.totalWaves);
            if (!level.addFreshEntity(mob)) {
                mob.discard();
                continue;
            }
            mob.getNavigation().moveTo(reachablePath, 1.0D + raid.targetTier * 0.1D);
            spawned++;
        }
        if (spawned == 0) {
            if (safeLocations == 0) {
                return new SpawnResult(0, "The raid could not find safe, loaded ground outside the settlement claim. Keep the surrounding area loaded and make sure the outer terrain has three clear blocks above solid ground.");
            }
            if (pathChecks > 0 && unreachablePaths > 0) {
                return new SpawnResult(0, "The raid found " + safeLocations + " safe ground locations, but none had a reachable path to the Town Center or Gatehouse. Try a Gatehouse Marker at a clear entrance; the terrain does not need to be flattened.");
            }
            return new SpawnResult(0, "The raid found possible spawn locations but could not create any raider entities. Check the server log for entity-spawn errors.");
        }
        return new SpawnResult(spawned, "");
    }

    private static List<BlockPos> findSpawnCandidates(ServerLevel level, SettlementData data,
            SettlementData.Settlement settlement, int index, int count) {
        List<BlockPos> candidates = new ArrayList<>();
        int baseRadius = settlement.tier().radius + 24;
        double startAngle = Math.PI * 2.0D * index / Math.max(1, count);
        double goldenAngle = Math.PI * (3.0D - Math.sqrt(5.0D));
        for (int search = 0; search < 48; search++) {
            double angle = startAngle + search * goldenAngle;
            int radius = baseRadius + (search % 5) * 5;
            int x = settlement.center.getX() + (int)Math.round(Math.cos(angle) * radius);
            int z = settlement.center.getZ() + (int)Math.round(Math.sin(angle) * radius);
            BlockPos chunkProbe = new BlockPos(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(chunkProbe)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.above(2))) continue;
            if (SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(), x, z,
                    settlement.tier().radius + 3)) continue;
            if (data.findAt(level.dimension().location(), pos) != null) continue;
            candidates.add(pos);
        }
        return candidates;
    }

    private record SpawnResult(int spawned, String failure) {}
    @SuppressWarnings("unchecked")
    private static EntityType<? extends Mob> mobFor(Raid raid, int index) {
        boolean finalWave = raid.wave == raid.totalWaves;
        if (finalWave && index == 0) {
            if (raid.targetTier >= 3) return (EntityType<? extends Mob>)EntityType.EVOKER;
            if (raid.targetTier == 2) return (EntityType<? extends Mob>)EntityType.RAVAGER;
            return (EntityType<? extends Mob>)EntityType.VINDICATOR;
        }
        if (finalWave && raid.targetTier >= 3 && index == 1) return (EntityType<? extends Mob>)EntityType.RAVAGER;
        if (raid.targetTier >= 2 && raid.wave >= 2 && index % 3 == 0) return (EntityType<? extends Mob>)EntityType.VINDICATOR;
        if (raid.targetTier >= 3 && raid.wave >= 3 && index % 4 == 0) return (EntityType<? extends Mob>)EntityType.WITCH;
        return (EntityType<? extends Mob>)EntityType.PILLAGER;
    }

    private static BlockPos findSpawn(ServerLevel level, SettlementData data, SettlementData.Settlement settlement, int index, int count, int attempt) {
        int radius = settlement.tier().radius + 18;
        for (int search = 0; search < 16; search++) {
            double angle = (Math.PI * 2.0D * index / Math.max(1, count)) + attempt * (Math.PI / 8.0D) + search * (Math.PI / 32.0D);
            int x = settlement.center.getX() + (int)Math.round(Math.cos(angle) * (radius + search % 3 * 4));
            int z = settlement.center.getZ() + (int)Math.round(Math.sin(angle) * (radius + search % 3 * 4));
            if (!level.hasChunkAt(new BlockPos(x, level.getMinBuildHeight(), z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.above(2))) continue;
            if (SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(), x, z, settlement.tier().radius + 3)) continue;
            if (data.findAt(level.dimension().location(), pos) != null) continue;
            return pos;
        }
        return null;
    }

    private static boolean hasNearbyMember(MinecraftServer server, SettlementData.Settlement settlement) {
        double range = settlement.tier().radius + 96.0D;
        double rangeSquared = range * range;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (settlement.isMember(player.getUUID())
                && player.level().dimension().location().equals(settlement.dimension)
                && player.distanceToSqr(settlement.center.getX() + 0.5D,
                    settlement.center.getY() + 0.5D, settlement.center.getZ() + 0.5D) <= rangeSquared) return true;
        }
        return false;
    }

    private static BlockPos nearestGatehouse(SettlementData.Settlement settlement, BlockPos from) {
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (BlockPos gate : settlement.positions("gatehouse")) {
            double distance = from.distSqr(gate);
            if (distance < best) { best = distance; nearest = gate; }
        }
        return nearest;
    }

    private static List<Mob> activeMobs(ServerLevel level, SettlementData.Settlement settlement, Raid raid) {
        int radius = settlement.tier().radius + 128;
        AABB area = new AABB(settlement.center).inflate(radius, 48.0D, radius);
        return level.getEntitiesOfClass(Mob.class, area, mob -> mob.getTags().contains(raid.tag()) && mob.isAlive());
    }

    private static void runDefenses(ServerLevel level, SettlementData.Settlement settlement,
                                    Raid raid, List<Mob> mobs, long now) {
        if (mobs.isEmpty()) return;
        if (now - raid.lastBallistaTick >= 30L) {
            raid.lastBallistaTick = now;
            for (BlockPos pos : settlement.positions("ballista")) {
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(SettlementBlocks.BALLISTA.get())) continue;
                Mob target = nearest(mobs, pos, 18.0D);
                if (target != null) {
                    target.hurt(level.damageSources().magic(), 4.0F);
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.8D,
                        target.getZ(), 4, 0.2D, 0.2D, 0.2D, 0.05D);
                }
            }
        }
        if (now - raid.lastTrapTick >= 60L) {
            raid.lastTrapTick = now;
            for (BlockPos pos : settlement.positions("trap")) {
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(SettlementBlocks.TRAP.get())) continue;
                Mob target = nearest(mobs, pos, 3.5D);
                if (target != null) {
                    target.hurt(level.damageSources().magic(), 6.0F);
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1, false, true));
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.4D,
                        target.getZ(), 6, 0.3D, 0.2D, 0.3D, 0.02D);
                }
            }
        }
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

    private static void win(MinecraftServer server, SettlementData data,
                            SettlementData.Settlement settlement, Raid raid) {
        removeBossBar(raid);
        if (raid.promotion && data.upgrade(settlement)) {
            data.recordPromotionWin(settlement);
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
        } else {
            notifySettlement(server, settlement, "VICTORY! The settlement survived every wave.");
        }
        removeRaidMobs(server, settlement, raid);
    }

    private static void fail(MinecraftServer server, SettlementData data,
                             SettlementData.Settlement settlement, Raid raid, String message) {
        removeBossBar(raid);
        notifySettlement(server, settlement, message + " Current Town Center integrity: "
            + Math.round(settlement.coreIntegrity()) + "/" + Math.round(settlement.maxCoreIntegrity()) + ".");
        removeRaidMobs(server, settlement, raid);
    }

    private static void syncBossBar(MinecraftServer server, SettlementData.Settlement settlement, Raid raid) {
        ServerBossEvent bar = BARS.computeIfAbsent(raid.id, id -> new ServerBossEvent(
            Component.literal(settlement.name + " — Raid approaching"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
        String phase = raid.wave == 0 ? "Preparation (" + Math.max(0L, raid.nextActionAt / 20L) + "s)" : "Wave " + raid.wave + "/" + raid.totalWaves;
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
        int radius = settlement.tier().radius + 64;
        AABB area = new AABB(settlement.center).inflate(radius, 48.0D, radius);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m.getTags().contains(raid.tag()))) mob.discard();
    }

    private static void notifySettlement(MinecraftServer server, SettlementData.Settlement settlement, String message) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (settlement.isMember(player.getUUID())) player.sendSystemMessage(Component.literal("[Settlement Raid] " + message));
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
                list.add(t);
            }
            tag.put("raids", list);
            return tag;
        }
        static RaidStore load(CompoundTag tag, HolderLookup.Provider registries) {
            RaidStore store = new RaidStore();
            ListTag list = tag.getList("raids", Tag.TAG_COMPOUND);
            for (int i=0;i<list.size();i++) {
                CompoundTag t=list.getCompound(i);
                Raid r = new Raid(t.getUUID("id"),t.getUUID("settlement"),t.getUUID("owner"),
                    ResourceLocation.parse(t.getString("dimension")),t.getLong("startedAt"),t.getLong("nextActionAt"),
                    t.getInt("wave"),t.getInt("totalWaves"),t.getInt("targetTier"),t.getBoolean("promotion"),
                    t.getLong("lastWaveSpawned"),t.getLong("lastCoreHit"));
                r.lastBallistaTick=t.getLong("lastBallistaTick"); r.lastTrapTick=t.getLong("lastTrapTick");
                r.activeTicks=t.getLong("activeTicks");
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
        Raid(UUID id, UUID settlement, UUID owner, ResourceLocation dimension, long startedAt,
             long nextActionAt, int wave, int totalWaves, int targetTier, boolean promotion,
             long lastWaveSpawned, long lastCoreHit) {
            this.id=id; this.settlement=settlement; this.owner=owner; this.dimension=dimension;
            this.startedAt=startedAt; this.nextActionAt=nextActionAt; this.wave=wave;
            this.totalWaves=totalWaves; this.targetTier=targetTier; this.promotion=promotion;
            this.lastWaveSpawned=lastWaveSpawned; this.lastCoreHit=lastCoreHit;
        }
        String tag() { return "vh_raid_" + id.toString().replace("-", ""); }
    }
}
