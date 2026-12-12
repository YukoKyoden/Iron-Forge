package com.hearthclimate;

import java.util.Map;
import java.util.WeakHashMap;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod(HearthClimate.ID)
public final class HearthClimate {
    public static final String ID = "hearthclimate";
    private static final String KEY = "hearthclimate";
    private static final ResourceLocation HEART_LOSS = ResourceLocation.fromNamespaceAndPath(ID, "heart_loss");
    private final Map<ServerPlayer, MovementSample> movement = new WeakHashMap<>();

    public HearthClimate(IEventBus modBus) {
        modBus.addListener(ClimateReading::register);
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::allowDaytimeSleep);
        NeoForge.EVENT_BUS.addListener(this::continueDaytimeSleep);
        NeoForge.EVENT_BUS.addListener(this::recordCombat);
        NeoForge.EVENT_BUS.addListener(this::drinkBottle);
        NeoForge.EVENT_BUS.addListener(this::clonePlayer);
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("climate").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            CompoundTag data = state(player);
            int temperature = data.getInt("temperature");
            String water = data.getInt("water") >= 3600 ? "Thirsty" : "Okay";
            context.getSource().sendSuccess(() -> Component.literal(
                "Climate: " + ClimateMath.condition(temperature) + " (" + temperature + ") | Water: " + water
                    + " | Cold hearts: " + data.getInt("coldHearts") + " | Frostbite: " + data.getInt("frostbite")
                    + " | Awake: " + data.getInt("awakeTicks") / 1200 + " fatigue marks"), false);
            if (player.isCreative() || player.isSpectator()) {
                context.getSource().sendSuccess(() -> Component.literal("Exposure effects are paused in this game mode."), false);
            }
            return 1;
        }));
    }

    private void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        if (player.isCreative() || player.isSpectator()) {
            applyHealthPenalty(player, 0);
            return;
        }

        CompoundTag data = state(player);
        tickRest(player, data);
        if (player.tickCount % 20 != 0) return;

        int water = Math.min(3600, data.getInt("water") + ClimateMath.thirstIncrement(data.getInt("temperature")));
        if (water >= 15 && drinkingFromSource(player)) {
            int sip = data.getInt("sip") + 1;
            data.putInt("sip", sip);
            if (sip >= 2) {
                hydrate(player);
                water = 0;
            }
        } else {
            data.putInt("sip", 0);
        }
        data.putInt("water", water);
        boolean inWater = player.isInWaterOrBubble();
        boolean underground = underground(player);
        boolean fighting = underground && armorPieces(player) == 4
            && data.getLong("fightingUntil") > player.level().getGameTime();

        int ambient = ambientTemperature(player, inWater);
        if (fighting) ambient = Math.max(ambient, 58);
        if (water >= 3600 && ambient > 0) ambient += 12;

        int current = data.getInt("temperature");
        int step = ClimateMath.temperatureStep(current, ambient, inWater, fighting);
        int temperature = ClimateMath.approach(current, ambient, step);
        data.putInt("temperature", temperature);

        tickCold(player, data, temperature);
        tickHeat(player, data, temperature);
        ClimateReading.send(player, temperature,
            ClimateMath.exhaustionPercent(data.getInt("awakeTicks")),
            ClimateMath.thirstPercent(water));

        if (water >= 3600 && temperature < 55 && player.tickCount % 300 == 0) {
            notify(player, "You're thirsty. Drink a water bottle or crouch and look at a water source.");
        }
    }

    private void tickRest(ServerPlayer player, CompoundTag data) {
        if (player.isSleeping()) {
            if (!player.level().isDay()) {
                if (player.getSleepTimer() >= 99) data.putInt("awakeTicks", 0);
                return;
            }
            int napTicks = data.getInt("napTicks") + 1;
            if (napTicks >= 400) {
                data.putInt("awakeTicks", 0);
                data.remove("napTicks");
                player.stopSleepInBed(false, true);
                notify(player, "You feel rested.");
            } else {
                data.putInt("napTicks", napTicks);
            }
            return;
        }

        data.remove("napTicks");
        int oldAwake = data.getInt("awakeTicks");
        int awake = Math.min(24400, oldAwake + 1);
        if (awake >= 24400) awake = 24000;
        data.putInt("awakeTicks", awake);
        if (oldAwake < 24000 && awake == 24000) {
            notify(player, "You're exhausted. Find a safe bed and rest for 20 seconds.");
        }
        if (awake >= 24000 && (awake - 24000) % 400 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, false, true));
        }
    }

    private void allowDaytimeSleep(CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        if (event.getProblem() != net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_POSSIBLE_NOW || player.isCreative()) return;
        BlockPos bed = event.getPos();
        AABB area = new AABB(bed).inflate(8.0D, 5.0D, 8.0D);
        boolean unsafe = !player.level().getEntitiesOfClass(Monster.class, area,
            monster -> monster.isPreventingPlayerRest(player)).isEmpty();
        event.setProblem(unsafe ? net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_SAFE : null);
    }

    private void continueDaytimeSleep(CanContinueSleepingEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isCreative()
            && event.getProblem() == net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_POSSIBLE_NOW) {
            event.setContinueSleeping(true);
        }
    }

    private void recordCombat(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || event.getSource().getEntity() == null) return;
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) warmFromCombat(attacker);
        if (event.getEntity() instanceof ServerPlayer victim) warmFromCombat(victim);
    }

    private void warmFromCombat(ServerPlayer player) {
        if (!player.isCreative() && underground(player) && armorPieces(player) == 4) {
            state(player).putLong("fightingUntil", player.level().getGameTime() + 500L);
        }
    }

    private boolean underground(ServerPlayer player) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        return level.dimensionType().hasSkyLight() && pos.getY() < level.getSeaLevel() - 12
            && !level.canSeeSky(pos.above());
    }

    private int armorPieces(ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getArmorSlots()) if (!stack.isEmpty()) count++;
        return count;
    }

    private int ambientTemperature(ServerPlayer player, boolean inWater) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        float biomeTemperature = level.getBiome(pos).value().getBaseTemperature();
        boolean underground = underground(player);
        boolean night = level.dimensionType().hasSkyLight() && level.isNight();
        int armor = armorPieces(player);
        int ambient = ClimateMath.biomeBase(biomeTemperature);

        if (night) ambient -= underground ? 10 : 42;
        else if (underground && ambient > 0 && level.dimensionType().hasSkyLight()) ambient -= 28;

        if (ambient < 0) {
            ambient += armor * 8;
            if (nearbyFire(level, pos)) ambient += 58;
        } else if (ambient > 0) {
            ambient += armor * 4;
        }

        MovementSample previous = movement.put(player, new MovementSample(level, player.getX(), player.getZ()));
        if (previous != null && previous.level == level && !player.isPassenger() && !player.isFallFlying() && !inWater) {
            double dx = player.getX() - previous.x;
            double dz = player.getZ() - previous.z;
            double distanceSquared = dx * dx + dz * dz;
            if (distanceSquared >= 0.25D && distanceSquared <= 100.0D) ambient += player.isSprinting() ? 4 : 2;
        }

        if (underground) ambient = Math.min(-12, ambient - 34);
        else if (player.isInWaterRainOrBubble()) ambient -= 14;
        return ClimateMath.clampTemperature(ambient);
    }

    private boolean nearbyFire(Level level, BlockPos center) {
        BlockPos min = center.offset(-4, -2, -4);
        BlockPos max = center.offset(4, 2, 4);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.distSqr(center) > 16.0D || !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockState block = level.getBlockState(pos);
            boolean fire = block.is(Blocks.FIRE) || block.is(Blocks.SOUL_FIRE);
            if (!fire && block.getBlock() instanceof CampfireBlock) fire = block.getValue(CampfireBlock.LIT);
            if (!fire) continue;

            Vec3 from = new Vec3(center.getX() + 0.5D, center.getY() + 1.62D, center.getZ() + 0.5D);
            BlockHitResult hit = level.clip(new ClipContext(from, Vec3.atCenterOf(pos),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.MISS || !hit.getBlockPos().equals(pos)) return true;
        }
        return false;
    }

    private void tickCold(ServerPlayer player, CompoundTag data, int temperature) {
        int cold = data.getInt("cold");
        int coldHearts = data.getInt("coldHearts");
        int frostbite = data.getInt("frostbite");

        if (temperature <= -30) {
            cold = Math.min(270, cold + 1);
            if (cold >= 15) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45,
                temperature <= -55 ? 1 : 0, false, false, true));
            if (cold == 1) notify(player, "You're cold. Find shelter or warm up by a fire.");
            if (cold % 90 == 0) {
                int next = ClimateMath.coldHeartsAfterExposure(coldHearts);
                if (next > coldHearts) notify(player, "Cold cost you one max heart. Warm up to recover it.");
                coldHearts = next;
            }
        } else {
            cold = 0;
            if (temperature >= -12 && player.tickCount % 200 == 0) coldHearts = ClimateMath.coldHeartsAfterRecovery(coldHearts);
        }

        int severeCold = temperature <= -60 ? data.getInt("severeCold") + 1 : 0;
        if (severeCold >= 480 && frostbite < 3) {
            frostbite = ClimateMath.frostbiteAfterExposure(frostbite);
            severeCold = 0;
            notify(player, "Frostbite! You permanently lost one heart.");
        }

        data.putInt("cold", cold);
        data.putInt("coldHearts", coldHearts);
        data.putInt("severeCold", Math.min(480, severeCold));
        data.putInt("frostbite", frostbite);
        applyHealthPenalty(player, coldHearts + frostbite);
    }

    private void applyHealthPenalty(ServerPlayer player, int hearts) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) return;
        AttributeModifier existing = maxHealth.getModifier(HEART_LOSS);
        double amount = -2.0D * hearts;
        if (existing != null && existing.amount() == amount) return;
        if (existing != null) maxHealth.removeModifier(HEART_LOSS);
        if (hearts > 0) {
            maxHealth.addTransientModifier(new AttributeModifier(HEART_LOSS, amount, AttributeModifier.Operation.ADD_VALUE));
            player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        }
    }

    private void tickHeat(ServerPlayer player, CompoundTag data, int temperature) {
        int heat = temperature >= 35 ? data.getInt("heat") + 1 : 0;
        data.putInt("heat", heat);
        if (heat == 1) notify(player, "You're getting hot. Look for shade or water.");
        if (heat > 0 && heat % 110 == 0) {
            player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - 1));
        }

        int severeHeat = temperature >= 55 ? data.getInt("severeHeat") + 1 : 0;
        int blackoutHeat = temperature >= 62 ? data.getInt("blackoutHeat") + 1 : 0;
        data.putInt("severeHeat", severeHeat);
        data.putInt("blackoutHeat", blackoutHeat);

        if (severeHeat >= 120 && severeHeat % 30 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false, true));
        }
        if (blackoutHeat >= 240 && blackoutHeat % 120 == 0) {
            notify(player, "You passed out from heat.");
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 55, 0, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 9, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 55, 4, false, false, true));
        }
    }

    private boolean drinkingFromSource(ServerPlayer player) {
        if (!player.isShiftKeyDown()) return false;
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(4.5D));
        BlockHitResult hit = player.level().clip(new ClipContext(start, end,
            ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        var fluid = player.level().getFluidState(hit.getBlockPos());
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    private void drinkBottle(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack item = event.getItem();
        if (!item.is(Items.POTION)) return;
        PotionContents contents = item.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (contents.potion().map(potion -> potion.is(Potions.WATER)).orElse(false)) hydrate(player);
    }

    private void hydrate(ServerPlayer player) {
        CompoundTag data = state(player);
        data.putInt("water", 0);
        data.putInt("sip", 0);
        int temperature = data.getInt("temperature");
        if (temperature > 0) data.putInt("temperature", Math.max(0, temperature - 18));
        notify(player, "You drank water.");
    }

    private void clonePlayer(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getOriginal() instanceof ServerPlayer original)) return;
        CompoundTag old = state(original);
        CompoundTag copy = event.isWasDeath() ? new CompoundTag() : old.copy();
        copy.putInt("frostbite", old.getInt("frostbite"));
        copy.putInt("water", old.getInt("water"));
        copy.putInt("awakeTicks", old.getInt("awakeTicks"));
        copy.remove("napTicks");
        player.getPersistentData().put(KEY, copy);
    }

    private static CompoundTag state(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(KEY)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    private static void notify(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), false);
    }

    private record MovementSample(Level level, double x, double z) {}
}
