package com.vigoroushandshake.settlement;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SettlementCommands {
    private SettlementCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("settlement")
            .then(Commands.literal("help").executes(ctx -> help(ctx.getSource())))
            .then(Commands.literal("guide").executes(ctx -> guide(ctx.getSource())))
            .then(Commands.literal("info").executes(ctx -> info(ctx.getSource())))
            .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
            .then(Commands.literal("rename").then(Commands.argument("name", StringArgumentType.greedyString())
                .executes(ctx -> rename(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
            .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                .executes(ctx -> invite(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
            .then(Commands.literal("accept").executes(ctx -> KingdomInvitations.accept(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("decline").executes(ctx -> KingdomInvitations.decline(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("citizenship").executes(ctx -> { ServerPlayer p=ctx.getSource().getPlayerOrException(); p.sendSystemMessage(Component.literal(SettlementData.get(p.server).citizenshipStatus(p.getUUID()))); return 1; }))
            .then(Commands.literal("leave").executes(ctx -> leave(ctx.getSource())))
            .then(Commands.literal("home")
                .then(Commands.literal("set").executes(ctx -> setHome(ctx.getSource())))
                .then(Commands.literal("info").executes(ctx -> homeInfo(ctx.getSource()))))
            .then(Commands.literal("upgrade").executes(ctx -> upgrade(ctx.getSource())))
            .then(Commands.literal("core").then(Commands.literal("repair").executes(ctx -> repairCore(ctx.getSource()))))
            .then(Commands.literal("blueprint")
                .then(Commands.literal("save").then(Commands.argument("name", StringArgumentType.word())
                    .executes(ctx -> blueprintSave(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("list").executes(ctx -> blueprintList(ctx.getSource())))
                .then(Commands.literal("delete").then(Commands.argument("name", StringArgumentType.word())
                    .executes(ctx -> blueprintDelete(ctx.getSource(), StringArgumentType.getString(ctx, "name"))))))
            .then(Commands.literal("raids")
                .then(Commands.literal("player").then(Commands.argument("enabled", BoolArgumentType.bool())
                    .executes(ctx -> togglePlayerRaids(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled")))))
                .then(Commands.literal("scheduled").then(Commands.argument("enabled", BoolArgumentType.bool())
                    .executes(ctx -> toggleScheduledRaids(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled"))))))
            .then(Commands.literal("raid")
                .then(Commands.literal("start").executes(ctx -> startSettlementRaid(ctx.getSource())))
                .then(Commands.argument("target", StringArgumentType.greedyString())
                    .executes(ctx -> raid(ctx.getSource(), StringArgumentType.getString(ctx, "target")))))
            .then(Commands.literal("contract")
                .then(Commands.literal("list").executes(ctx -> contractList(ctx.getSource())))
                .then(Commands.literal("accept").then(Commands.argument("contract", StringArgumentType.word())
                    .executes(ctx -> contractAccept(ctx.getSource(), StringArgumentType.getString(ctx, "contract")))))
                .then(Commands.literal("claim").executes(ctx -> contractClaim(ctx.getSource()))))
            .then(Commands.literal("bounty")
                .then(Commands.literal("place").then(Commands.argument("target", EntityArgument.player())
                    .then(Commands.argument("coins", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> bountyPlace(ctx.getSource(), EntityArgument.getPlayer(ctx, "target"),
                            IntegerArgumentType.getInteger(ctx, "coins"))))))
                .then(Commands.literal("list").executes(ctx -> bountyList(ctx.getSource()))))
            .then(Commands.literal("disband").executes(ctx -> disband(ctx.getSource())))
        );
    }

    private static int guide(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p=source.getPlayerOrException();
        var book=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
        java.util.List<net.minecraft.server.network.Filterable<Component>> pages=new java.util.ArrayList<>();
        for(String page : new String[]{
            "KINGDOM GUIDE\n\nPlace a Town Center to found a kingdom. Right-click to open shared storage and raid controls. Deposit upgrade materials and use Contribute.",
            "DEFENSES\n\nDeposit 64 planks for each tower. Place a Watchtower or Ballista marker inside your territory. Ballistas attack raid enemies. Right-click an active Ballista to upgrade using your own inventory.",
            "BUILDINGS\n\nPlace markers inside your kingdom. House: bed and light. Farm: four farmland and four crops. Mine: four stone blocks, ladder or rail, and storage.",
            "BUILDINGS II\n\nBlacksmith: furnace, anvil, smithing table. Workshop: workstation and secondary workstation. Barracks: two beds and armory block. Palace: bell and four decorative blocks.",
            "PROGRESSION\n\nHaven, Frontier, Ascent, Stronghold, Summit, Pinnacle. Open Requirements at the Core for your next milestones. Complete the requirements and win the promotion defense.",
            "MEMBERS\n\nInvite players from Town Members. Recruits must meet citizenship requirements. Use /settlement help for commands. Right-click a marker for its activation status."
        }) pages.add(net.minecraft.server.network.Filterable.passThrough(Component.literal(page)));
        book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT,
            new net.minecraft.world.item.component.WrittenBookContent(
                net.minecraft.server.network.Filterable.passThrough("Kingdom Guide"),"The Vigorous Handshake",0,pages,true));
        if (!p.getInventory().add(book)) p.drop(book,false);
        return 1;
    }

    private static int help(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("The Vigorous Handshake — Settlement Help"), false);
        source.sendSuccess(() -> Component.literal("Right-click the Town Center for its control panel. Press M to open settlement management anywhere in your claim."), false);
        source.sendSuccess(() -> Component.literal("Use /settlement guide for the in-game handbook. The Core inventory includes raid and upgrade controls."), false);
        source.sendSuccess(() -> Component.literal("Useful commands: /settlement info, /settlement raid start, /settlement upgrade, /settlement core repair, /settlement contract list, /settlement bounty list."), false);
        source.sendSuccess(() -> Component.literal("Contracts reward physical Silver Coins. Use coins for player-to-player trades and player-run shops; there is no bank or currency exchange."), false);
        return 1;
    }

    private static SettlementData current(ServerPlayer player, SettlementData data) {
        return data;
    }
    private static SettlementData.Settlement standingIn(ServerPlayer player, SettlementData data) {
        return data.findAt(player.level().dimension().location(), player.blockPosition());
    }
    private static SettlementData.Settlement managedOrCurrent(ServerPlayer player, SettlementData data) {
        SettlementData.Settlement s = standingIn(player, data);
        if (s != null) return s;
        return data.ownedBy(player.getUUID());
    }
    private static int info(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = standingIn(p, data);
        if (s == null) s = data.homeOf(p.getUUID());
        if (s == null) { p.sendSystemMessage(Component.literal("You are not in a settlement and have no Home Settlement.")); return 0; }
        p.sendSystemMessage(Component.literal(s.name + " — " + s.tier().label + " | Radius " + s.territoryRadius()
            + " | Members " + s.memberCount() + "/" + s.tier().memberLimit
            + " | Buildings " + s.buildingCount() + "/" + s.tier().buildingLimit));
        p.sendSystemMessage(Component.literal("Defense " + s.count("defense") + " · Industry " + s.count("industry")
            + " · Living " + s.count("living") + " | Watchtowers " + s.count("watchtower") + "/"
            + s.tier().requiredWatchtowers + " | Defense structures " + s.defenseStructureCount() + "/" + s.tier().defenseCapacity));
        p.sendSystemMessage(Component.literal("Town Center integrity " + Math.round(s.coreIntegrity()) + "/"
            + Math.round(s.maxCoreIntegrity()) + " | Raid victories " + s.raidWins() + " · Progress "
            + s.tierRaidVictories() + "/" + s.tier().standardRaidsRequired() + " preparation raids · Promotion defense follows · Defenses " + s.raidDefenses()));
        p.sendSystemMessage(Component.literal("Prosperity: " + data.prosperityLabel(s) + " · Renown: " + data.renownLabel(s)
            + " · Treasury value: " + s.treasuryValue()));
        p.sendSystemMessage(Component.literal("Promotion raid: "
            + (SettlementRaidManager.isActive(source.getServer(), s) ? "Active" : "Inactive")
            + " | " + SettlementConstructionData.get(source.getServer()).status(s)));
        return 1;
    }

    private static int list(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        int found = 0;
        for (SettlementData.Settlement s : data.all()) {
            if (s.isMember(p.getUUID())) {
                p.sendSystemMessage(Component.literal(s.name + " — " + s.tier().label + (data.homeOf(p.getUUID()) == s ? " [HOME]" : "")));
                found++;
            }
        }
        if (found == 0) p.sendSystemMessage(Component.literal("You are not a member of any settlement."));
        return found;
    }

    private static int rename(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (s == null || !s.owner.equals(p.getUUID())) { p.sendSystemMessage(Component.literal("Only a settlement owner can rename it.")); return 0; }
        String clean = name.trim();
        if (clean.isEmpty() || clean.length() > 32) { p.sendSystemMessage(Component.literal("Name must be 1–32 characters.")); return 0; }
        data.rename(s, clean);
        p.sendSystemMessage(Component.literal("Settlement renamed to " + clean + "."));
        return 1;
    }

    private static int invite(CommandSourceStack source, ServerPlayer target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (!data.canManage(s, p.getUUID())) { p.sendSystemMessage(Component.literal("You must own or manage a settlement to invite members.")); return 0; }
        if (!KingdomInvitations.invite(p,target,s)) { p.sendSystemMessage(Component.literal("That player already belongs to a kingdom, has an invitation, or your settlement is full.")); return 0; }
        p.sendSystemMessage(Component.literal("Invitation sent to "+target.getGameProfile().getName()+"."));
        return 1;
    }

    private static int leave(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = standingIn(p, data);
        if (s == null) s = data.homeOf(p.getUUID());
        if (s == null) { p.sendSystemMessage(Component.literal("No settlement membership found.")); return 0; }
        if (!data.removeMember(s, p.getUUID())) { p.sendSystemMessage(Component.literal("Owners cannot leave their own settlement. Use /settlement disband.")); return 0; }
        p.sendSystemMessage(Component.literal("You left " + s.name + "."));
        return 1;
    }

    private static int setHome(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = standingIn(p, data);
        if (s == null || !data.setHome(p.getUUID(), s)) { p.sendSystemMessage(Component.literal("Stand inside a settlement you belong to first.")); return 0; }
        p.sendSystemMessage(Component.literal(s.name + " is now your Home Settlement. Benefits from other settlements will not stack."));
        return 1;
    }

    private static int homeInfo(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData.Settlement s = SettlementData.get(source.getServer()).homeOf(p.getUUID());
        p.sendSystemMessage(Component.literal(s == null ? "You have no Home Settlement. Stand inside a member settlement and run /settlement home set."
            : "Your Home Settlement is " + s.name + " (" + s.tier().label + ")."));
        return s == null ? 0 : 1;
    }

    private static int startSettlementRaid(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = managedOrCurrent(player, data);
        if (settlement == null || !data.canManage(settlement, player.getUUID())) {
            player.sendSystemMessage(Component.literal("Only settlement owners and stewards can start a raid."));
            return 0;
        }
        if (settlement.coreIntegrity() <= 0.0F) {
            player.sendSystemMessage(Component.literal("Repair the Town Center before starting another raid."));
            return 0;
        }
        if (!SettlementRaidManager.startStandard(player, settlement)) {
            player.sendSystemMessage(Component.literal("A raid is already active or could not be started."));
            return 0;
        }
        return 1;
    }

    private static int upgrade(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (s == null || !s.owner.equals(p.getUUID())) { p.sendSystemMessage(Component.literal("Only the owner can upgrade a settlement.")); return 0; }
        SettlementTier next = s.tier().next();
        if (next == s.tier()) { p.sendSystemMessage(Component.literal("This settlement is already a Kingdom.")); return 0; }
        if (!data.canUpgrade(s)) {
            p.sendSystemMessage(Component.literal("Kingdom requirements are incomplete: " + SettlementProgression.status(data, s)));
            return 0;
        }
        if (!SettlementCosts.contributionsComplete(s, next)) {
            p.sendSystemMessage(Component.literal("Contribute the remaining materials through the Town Center: "
                + SettlementCosts.contributionSummary(s, next)));
            return 0;
        }
        if (s.coreIntegrity() <= 0.0F) {
            p.sendSystemMessage(Component.literal("Repair the Town Center before attempting another promotion raid."));
            return 0;
        }
        if (SettlementRaidManager.isActive(source.getServer(), s)) {
            p.sendSystemMessage(Component.literal("A settlement raid is already active."));
            return 0;
        }
        if (!SettlementRaidManager.startPromotion(p, s)) {
            p.sendSystemMessage(Component.literal("Could not start the promotion defense. Your project materials remain invested; try again shortly."));
            return 0;
        }
        return 1;
    }

    private static int repairCore(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (s == null || !data.canManage(s, p.getUUID())) {
            p.sendSystemMessage(Component.literal("Only the owner or a steward can repair the Town Center."));
            return 0;
        }
        if (s.coreIntegrity() >= s.maxCoreIntegrity()) {
            p.sendSystemMessage(Component.literal("The Town Center is already fully repaired."));
            return 0;
        }
        if (!SettlementCosts.payRepair(p, 8)) {
            p.sendSystemMessage(Component.literal("Repairing the Town Center requires 8 iron ingots and 3 XP levels."));
            return 0;
        }
        data.repairCore(s, 50.0F);
        p.sendSystemMessage(Component.literal("Town Center repaired to " + Math.round(s.coreIntegrity())
            + "/" + Math.round(s.maxCoreIntegrity()) + " integrity."));
        return 1;
    }

    private static SettlementData.Settlement wallSettlement(ServerPlayer p, SettlementData data) {
        SettlementData.Settlement settlement = managedOrCurrent(p, data);
        return settlement != null && data.canManage(settlement, p.getUUID()) ? settlement : null;
    }

    private static List<BlockPos> wallPlan(ServerPlayer p, SettlementData data, String style, int height) {
        if (!style.equals("palisade") && !style.equals("stone") && !style.equals("fortified")) return List.of();
        BlockPos start = SettlementConstructionData.selection(p, false);
        BlockPos end = SettlementConstructionData.selection(p, true);
        if (start == null || end == null) return List.of();
        SettlementData.Settlement a = data.findAt(p.level().dimension().location(), start);
        SettlementData.Settlement b = data.findAt(p.level().dimension().location(), end);
        if (a == null || b == null || !a.id.equals(b.id)) return List.of();
        return SettlementConstructionData.plan(start.above(), end.above(), height, style, a.positions("gatehouse"));
    }

    private static Block wallMaterial(ServerPlayer p) {
        if (p.getOffhandItem().isEmpty()) return Blocks.AIR;
        return Block.byItem(p.getOffhandItem().getItem());
    }

    private static int wallPreview(CommandSourceStack source, String style, int height) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Stand inside a settlement you own or steward to plan its walls."));
            return 0;
        }
        List<BlockPos> positions = wallPlan(p, data, style, height);
        Block material = wallMaterial(p);
        if (positions.isEmpty() || material == Blocks.AIR) {
            p.sendSystemMessage(Component.literal("Select two points with the Builder's Wand, hold a block in your offhand, and choose palisade, stone or fortified."));
            return 0;
        }
        if (positions.size() > 768) {
            p.sendSystemMessage(Component.literal("This wall plan is too large. Maximum: 96 blocks long by 8 high."));
            return 0;
        }
        var level = p.serverLevel();
        for (BlockPos pos : positions) {
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D, 1, 0, 0, 0, 0);
        }
        p.sendSystemMessage(Component.literal("Wall preview: " + positions.size() + " blocks of "
            + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(material).toString() + ". Style: " + style + ". Gatehouse openings remain clear."));
        return 1;
    }

    private static int wallBuild(CommandSourceStack source, String style, int height) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Only an owner or steward can start settlement construction."));
            return 0;
        }
        List<BlockPos> positions = wallPlan(p, data, style, height);
        Block material = wallMaterial(p);
        if (positions.isEmpty() || material == Blocks.AIR) {
            p.sendSystemMessage(Component.literal("Invalid wall plan. Select two endpoints with the Builder's Wand and hold a block in your offhand."));
            return 0;
        }
        if (!SettlementConstructionData.get(source.getServer()).start(p, settlement, positions, material, style)) {
            p.sendSystemMessage(Component.literal("Construction could not start. Check material quantity, obstructions, territory boundaries and active projects."));
            return 0;
        }
        p.sendSystemMessage(Component.literal("Wall construction started: " + positions.size()
            + " blocks. Materials are committed; construction proceeds gradually while chunks remain loaded."));
        return 1;
    }

    private static int blueprintSave(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Only an owner or steward can save settlement blueprints."));
            return 0;
        }
        BlockPos first = SettlementConstructionData.selection(p, false);
        BlockPos second = SettlementConstructionData.selection(p, true);
        if (first == null || second == null) {
            p.sendSystemMessage(Component.literal("Select two opposite corners of your sample wall with the Builder's Wand first."));
            return 0;
        }
        SettlementBlueprintData.Blueprint blueprint = SettlementBlueprintData.get(source.getServer())
            .capture(p, settlement, name, first, second);
        if (blueprint == null) {
            p.sendSystemMessage(Component.literal("Blueprint could not be saved. Use a 1–32 block selection on each axis, inside your settlement, with at least one placeable block (maximum 4,096 captured blocks). Maximum 24 blueprints."));
            return 0;
        }
        SettlementConstructionData.clearSelection(p);
        p.sendSystemMessage(Component.literal("Saved '" + blueprint.name() + "'. Now select the wall route start and end with the Builder's Wand."));
        return 1;
    }

    private static int blueprintList(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Stand inside a settlement you manage to view its blueprints."));
            return 0;
        }
        List<String> names = SettlementBlueprintData.get(source.getServer()).names(settlement.id);
        p.sendSystemMessage(Component.literal(names.isEmpty() ? "This settlement has no saved blueprints."
            : "Settlement blueprints: " + String.join(", ", names)));
        return names.size();
    }

    private static int blueprintDelete(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Only an owner or steward can delete settlement blueprints."));
            return 0;
        }
        boolean removed = SettlementBlueprintData.get(source.getServer()).delete(settlement.id, name);
        p.sendSystemMessage(Component.literal(removed ? "Deleted blueprint '" + name + "'." : "No blueprint named '" + name + "' exists."));
        return removed ? 1 : 0;
    }

    private static List<SettlementBlueprintConstructionData.Placement> wallBlueprintPlan(
        ServerPlayer player, SettlementData data, SettlementData.Settlement settlement, String name) {
        BlockPos start = SettlementConstructionData.selection(player, false);
        BlockPos end = SettlementConstructionData.selection(player, true);
        if (start == null || end == null) return List.of();
        SettlementData.Settlement a = data.findAt(player.level().dimension().location(), start);
        SettlementData.Settlement b = data.findAt(player.level().dimension().location(), end);
        if (a == null || b == null || !a.id.equals(settlement.id) || !b.id.equals(settlement.id)) return List.of();
        SettlementBlueprintData.Blueprint blueprint = SettlementBlueprintData.get(player.server)
            .get(settlement.id, name);
        if (blueprint == null) return List.of();
        return SettlementBlueprintConstructionData.plan(player.serverLevel(), settlement, blueprint, start, end);
    }

    private static int wallBlueprintPreview(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Stand inside a settlement you manage to preview its walls."));
            return 0;
        }
        SettlementBlueprintData.Blueprint blueprint = SettlementBlueprintData.get(source.getServer())
            .get(settlement.id, name);
        if (blueprint == null) {
            p.sendSystemMessage(Component.literal("Blueprint '" + name + "' was not found. Use /settlement blueprint list."));
            return 0;
        }
        List<SettlementBlueprintConstructionData.Placement> placements = wallBlueprintPlan(p, data, settlement, name);
        if (placements.isEmpty()) {
            p.sendSystemMessage(Component.literal("Select two different route endpoints inside your settlement with the Builder's Wand."));
            return 0;
        }
        Map<String, Integer> required = SettlementBlueprintConstructionData.requirements(placements);
        if (required.isEmpty()) {
            p.sendSystemMessage(Component.literal("The blueprint contains blocks that cannot be supplied as items."));
            return 0;
        }
        int shown = 0;
        for (SettlementBlueprintConstructionData.Placement placement : placements) {
            if (shown >= 1200) break;
            BlockPos pos = BlockPos.of(placement.pos());
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D, 1, 0, 0, 0, 0);
            shown++;
        }
        p.sendSystemMessage(Component.literal("Blueprint preview '" + blueprint.name() + "': "
            + placements.size() + " blocks. Materials required:"));
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.parse(entry.getKey()));
            int available = SettlementBlueprintConstructionData.available(p.getInventory(), entry.getKey());
            p.sendSystemMessage(Component.literal("• " + entry.getValue() + " x " + item.getDescription().getString()
                + " (inventory: " + available + ")" + (available < entry.getValue() ? " — MISSING" : "")));
        }
        p.sendSystemMessage(Component.literal("Previewed " + shown + " projection points. Build with /settlement wall blueprint build " + name + "."));
        return 1;
    }

    private static int wallBlueprintBuild(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        if (settlement == null) {
            p.sendSystemMessage(Component.literal("Only an owner or steward can start blueprint construction."));
            return 0;
        }
        List<SettlementBlueprintConstructionData.Placement> placements = wallBlueprintPlan(p, data, settlement, name);
        if (placements.isEmpty()) {
            p.sendSystemMessage(Component.literal("Blueprint route is invalid. Check the saved blueprint and select two route endpoints."));
            return 0;
        }
        if (!SettlementBlueprintConstructionData.get(source.getServer()).start(p, settlement, placements)) {
            p.sendSystemMessage(Component.literal("Construction could not start. Check your personal inventory, route obstructions, territory boundary and active projects."));
            return 0;
        }
        p.sendSystemMessage(Component.literal("Blueprint construction started: " + placements.size()
            + " blocks. Required materials have been reserved from your inventory."));
        return 1;
    }

    private static int wallResume(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        boolean resumed = settlement != null && (SettlementConstructionData.get(source.getServer()).resume(settlement)
            | SettlementBlueprintConstructionData.get(source.getServer()).resume(settlement));
        p.sendSystemMessage(Component.literal(resumed ? "Wall construction resumed." : "No paused wall project was found."));
        return resumed ? 1 : 0;
    }

    private static int wallCancel(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement settlement = wallSettlement(p, data);
        SettlementBlueprintConstructionData blueprintProjects = SettlementBlueprintConstructionData.get(source.getServer());
        boolean blueprintCancelled = settlement != null && blueprintProjects.cancel(settlement, source.getServer());
        if (settlement != null && blueprintProjects.hasProject(settlement) && !blueprintCancelled) {
            p.sendSystemMessage(Component.literal("Load the Town Center chunk before cancelling so reserved materials can be safely returned."));
            return 0;
        }
        boolean legacyCancelled = settlement != null && SettlementConstructionData.get(source.getServer()).cancel(settlement);
        boolean cancelled = blueprintCancelled || legacyCancelled;
        p.sendSystemMessage(Component.literal(cancelled
            ? (blueprintCancelled ? "Blueprint project cancelled. Unplaced materials were returned to the builder or dropped at the Town Center." : "Legacy wall project cancelled.")
            : "No wall project was found."));
        return cancelled ? 1 : 0;
    }

    private static int wallStatus(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData.Settlement settlement = managedOrCurrent(p, SettlementData.get(source.getServer()));
        p.sendSystemMessage(Component.literal(SettlementConstructionData.get(source.getServer()).status(settlement)));
        p.sendSystemMessage(Component.literal(SettlementBlueprintConstructionData.get(source.getServer()).status(settlement)));
        return 1;
    }

    private static int togglePlayerRaids(CommandSourceStack source, boolean enabled) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (s == null || !s.owner.equals(p.getUUID())) { p.sendSystemMessage(Component.literal("Only the owner can change raid settings.")); return 0; }
        data.setPlayerRaids(s, enabled);
        p.sendSystemMessage(Component.literal("Player-initiated raids " + (enabled ? "enabled" : "disabled") + " for " + s.name + "."));
        return 1;
    }

    private static int toggleScheduledRaids(CommandSourceStack source, boolean enabled) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (s == null || !s.owner.equals(p.getUUID())) { p.sendSystemMessage(Component.literal("Only the owner can change raid settings.")); return 0; }
        data.setScheduledRaids(s, enabled);
        p.sendSystemMessage(Component.literal("Scheduled raids " + (enabled ? "opted in" : "opted out") + " for " + s.name + "."));
        return 1;
    }

    private static int raid(CommandSourceStack source, String targetName) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement attacker = managedOrCurrent(p, data);
        SettlementData.Settlement defender = data.findByName(targetName.trim());
        if (attacker == null || !data.canManage(attacker, p.getUUID())) { p.sendSystemMessage(Component.literal("You must manage a settlement to start a raid.")); return 0; }
        if (defender == null) { p.sendSystemMessage(Component.literal("No settlement named " + targetName + " was found.")); return 0; }
        if (!attacker.dimension.equals(defender.dimension)) { p.sendSystemMessage(Component.literal("Raids must be between settlements in the same dimension.")); return 0; }
        if (!data.startRaid(attacker, defender, false, source.getServer().overworld().getGameTime())) {
            p.sendSystemMessage(Component.literal("A raid is already active, or one of the settlements has player raids disabled."));
            return 0;
        }
        p.sendSystemMessage(Component.literal("Raid started against " + defender.name + ". Attackers must hold the defender's core area; defenses increase the required pressure."));
        return 1;
    }

    private static int contractList(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        SettlementEconomy economy = SettlementEconomy.get(source.getServer());
        String active = economy.activeContract(player.getUUID());
        if (active != null) {
            player.sendSystemMessage(Component.literal("Active contract: " + active + " — "
                + SettlementEconomy.contractDescription(active) + " — progress " + economy.contractProgress(player.getUUID())));
        } else {
            player.sendSystemMessage(Component.literal("Available contracts:"));
            for (String id : List.of("iron_delivery", "pillager_hunt", "fortress_scout", "bastion_clear", "settlement_defense")) {
                player.sendSystemMessage(Component.literal(id + " — " + SettlementEconomy.contractDescription(id)));
            }
            player.sendSystemMessage(Component.literal("Accept one with /settlement contract accept <id>, then claim it with /settlement contract claim."));
        }
        return 1;
    }

    private static int contractAccept(CommandSourceStack source, String id) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean accepted = SettlementEconomy.get(source.getServer()).acceptContract(player.getUUID(), id);
        player.sendSystemMessage(Component.literal(accepted
            ? "Contract accepted: " + SettlementEconomy.contractDescription(id)
            : "Could not accept that contract. Finish your active contract first and check /settlement contract list."));
        return accepted ? 1 : 0;
    }

    private static int contractClaim(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean claimed = SettlementEconomy.get(source.getServer()).claimContract(player, SettlementData.get(source.getServer()));
        if (!claimed) player.sendSystemMessage(Component.literal("Your contract is not complete yet, or its required items/achievement are missing."));
        return claimed ? 1 : 0;
    }

    private static int bountyPlace(CommandSourceStack source, ServerPlayer target, int coins)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer issuer = source.getPlayerOrException();
        boolean placed = SettlementEconomy.get(source.getServer()).placeBounty(issuer, target, coins);
        if (!placed) issuer.sendSystemMessage(Component.literal("Could not place the bounty. You need enough Silver Coins, cannot target yourself, and only one bounty may be active per player."));
        return placed ? 1 : 0;
    }

    private static int bountyList(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Map<java.util.UUID, SettlementEconomy.Bounty> bounties = SettlementEconomy.get(source.getServer()).bounties();
        if (bounties.isEmpty()) {
            player.sendSystemMessage(Component.literal("There are no active player bounties."));
            return 1;
        }
        player.sendSystemMessage(Component.literal("Active player bounties:"));
        for (var entry : bounties.entrySet()) {
            ServerPlayer target = source.getServer().getPlayerList().getPlayer(entry.getKey());
            String name = target == null ? entry.getKey().toString().substring(0, 8) : target.getGameProfile().getName();
            player.sendSystemMessage(Component.literal(name + " — " + entry.getValue().amount() + " Silver Coins"));
        }
        return 1;
    }

    private static int disband(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = data.ownedBy(p.getUUID());
        if (s == null) { p.sendSystemMessage(Component.literal("You do not own a settlement.")); return 0; }
        if (SettlementRaidManager.isActive(source.getServer(), s)) {
            p.sendSystemMessage(Component.literal("You cannot disband a settlement during an active promotion raid."));
            return 0;
        }
        SettlementBlueprintConstructionData blueprintProjects = SettlementBlueprintConstructionData.get(source.getServer());
        if (blueprintProjects.hasProject(s) && !blueprintProjects.cancel(s, source.getServer())) {
            p.sendSystemMessage(Component.literal("Load the Town Center chunk before disbanding so reserved construction materials can be safely returned."));
            return 0;
        }
        var level = source.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, s.dimension));
        SettlementBlueprintData.get(source.getServer()).remove(s.id);
        SettlementConstructionData.get(source.getServer()).cancel(s);
        if (level != null) {
            for (String type : List.of("defense", "industry", "living", "farm", "blacksmith", "mine", "workshop",
                    "barracks", "palace", "watchtower", "gatehouse", "ballista", "trap")) {
                for (BlockPos marker : s.registeredPositions(type)) level.removeBlock(marker, false);
            }
            if (level.getBlockState(s.center).is(SettlementBlocks.CORE.get())) level.removeBlock(s.center, false);
        }
        data.remove(s.id);
        p.sendSystemMessage(Component.literal("Settlement " + s.name + " disbanded."));
        return 1;
    }
}
