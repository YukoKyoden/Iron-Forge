package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.network.chat.Component;

public final class SettlementData extends SavedData {
    private static final String DATA_NAME = "vigorous_handshake_settlements";
    private static final int SAVE_SCHEMA = 2;
    private final Map<UUID, Settlement> settlements = new LinkedHashMap<>();
    private final Map<UUID, UUID> homes = new HashMap<>();
    private Raid activeRaid;
    private long lastScheduledDay = -1;

    public static SettlementData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SettlementData::new, SettlementData::load), DATA_NAME);
    }

    public Collection<Settlement> all() { return Collections.unmodifiableCollection(settlements.values()); }
    public Settlement get(UUID id) { return settlements.get(id); }
    public Settlement ownedBy(UUID player) {
        for (Settlement s : settlements.values()) if (s.owner.equals(player)) return s;
        return null;
    }
    public Settlement homeOf(UUID player) { return get(homes.get(player)); }

    public Settlement primaryForPlayer(UUID player) {
        Settlement home = homeOf(player);
        if (home != null && home.isMember(player)) return home;
        Settlement owned = ownedBy(player);
        if (owned != null) return owned;
        for (Settlement settlement : settlements.values()) if (settlement.isMember(player)) return settlement;
        return null;
    }

    /** The player's permanent world-threat tier follows their Home Settlement wherever they travel. */
    public SettlementTier playerTier(UUID player) {
        Settlement home = homeOf(player);
        if (home != null && home.isMember(player)) return home.tier();
        SettlementTier highest = SettlementTier.HAVEN;
        for (Settlement s : settlements.values()) if (s.isMember(player) && s.tier().ordinal() > highest.ordinal()) highest = s.tier();
        return highest;
    }

    public SettlementTier equipmentTier(UUID player) {
        Settlement s = primaryForPlayer(player);
        return s == null || s.recruits.containsKey(player) ? SettlementTier.HAVEN : SettlementTier.values()[Math.max(0,Math.min(s.tier().ordinal(),s.activeForgeLevel()-1))];
    }

    public boolean isRecruit(Settlement s, UUID player) {
        return s != null && s.recruits.containsKey(player);
    }

    public void recruitActivity(ServerPlayer player, int seconds) {
        Settlement s = primaryForPlayer(player.getUUID());
        if (s == null) return;
        Recruit r = s.recruits.get(player.getUUID());
        if (r == null) return;
        r.seconds = Math.min(86400, r.seconds + seconds);
        finishRecruit(player, s, r);
        setDirty();
    }

    public void recruitContribution(ServerPlayer player, Settlement s, int amount) {
        Recruit r = s.recruits.get(player.getUUID());
        if (r == null || amount <= 0) return;
        r.materials = Math.min(4096, r.materials + amount);
        finishRecruit(player, s, r);
        setDirty();
    }

    public void recruitRaidKill(ServerPlayer player, Settlement s, UUID raidId) {
        Recruit r = s.recruits.get(player.getUUID());
        if (r == null) return;
        r.participatedRaid = raidId;
        setDirty();
    }

    public void recruitRaidWin(ServerPlayer player, Settlement s, UUID raidId) {
        Recruit r = s.recruits.get(player.getUUID());
        if (r == null || !raidId.equals(r.participatedRaid)) return;
        r.defended = true;
        r.participatedRaid = null;
        finishRecruit(player, s, r);
        setDirty();
    }

    public String citizenshipStatus(UUID player) {
        Settlement s = primaryForPlayer(player);
        if (s == null) return "Independent";
        Recruit r = s.recruits.get(player);
        if (r == null) return s.owner.equals(player) ? "Leader" : "STEWARD".equals(s.members.get(player)) ? "Steward" : "Citizen";
        return "Recruit: " + Math.min(r.seconds / 60, SettlementConfig.CITIZEN_MINUTES.get()) + "/"
            + SettlementConfig.CITIZEN_MINUTES.get() + " min active, "
            + Math.min(r.materials, SettlementConfig.CITIZEN_MATERIALS.get()) + "/"
            + SettlementConfig.CITIZEN_MATERIALS.get() + " materials, defense " + (r.defended ? "complete" : "pending");
    }

    private void finishRecruit(ServerPlayer player, Settlement s, Recruit r) {
        if (r.seconds >= SettlementConfig.CITIZEN_MINUTES.get() * 60
                && r.materials >= SettlementConfig.CITIZEN_MATERIALS.get() && r.defended) {
            s.recruits.remove(player.getUUID());
            player.sendSystemMessage(Component.literal("You are now a citizen of " + s.name
                + ". Kingdom equipment unlocked: " + s.tier().label + "."));
        }
    }

    static final class Recruit {
        int seconds, materials;
        boolean defended;
        UUID participatedRaid;
    }

    public boolean territoryCanExpand(Settlement s, SettlementTier target) {
        if (s == null || target == null) return false;
        for (Settlement other : settlements.values()) {
            if (other.id.equals(s.id) || !other.dimension.equals(s.dimension)) continue;
            if (SettlementMath.overlaps(other.center.getX(), other.center.getZ(), other.territoryRadius(),
                    s.center.getX(), s.center.getZ(), target.radius)) return false;
        }
        return true;
    }

    public void recordAchievement(Settlement s, String key) {
        if (s == null || key == null || key.isBlank()) return;
        if (s.achievements.add(key)) setDirty();
    }

    public boolean hasAchievement(Settlement s, String key) {
        return s != null && s.hasAchievement(key);
    }

    public void addUpgradeContribution(Settlement s, SettlementTier target, String itemId, int amount) {
        if (s == null || target == null || itemId == null || amount <= 0) return;
        if (s.upgradeContributionTarget != target.ordinal()) {
            s.upgradeContributions.clear();
            s.upgradeContributionTarget = target.ordinal();
        }
        s.upgradeContributions.merge(itemId, amount, Integer::sum);
        setDirty();
    }

    public int upgradeContribution(Settlement s, SettlementTier target, String itemId) {
        if (s == null || target == null || s.upgradeContributionTarget != target.ordinal()) return 0;
        return Math.max(0, s.upgradeContributions.getOrDefault(itemId, 0));
    }

    public void clearUpgradeContributions(Settlement s) {
        if (s == null) return;
        s.upgradeContributions.clear();
        s.upgradeContributionTarget = -1;
        s.promotionPaidTier = -1;
        setDirty();
    }

    public Settlement findAt(ResourceLocation dimension, BlockPos pos) {
        for (Settlement s : settlements.values()) {
            if (!s.dimension.equals(dimension)) continue;
            if (SettlementMath.inside(s.center.getX(), s.center.getZ(), pos.getX(), pos.getZ(), s.territoryRadius())) return s;
        }
        return null;
    }

    public Settlement findByName(String name) {
        for (Settlement s : settlements.values()) if (s.name.equalsIgnoreCase(name)) return s;
        return null;
    }

    public boolean overlaps(ResourceLocation dimension, BlockPos pos, SettlementTier tier) {
        for (Settlement s : settlements.values()) {
            if (s.dimension.equals(dimension) && SettlementMath.overlaps(
                s.center.getX(), s.center.getZ(), s.territoryRadius(),
                pos.getX(), pos.getZ(), tier.radius)) return true;
        }
        return false;
    }

    public Settlement create(UUID owner, String name, ResourceLocation dimension, BlockPos center) {
        Settlement s = new Settlement(UUID.randomUUID(), owner, name, dimension, center);
        s.members.put(owner, "OWNER");
        settlements.put(s.id, s);
        setDirty();
        return s;
    }

    public void remove(UUID id) {
        Settlement s = settlements.remove(id);
        if (s == null) return;
        homes.values().removeIf(id::equals);
        if (activeRaid != null && (activeRaid.attacker.equals(id) || activeRaid.defender.equals(id))) activeRaid = null;
        setDirty();
    }

    public boolean setHome(UUID player, Settlement s) {
        if (s == null || !s.members.containsKey(player)) return false;
        homes.put(player, s.id);
        setDirty();
        return true;
    }

    public boolean addMember(Settlement s, UUID player) {
        if (s == null || primaryForPlayer(player) != null || s.members.containsKey(player) || s.members.size() >= s.tier().memberLimit) return false;
        s.members.put(player, "MEMBER");
        s.recruits.put(player, new Recruit());
        homes.put(player, s.id);
        setDirty();
        return true;
    }

    public boolean removeMember(Settlement s, UUID player) {
        if (s == null || player.equals(s.owner) || s.members.remove(player) == null) return false;
        s.recruits.remove(player);
        if (Objects.equals(homes.get(player), s.id)) homes.remove(player);
        setDirty();
        return true;
    }

    public boolean setMemberRole(Settlement s, UUID player, String role) {
        if (s == null || player == null || player.equals(s.owner) || !s.members.containsKey(player)) return false;
        if (!"MEMBER".equals(role) && !"STEWARD".equals(role)) return false;
        if ("STEWARD".equals(role) && s.recruits.containsKey(player)) return false;
        s.members.put(player, role);
        setDirty();
        return true;
    }

    public String memberRole(Settlement s, UUID player) {
        return s == null ? null : s.members.get(player);
    }

    public boolean isHome(UUID player, Settlement s) {
        return s != null && Objects.equals(homes.get(player), s.id);
    }

    public void rename(Settlement s, String name) {
        if (s != null) { s.name = name; setDirty(); }
    }

    public boolean canUpgrade(Settlement s) {
        return SettlementProgression.ready(this, s);
    }

    public boolean upgrade(Settlement s) {
        if (!canUpgrade(s)) return false;
        SettlementTier next = s.tier().next();
        if (!SettlementCosts.contributionsComplete(s, next)) return false;
        s.tier = next.ordinal();
        s.territoryRadius = next.radius;
        s.coreIntegrity = s.maxCoreIntegrity();
        s.upgradeContributions.clear();
        s.upgradeContributionTarget = -1;
        s.promotionPaidTier = -1;
        s.tierRaidVictories = 0;
        setDirty();
        return true;
    }

    public boolean addBuilding(Settlement s, BlockPos pos, String type) {
        if (s == null || s.buildings.containsKey(pos.asLong())) return false;
        BuildingType buildingType = BuildingType.fromId(type);
        if (buildingType == null || !BuildingType.supported(type)) return false;
        if(type.equals("blacksmith") && !s.registeredPositions("blacksmith").isEmpty()) return false;
        if (buildingType.defensiveStructure) {
            if (s.registeredDefenseStructureCount() >= s.tier().defenseCapacity) return false;
        } else if (s.registeredBuildingCount() >= s.tier().buildingLimit) {
            return false;
        }
        s.buildings.put(pos.asLong(), type);
        s.activeIndex = null;
        s.inactiveBuildings.add(pos.asLong());
        if (type.equals("ballista")) s.ballistaLevels.put(pos.asLong(), 1);
        setDirty();
        return true;
    }

    public boolean upgradeForge(ServerPlayer player,Settlement s,BlockPos anchor) {
        if(s==null||!canManage(s,player.getUUID())||!"blacksmith".equals(s.buildingTypeAt(anchor))
            ||s.forgeLevel>=6||s.forgeLevel>=s.tier().ordinal()+1
            ||!BuildingRequirements.forge(player.serverLevel(),anchor,1).complete())return false;
        if(!SettlementBlueprintConstructionData.consumeMaterials(player.getInventory(),ForgeUpgrades.cost(s.forgeLevel+1)))return false;
        s.forgeLevel++;setDirty();return true;
    }

    public boolean setBuildingActive(Settlement s, BlockPos pos, boolean active) {
        if (s == null || !s.buildings.containsKey(pos.asLong())) return false;
        boolean changed = active ? s.inactiveBuildings.remove(pos.asLong())
                                 : s.inactiveBuildings.add(pos.asLong());
        if (changed) { s.activeIndex = null; setDirty(); }
        return changed;
    }

    public boolean isBuildingActive(Settlement s, BlockPos pos) {
        return s != null && s.buildings.containsKey(pos.asLong())
            && !s.inactiveBuildings.contains(pos.asLong());
    }

    public int ballistaLevel(Settlement s, BlockPos pos) {
        return s == null ? 1 : Math.max(1, Math.min(4, s.ballistaLevels.getOrDefault(pos.asLong(), 1)));
    }

    public boolean setBallistaLevel(Settlement s, BlockPos pos, int level) {
        if (s == null || !"ballista".equals(s.buildings.get(pos.asLong()))) return false;
        int safe = Math.max(1, Math.min(4, level));
        s.ballistaLevels.put(pos.asLong(), safe);
        setDirty();
        return true;
    }

    public int towerPlatformY(Settlement s, BlockPos pos) {
        return s == null ? pos.getY() + 5 : s.towerPlatformYs.getOrDefault(pos.asLong(), pos.getY() + 5);
    }

    public void setTowerPlatformY(Settlement s, BlockPos pos, int platformY) {
        if (s != null && s.buildings.containsKey(pos.asLong())) {
            s.towerPlatformYs.put(pos.asLong(), platformY);
            setDirty();
        }
    }

    public boolean canPlaceWatchtower(Settlement s, BlockPos pos) {
        if (s == null) return false;
        int spacing = s.tier().next().watchtowerSpacing;
        if (spacing <= 0) return true;
        List<BlockPos> towers = s.registeredPositions("watchtower");
        for (BlockPos tower : towers) {
            long dx = (long)tower.getX() - pos.getX();
            long dz = (long)tower.getZ() - pos.getZ();
            if (dx * dx + dz * dz < (long)spacing * spacing) return false;
        }
        return true;
    }

    public boolean promotionPaidFor(Settlement s, SettlementTier target) {
        return s != null && (s.promotionPaidTier == target.ordinal()
            || SettlementCosts.contributionsComplete(s, target));
    }

    public void markPromotionPaid(Settlement s, SettlementTier target) {
        if (s != null) { s.promotionPaidTier = target.ordinal(); setDirty(); }
    }

    public void clearPromotionPaid(Settlement s) {
        if (s != null) { s.promotionPaidTier = -1; setDirty(); }
    }

    public void recordRaidVictory(Settlement s) {
        if (s != null) {
            s.raidWins++;
            s.tierRaidVictories = Math.min(s.tier().standardRaidsRequired(), s.tierRaidVictories + 1);
            setDirty();
        }
    }

    /** Retained for older callers; promotion victories now use the shared raid record. */
    public void recordPromotionWin(Settlement s) {
        recordRaidVictory(s);
    }

    public void setTreasuryValue(Settlement s, int value) {
        if (s == null) return;
        int safe = Math.max(0, Math.min(2_000_000, value));
        if (s.treasuryValue != safe) {
            s.treasuryValue = safe;
            setDirty();
        }
    }

    public int prosperityScore(Settlement s) {
        return s == null ? 0 : SettlementMath.prosperityScore(
            s.tier, s.buildingCount(), s.defenseStructureCount(), s.treasuryValue);
    }

    public int renownScore(Settlement s) {
        return s == null ? 0 : s.raidWins * 100 + s.raidDefenses * 40;
    }

    public String prosperityLabel(Settlement s) {
        return SettlementMath.prosperityLabel(prosperityScore(s));
    }

    public String renownLabel(Settlement s) {
        return SettlementMath.renownLabel(s == null ? 0 : s.raidWins);
    }

    public boolean damageCore(Settlement s, float amount) {
        if (s == null || amount <= 0) return false;
        s.coreIntegrity = Math.max(0.0F, s.coreIntegrity - amount);
        setDirty();
        return s.coreIntegrity <= 0.0F;
    }

    public void repairCore(Settlement s, float amount) {
        if (s == null || amount <= 0) return;
        s.coreIntegrity = Math.min(s.maxCoreIntegrity(), s.coreIntegrity + amount);
        setDirty();
    }

    public void removeBuilding(ResourceLocation dimension, BlockPos pos) {
        for (Settlement s : settlements.values()) {
            if (!s.dimension.equals(dimension)) continue;
            long key = pos.asLong();
            boolean changed = s.buildings.remove(key) != null;
            s.activeIndex = null;
            changed |= s.inactiveBuildings.remove(key);
            changed |= s.ballistaLevels.remove(key) != null;
            changed |= s.towerPlatformYs.remove(key) != null;
            if (changed) setDirty();
        }
    }

    /** Non-member PvP is permitted inside a protected claim only while that claim is the active raid target. */
    public boolean allowsRaidCombat(Settlement territory, UUID attacker, UUID defender) {
        if (territory == null || activeRaid == null) return false;
        Settlement attackingKingdom = get(activeRaid.attacker);
        Settlement defendingKingdom = get(activeRaid.defender);
        return defendingKingdom != null && defendingKingdom.id.equals(territory.id)
            && attackingKingdom != null && attackingKingdom.isMember(attacker)
            && defendingKingdom.isMember(defender)
            && attackingKingdom.dimension.equals(defendingKingdom.dimension);
    }

    public boolean canManage(Settlement s, UUID player) {
        if (s == null) return false;
        String role = s.members.get(player);
        return !s.recruits.containsKey(player) && ("OWNER".equals(role) || "STEWARD".equals(role));
    }

    public void setPlayerRaids(Settlement s, boolean enabled) {
        if (s != null) { s.playerRaidsEnabled = enabled; setDirty(); }
    }
    public void setScheduledRaids(Settlement s, boolean enabled) {
        if (s != null) { s.scheduledRaidsOptIn = enabled; setDirty(); }
    }

    public int count(Settlement s, String type) { return s == null ? 0 : s.count(type); }

    public boolean startRaid(Settlement attacker, Settlement defender, boolean scheduled, long gameTime) {
        if (activeRaid != null || attacker == null || defender == null || attacker.id.equals(defender.id)) return false;
        if (scheduled && (!attacker.scheduledRaidsOptIn || !defender.scheduledRaidsOptIn)) return false;
        if (!scheduled && (!attacker.playerRaidsEnabled || !defender.playerRaidsEnabled)) return false;
        activeRaid = new Raid(attacker.id, defender.id, gameTime, 0, scheduled);
        setDirty();
        return true;
    }

    public void updateRaids(MinecraftServer server) {
        long day = server.overworld().getDayTime() / 24000L;
        long now = server.overworld().getGameTime();
        if (activeRaid == null && day > lastScheduledDay) {
            lastScheduledDay = day;
            List<Settlement> opted = settlements.values().stream()
                .filter(s -> s.scheduledRaidsOptIn)
                .sorted(Comparator.comparing(s -> s.name.toLowerCase(Locale.ROOT)))
                .toList();
            for (int i = 0; i < opted.size(); i++) {
                Settlement a = opted.get(i);
                Settlement b = null;
                for (int j = i + 1; j < opted.size(); j++) {
                    if (opted.get(j).dimension.equals(a.dimension)) { b = opted.get(j); break; }
                }
                if (b != null && startRaid(a, b, true, now)) {
                    notifyRaid(server, "Scheduled raid started: " + a.name + " vs " + b.name + ".");
                    break;
                }
            }
        }

        if (activeRaid == null) return;
        Settlement attacker = get(activeRaid.attacker), defender = get(activeRaid.defender);
        if (attacker == null || defender == null) { activeRaid = null; setDirty(); return; }

        int attackers = 0, defenders = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.level().dimension().location().equals(defender.dimension)) continue;
            if (!SettlementMath.inside(defender.center.getX(), defender.center.getZ(),
                    player.blockPosition().getX(), player.blockPosition().getZ(), 16)) continue;
            if (attacker.members.containsKey(player.getUUID())) attackers++;
            if (defender.members.containsKey(player.getUUID())) defenders++;
        }
        activeRaid.progress += (attackers - defenders) * 10;
        int threshold = SettlementMath.raidThreshold(0);
        if (activeRaid.progress >= threshold) finishRaid(server, attacker, defender, true);
        else if (activeRaid.progress <= -threshold) finishRaid(server, attacker, defender, false);
        else if (now - activeRaid.startedAt >= 6000) finishRaid(server, attacker, defender, activeRaid.progress > 0);
        else setDirty();
    }

    private void finishRaid(MinecraftServer server, Settlement attacker, Settlement defender, boolean attackerWon) {
        if (attackerWon) attacker.raidWins++;
        else defender.raidDefenses++;
        notifyRaid(server, attackerWon ? attacker.name + " won the raid against " + defender.name + "."
                                      : defender.name + " defended against " + attacker.name + ".");
        activeRaid = null;
        setDirty();
    }

    private void notifyRaid(MinecraftServer server, String message) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(Component.literal("[Settlements] " + message));
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schemaVersion", SAVE_SCHEMA);
        ListTag list = new ListTag();
        for (Settlement s : settlements.values()) {
            CompoundTag st = new CompoundTag();
            st.putUUID("id", s.id); st.putUUID("owner", s.owner);
            st.putString("name", s.name); st.putString("dimension", s.dimension.toString());
            st.putLong("center", s.center.asLong()); st.putInt("tier", s.tier);
            st.putInt("territoryRadius", s.territoryRadius);
            st.putInt("tierRaidVictories", s.tierRaidVictories);
            st.putInt("forgeLevel",s.forgeLevel);
            st.putInt("treasuryValue", s.treasuryValue);
            st.putFloat("coreIntegrity", s.coreIntegrity);
            st.putInt("promotionPaidTier", s.promotionPaidTier);
            st.putInt("upgradeContributionTarget", s.upgradeContributionTarget);
            ListTag contributions = new ListTag();
            for (var entry : s.upgradeContributions.entrySet()) {
                CompoundTag contribution = new CompoundTag();
                contribution.putString("item", entry.getKey());
                contribution.putInt("amount", entry.getValue());
                contributions.add(contribution);
            }
            st.put("upgradeContributions", contributions);
            ListTag achievements = new ListTag();
            for (String achievement : s.achievements) achievements.add(net.minecraft.nbt.StringTag.valueOf(achievement));
            st.put("achievements", achievements);
            st.putBoolean("playerRaidsEnabled", s.playerRaidsEnabled);
            st.putBoolean("scheduledRaidsOptIn", s.scheduledRaidsOptIn);
            st.putInt("raidWins", s.raidWins); st.putInt("raidDefenses", s.raidDefenses);
            ListTag members = new ListTag();
            for (var entry : s.members.entrySet()) {
                CompoundTag m = new CompoundTag(); m.putUUID("player", entry.getKey()); m.putString("role", entry.getValue()); members.add(m);
            }
            st.put("members", members);
            ListTag recruits = new ListTag();
            for (var entry : s.recruits.entrySet()) {
                Recruit r = entry.getValue();
                CompoundTag m = new CompoundTag();
                m.putUUID("player", entry.getKey());
                m.putInt("seconds", r.seconds);
                m.putInt("materials", r.materials);
                m.putBoolean("defended", r.defended);
                if (r.participatedRaid != null) m.putUUID("raid", r.participatedRaid);
                recruits.add(m);
            }
            st.put("recruits", recruits);
            ListTag buildings = new ListTag();
            for (var entry : s.buildings.entrySet()) {
                CompoundTag b = new CompoundTag(); b.putLong("pos", entry.getKey()); b.putString("type", entry.getValue()); buildings.add(b);
            }
            st.put("buildings", buildings);
            ListTag inactive = new ListTag();
            for (long pos : s.inactiveBuildings) {
                CompoundTag entry = new CompoundTag();
                entry.putLong("pos", pos);
                inactive.add(entry);
            }
            st.put("inactiveBuildings", inactive);
            ListTag ballistas = new ListTag();
            for (var entry : s.ballistaLevels.entrySet()) {
                CompoundTag b = new CompoundTag();
                b.putLong("pos", entry.getKey());
                b.putInt("level", entry.getValue());
                ballistas.add(b);
            }
            st.put("ballistaLevels", ballistas);
            ListTag platforms = new ListTag();
            for (var entry : s.towerPlatformYs.entrySet()) {
                CompoundTag p = new CompoundTag();
                p.putLong("pos", entry.getKey());
                p.putInt("y", entry.getValue());
                platforms.add(p);
            }
            st.put("towerPlatforms", platforms);
            list.add(st);
        }
        tag.put("settlements", list);
        ListTag homeList = new ListTag();
        for (var entry : homes.entrySet()) {
            CompoundTag h = new CompoundTag(); h.putUUID("player", entry.getKey()); h.putUUID("settlement", entry.getValue()); homeList.add(h);
        }
        tag.put("homes", homeList);
        tag.putLong("lastScheduledDay", lastScheduledDay);
        if (activeRaid != null) {
            CompoundTag raid = new CompoundTag();
            raid.putUUID("attacker", activeRaid.attacker); raid.putUUID("defender", activeRaid.defender);
            raid.putLong("startedAt", activeRaid.startedAt); raid.putInt("progress", activeRaid.progress);
            raid.putBoolean("scheduled", activeRaid.scheduled);
            tag.put("activeRaid", raid);
        }
        return tag;
    }

    public static SettlementData load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementData data = new SettlementData();
        int schema = tag.contains("schemaVersion") ? tag.getInt("schemaVersion") : 0;
        Set<UUID> legacyKingdoms = new HashSet<>();
        ListTag list = tag.getList("settlements", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag st = list.getCompound(i);
            Settlement s = new Settlement(st.getUUID("id"), st.getUUID("owner"), st.getString("name"),
                ResourceLocation.parse(st.getString("dimension")), BlockPos.of(st.getLong("center")));
            int savedTier = st.getInt("tier");
            s.tier = schema < SAVE_SCHEMA ? SettlementTier.fromLegacyOrdinal(savedTier).ordinal()
                : Math.max(0, Math.min(SettlementTier.values().length - 1, savedTier));
            // Preserve saved claims exactly; very old unsaved Kingdom claims are expanded only after overlap checks.
            s.territoryRadius = st.contains("territoryRadius") ? Math.max(1, Math.min(256, st.getInt("territoryRadius")))
                : legacyTerritoryRadius(savedTier);
            if (!st.contains("territoryRadius") && savedTier == 3) legacyKingdoms.add(s.id);
            s.tierRaidVictories = Math.max(0, Math.min(s.tier().standardRaidsRequired(), st.getInt("tierRaidVictories")));
            s.treasuryValue = Math.max(0, Math.min(2_000_000, st.getInt("treasuryValue")));
            s.coreIntegrity = st.contains("coreIntegrity") ? Math.max(0.0F, Math.min(100.0F + s.tier * 50.0F, st.getFloat("coreIntegrity"))) : 100.0F + s.tier * 50.0F;
            int oldPaidTier = st.contains("promotionPaidTier") ? st.getInt("promotionPaidTier") : -1;
            SettlementTier legacyPaidTarget = oldPaidTier < 0 ? null : (schema < SAVE_SCHEMA && oldPaidTier == savedTier + 1
                ? s.tier().next() : (schema < SAVE_SCHEMA ? SettlementTier.fromLegacyOrdinal(oldPaidTier)
                    : SettlementTier.values()[Math.max(0, Math.min(SettlementTier.values().length - 1, oldPaidTier))]));
            s.promotionPaidTier = legacyPaidTarget == null ? -1 : legacyPaidTarget.ordinal();
            s.upgradeContributionTarget = st.contains("upgradeContributionTarget")
                ? st.getInt("upgradeContributionTarget") : -1;
            ListTag contributionList = st.getList("upgradeContributions", Tag.TAG_COMPOUND);
            for (int j = 0; j < contributionList.size(); j++) {
                CompoundTag entry = contributionList.getCompound(j);
                s.upgradeContributions.put(entry.getString("item"), Math.max(0, entry.getInt("amount")));
            }
            ListTag achievementList = st.getList("achievements", Tag.TAG_STRING);
            for (int j = 0; j < achievementList.size(); j++) s.achievements.add(achievementList.getString(j));
            if (schema < SAVE_SCHEMA && s.promotionPaidTier >= 0) {
                SettlementTier paidTarget = SettlementTier.values()[s.promotionPaidTier];
                s.upgradeContributionTarget = paidTarget.ordinal();
                if (paidTarget == SettlementTier.SUMMIT) s.achievements.add("legacy_promotion_credit");
                for (var cost : SettlementCosts.materials(paidTarget, s).entrySet()) {
                    s.upgradeContributions.put(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(cost.getKey()).toString(), cost.getValue());
                }
            }
            s.playerRaidsEnabled = st.getBoolean("playerRaidsEnabled");
            s.scheduledRaidsOptIn = st.getBoolean("scheduledRaidsOptIn");
            s.raidWins = st.getInt("raidWins"); s.raidDefenses = st.getInt("raidDefenses");
            ListTag members = st.getList("members", Tag.TAG_COMPOUND);
            for (int j = 0; j < members.size(); j++) {
                CompoundTag m = members.getCompound(j);
                s.members.put(m.getUUID("player"), m.getString("role"));
            }
            ListTag recruits = st.getList("recruits", Tag.TAG_COMPOUND);
            for (int j = 0; j < recruits.size(); j++) {
                CompoundTag m = recruits.getCompound(j);
                UUID player = m.getUUID("player");
                if (!s.members.containsKey(player) || s.owner.equals(player)) continue;
                Recruit r = new Recruit();
                r.seconds = Math.max(0, Math.min(86400, m.getInt("seconds")));
                r.materials = Math.max(0, Math.min(4096, m.getInt("materials")));
                r.defended = m.getBoolean("defended");
                if (m.hasUUID("raid")) r.participatedRaid = m.getUUID("raid");
                s.recruits.put(player, r);
            }
            s.forgeLevel=Math.max(0,Math.min(6,st.getInt("forgeLevel")));
            ListTag buildings = st.getList("buildings", Tag.TAG_COMPOUND);
            for (int j = 0; j < buildings.size(); j++) {
                CompoundTag b = buildings.getCompound(j);
                if (BuildingType.supported(b.getString("type")) && (!b.getString("type").equals("blacksmith") || !s.buildings.containsValue("blacksmith"))) s.buildings.put(b.getLong("pos"), b.getString("type"));
            }
            ListTag inactive = st.getList("inactiveBuildings", Tag.TAG_COMPOUND);
            for (int j = 0; j < inactive.size(); j++) { long p=inactive.getCompound(j).getLong("pos"); if(s.buildings.containsKey(p))s.inactiveBuildings.add(p); }
            ListTag ballistas = st.getList("ballistaLevels", Tag.TAG_COMPOUND);
            for (int j = 0; j < ballistas.size(); j++) {
                CompoundTag b = ballistas.getCompound(j);
                s.ballistaLevels.put(b.getLong("pos"), Math.max(1, Math.min(4, b.getInt("level"))));
            }
            ListTag platforms = st.getList("towerPlatforms", Tag.TAG_COMPOUND);
            for (int j = 0; j < platforms.size(); j++) {
                CompoundTag p = platforms.getCompound(j);
                s.towerPlatformYs.put(p.getLong("pos"), p.getInt("y"));
            }
            data.settlementInsert(s);
        }
        for (Settlement candidate : data.settlements.values()) {
            if (!legacyKingdoms.contains(candidate.id)) continue;
            boolean overlaps = false;
            for (Settlement other : data.settlements.values()) {
                if (other.id.equals(candidate.id) || !other.dimension.equals(candidate.dimension)) continue;
                int otherRadius = legacyKingdoms.contains(other.id) ? SettlementTier.PINNACLE.radius : other.territoryRadius();
                if (SettlementMath.overlaps(candidate.center.getX(), candidate.center.getZ(), SettlementTier.PINNACLE.radius,
                        other.center.getX(), other.center.getZ(), otherRadius)) {
                    overlaps = true;
                    break;
                }
            }
            if (!overlaps) {
                candidate.territoryRadius = SettlementTier.PINNACLE.radius;
                data.setDirty();
            }
        }
        ListTag homeList = tag.getList("homes", Tag.TAG_COMPOUND);
        for (int i = 0; i < homeList.size(); i++) {
            CompoundTag h = homeList.getCompound(i);
            data.homes.put(h.getUUID("player"), h.getUUID("settlement"));
        }
        data.lastScheduledDay = tag.getLong("lastScheduledDay");
        if (tag.contains("activeRaid", Tag.TAG_COMPOUND)) {
            CompoundTag r = tag.getCompound("activeRaid");
            data.activeRaid = new Raid(r.getUUID("attacker"), r.getUUID("defender"),
                r.getLong("startedAt"), r.getInt("progress"), r.getBoolean("scheduled"));
        }
        return data;
    }

    private static int legacyTerritoryRadius(int tier) {
        return switch (Math.max(0, Math.min(3, tier))) {
            case 1 -> 40;
            case 2 -> 56;
            case 3 -> 72;
            default -> 24;
        };
    }

    private void settlementInsert(Settlement s) { settlements.put(s.id, s); }

    public static final class Settlement {
        public final UUID id;
        public final UUID owner;
        public String name;
        public final ResourceLocation dimension;
        public final BlockPos center;
        int tier;
        int territoryRadius = SettlementTier.HAVEN.radius;
        int tierRaidVictories;
        int forgeLevel;
        int treasuryValue;
        final Map<UUID, String> members = new LinkedHashMap<>();
        final Map<UUID, Recruit> recruits = new HashMap<>();
        final Map<Long, String> buildings = new LinkedHashMap<>();
        final Set<Long> inactiveBuildings = new HashSet<>();
        final Map<Long, Integer> ballistaLevels = new HashMap<>();
        final Map<Long, Integer> towerPlatformYs = new HashMap<>();
        boolean playerRaidsEnabled;
        boolean scheduledRaidsOptIn;
        int raidWins;
        int raidDefenses;
        float coreIntegrity = 100.0F;
        int promotionPaidTier = -1;
        int upgradeContributionTarget = -1;
        final Map<String, Integer> upgradeContributions = new LinkedHashMap<>();
        final Set<String> achievements = new LinkedHashSet<>();

        Settlement(UUID id, UUID owner, String name, ResourceLocation dimension, BlockPos center) {
            this.id = id; this.owner = owner; this.name = name; this.dimension = dimension; this.center = center;
        }
        public SettlementTier tier() { return SettlementTier.values()[tier]; }
        public int territoryRadius() { return territoryRadius; }
        public int tierRaidVictories() { return tierRaidVictories; }
        public boolean hasAchievement(String key) { return achievements.contains(key); }
        public java.util.Set<String> achievements() { return java.util.Collections.unmodifiableSet(achievements); }
        public int upgradeContribution(SettlementTier target, String itemId) {
            return target != null && upgradeContributionTarget == target.ordinal()
                ? Math.max(0, upgradeContributions.getOrDefault(itemId, 0)) : 0;
        }
        public int treasuryValue() { return treasuryValue; }
        public int memberCount() { return members.size();}
        public int buildingCount() {
            int n = 0;
            for (var entry : buildings.entrySet()) {
                if (!inactiveBuildings.contains(entry.getKey()) && !BuildingType.isDefensiveStructure(entry.getValue())) n++;
            }
            return n;
        }
        public int defenseStructureCount() {
            int n = 0;
            for (var entry : buildings.entrySet()) {
                if (!inactiveBuildings.contains(entry.getKey()) && BuildingType.isDefensiveStructure(entry.getValue())) n++;
            }
            return n;
        }
        public int registeredBuildingCount() {
            int n = 0;
            for (String value : buildings.values()) if (!BuildingType.isDefensiveStructure(value)) n++;
            return n;
        }
        public int registeredDefenseStructureCount() {
            int n = 0;
            for (String value : buildings.values()) if (BuildingType.isDefensiveStructure(value)) n++;
            return n;
        }
        private Map<String, List<BlockPos>> activeIndex;
        private Map<String, List<BlockPos>> activeIndex() {
            if (activeIndex == null) {
                Map<String, List<BlockPos>> index = new HashMap<>();
                for (var entry : buildings.entrySet()) {
                    if (!inactiveBuildings.contains(entry.getKey()))
                        index.computeIfAbsent(entry.getValue(), k -> new ArrayList<>()).add(BlockPos.of(entry.getKey()));
                }
                index.replaceAll((k,v) -> List.copyOf(v));
                activeIndex = index;
            }
            return activeIndex;
        }
        public List<BlockPos> positions(String type) {
            return activeIndex().getOrDefault(type, List.of());
        }
        public List<BlockPos> registeredPositions(String type) {
            List<BlockPos> result = new ArrayList<>();
            for (var entry : buildings.entrySet()) if (entry.getValue().equals(type)) result.add(BlockPos.of(entry.getKey()));
            return result;
        }
        public String buildingTypeAt(BlockPos pos) { return buildings.get(pos.asLong()); }
        public boolean buildingActive(BlockPos pos) { return buildings.containsKey(pos.asLong()) && !inactiveBuildings.contains(pos.asLong()); }
        public int ballistaLevel(BlockPos pos) { return Math.max(1, Math.min(4, ballistaLevels.getOrDefault(pos.asLong(), 1))); }
        public int towerPlatformY(BlockPos pos) { return towerPlatformYs.getOrDefault(pos.asLong(), pos.getY() + 8); }
        public int pendingBuildingCount() { return inactiveBuildings.size(); }
        public float coreIntegrity() { return coreIntegrity; }
        public float maxCoreIntegrity() { return 100.0F + tier * 50.0F; }
        public int activeForgeLevel() { return count("blacksmith")>0?forgeLevel:0; }
        public int forgeLevel() { return forgeLevel; }
        public int count(String type) { return positions(type).size(); }
        public int pendingCount(String type) {
            int n = 0;
            for (var entry : buildings.entrySet()) {
                if (entry.getValue().equals(type) && inactiveBuildings.contains(entry.getKey())) n++;
            }
            return n;
        }
        public boolean isMember(UUID player) { return members.containsKey(player); }
        public boolean playerRaidsEnabled() { return playerRaidsEnabled; }
        public boolean scheduledRaidsOptIn() { return scheduledRaidsOptIn; }
        public int raidWins() { return raidWins; }
        public int raidDefenses() { return raidDefenses; }
    }

    private static final class Raid {
        final UUID attacker;
        final UUID defender;
        final long startedAt;
        int progress;
        final boolean scheduled;
        Raid(UUID attacker, UUID defender, long startedAt, int progress, boolean scheduled) {
            this.attacker = attacker; this.defender = defender; this.startedAt = startedAt;
            this.progress = progress; this.scheduled = scheduled;
        }
    }
}
