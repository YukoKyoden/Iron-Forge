package com.vigoroushandshake.settlement;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SettlementCommands {
    private SettlementCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("settlement")
            .then(Commands.literal("info").executes(ctx -> info(ctx.getSource())))
            .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
            .then(Commands.literal("rename").then(Commands.argument("name", StringArgumentType.greedyString())
                .executes(ctx -> rename(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
            .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player())
                .executes(ctx -> invite(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
            .then(Commands.literal("leave").executes(ctx -> leave(ctx.getSource())))
            .then(Commands.literal("home")
                .then(Commands.literal("set").executes(ctx -> setHome(ctx.getSource())))
                .then(Commands.literal("info").executes(ctx -> homeInfo(ctx.getSource()))))
            .then(Commands.literal("upgrade").executes(ctx -> upgrade(ctx.getSource())))
            .then(Commands.literal("core").then(Commands.literal("repair").executes(ctx -> repairCore(ctx.getSource()))))
            .then(Commands.literal("wall")
                .then(Commands.literal("preview").then(Commands.argument("style", StringArgumentType.word())
                    .then(Commands.argument("height", IntegerArgumentType.integer(2, 8))
                        .executes(ctx -> wallPreview(ctx.getSource(), StringArgumentType.getString(ctx, "style"), IntegerArgumentType.getInteger(ctx, "height"))))))
                .then(Commands.literal("build").then(Commands.argument("style", StringArgumentType.word())
                    .then(Commands.argument("height", IntegerArgumentType.integer(2, 8))
                        .executes(ctx -> wallBuild(ctx.getSource(), StringArgumentType.getString(ctx, "style"), IntegerArgumentType.getInteger(ctx, "height"))))))
                .then(Commands.literal("resume").executes(ctx -> wallResume(ctx.getSource())))
                .then(Commands.literal("cancel").executes(ctx -> wallCancel(ctx.getSource())))
                .then(Commands.literal("status").executes(ctx -> wallStatus(ctx.getSource()))))
            .then(Commands.literal("raids")
                .then(Commands.literal("player").then(Commands.argument("enabled", BoolArgumentType.bool())
                    .executes(ctx -> togglePlayerRaids(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled")))))
                .then(Commands.literal("scheduled").then(Commands.argument("enabled", BoolArgumentType.bool())
                    .executes(ctx -> toggleScheduledRaids(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled"))))))
            .then(Commands.literal("raid").then(Commands.argument("target", StringArgumentType.greedyString())
                .executes(ctx -> raid(ctx.getSource(), StringArgumentType.getString(ctx, "target")))))
            .then(Commands.literal("disband").executes(ctx -> disband(ctx.getSource())))
        );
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
        p.sendSystemMessage(Component.literal(s.name + " — " + s.tier().label + " | Radius " + s.tier().radius
            + " | Members " + s.memberCount() + "/" + s.tier().memberLimit
            + " | Buildings " + s.buildingCount() + "/" + s.tier().buildingLimit));
        p.sendSystemMessage(Component.literal("Defense " + s.count("defense") + " · Industry " + s.count("industry")
            + " · Living " + s.count("living") + " | Watchtowers " + s.count("watchtower") + "/"
            + s.tier().requiredWatchtowers + " | Defense structures " + s.defenseStructureCount() + "/" + s.tier().defenseCapacity));
        p.sendSystemMessage(Component.literal("Town Center integrity " + Math.round(s.coreIntegrity()) + "/"
            + Math.round(s.maxCoreIntegrity()) + " | Raid wins " + s.raidWins() + " · Defenses " + s.raidDefenses()));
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
        if (!data.addMember(s, target.getUUID())) { p.sendSystemMessage(Component.literal("They are already a member or your settlement is full.")); return 0; }
        p.sendSystemMessage(Component.literal(target.getGameProfile().getName() + " joined " + s.name + "."));
        target.sendSystemMessage(Component.literal("You joined " + s.name + ". Use /settlement home set to make it your Home Settlement."));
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

    private static int upgrade(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = managedOrCurrent(p, data);
        if (s == null || !s.owner.equals(p.getUUID())) { p.sendSystemMessage(Component.literal("Only the owner can upgrade a settlement.")); return 0; }
        SettlementTier next = s.tier().next();
        if (next == s.tier()) { p.sendSystemMessage(Component.literal("This settlement is already a Kingdom.")); return 0; }
        int required = SettlementMath.buildingsRequiredFor(next);
        if (s.count("defense") < required || s.count("industry") < required || s.count("living") < required) {
            p.sendSystemMessage(Component.literal("To reach " + next.label + ", register at least " + required
                + " Defense, " + required + " Industry, and " + required + " Living buildings."));
            return 0;
        }
        if (!data.canUpgrade(s)) {
            p.sendSystemMessage(Component.literal("The expanded territory would overlap another settlement."));
            return 0;
        }
        if (!data.upgrade(s)) return 0;
        p.sendSystemMessage(Component.literal(s.name + " is now a " + s.tier().label + ". Territory radius: " + s.tier().radius + " blocks."));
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

    private static int disband(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        SettlementData data = SettlementData.get(source.getServer());
        SettlementData.Settlement s = data.ownedBy(p.getUUID());
        if (s == null) { p.sendSystemMessage(Component.literal("You do not own a settlement.")); return 0; }
        var level = source.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, s.dimension));
        if (level != null && level.getBlockState(s.center).is(SettlementBlocks.CORE.get())) level.removeBlock(s.center, false);
        data.remove(s.id);
        p.sendSystemMessage(Component.literal("Settlement " + s.name + " disbanded."));
        return 1;
    }
}
