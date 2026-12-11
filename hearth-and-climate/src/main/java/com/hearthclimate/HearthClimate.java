package com.hearthclimate;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(HearthClimate.ID)
public final class HearthClimate {
    public static final String ID = "hearthclimate";
    private static final String KEY = "HearthClimate";

    public HearthClimate(IEventBus modBus) {
        Settings.load();
        modBus.addListener(ClimateSync::register);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::drink);
        NeoForge.EVENT_BUS.addListener(this::canSleep);
        NeoForge.EVENT_BUS.addListener(this::continueSleeping);
        NeoForge.EVENT_BUS.addListener(this::wake);
    }

    private static net.minecraft.nbt.CompoundTag state(ServerPlayer player) {
        var root = player.getPersistentData();
        if (!root.contains(KEY)) root.put(KEY, new net.minecraft.nbt.CompoundTag());
        return root.getCompound(KEY);
    }

    private void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        var data = state(player);
        if (!data.getBoolean("Initialized")) {
            data.putBoolean("Initialized", true);
            data.putInt("Temperature", 50);
            data.putInt("Hydration", 100);
            data.putInt("Fatigue", 0);
        }

        if (player.isSleeping()) {
            if (data.getBoolean("DayRest")) {
                int restTicks = data.getInt("RestTicks") + 1;
                data.putInt("RestTicks", restTicks);
            }
            if (player.tickCount % 10 == 0) ClimateSync.send(player, data.getInt("Temperature"), data.getInt("Hydration"), data.getInt("Fatigue"));
            return;
        }

        int drinkCooldown = data.getInt("DrinkCooldown");
        if (drinkCooldown > 0) data.putInt("DrinkCooldown", drinkCooldown - 1);

        int temperature = data.getInt("Temperature");
        if (Settings.on("temperatureEnabled") && player.tickCount % Settings.num("temperatureStepTicks", 40, 5, 200) == 0) {
            int target = targetTemperature(player);
            temperature = ClimateMath.approach(temperature, target, 1);
            data.putInt("Temperature", temperature);
            updateThermalEffects(player, data, temperature);
        }

        if (Settings.on("thirstEnabled")) {
            int counter = data.getInt("HydrationTicks") + (temperature > 75 ? 2 : 1);
            int drainAt = Settings.num("thirstDrainTicks", 1200, 200, 12000);
            if (player.isInWater() || player.isUnderWater()) counter = Math.max(0, counter - 2);
            if (counter >= drainAt) {
                data.putInt("Hydration", ClimateMath.hydrationAfterDrain(data.getInt("Hydration"), 1));
                counter -= drainAt;
            }
            data.putInt("HydrationTicks", counter);
            updateHydrationEffects(player, data);
        }

        if (Settings.on("fatigueEnabled")) {
            int counter = data.getInt("FatigueTicks") + 1;
            int drainAt = Settings.num("fatigueDrainTicks", 1200, 200, 12000);
            if (counter >= drainAt) {
                data.putInt("Fatigue", ClimateMath.fatigueAfterAwakeMinute(data.getInt("Fatigue")));
                counter -= drainAt;
            }
            data.putInt("FatigueTicks", counter);
            updateFatigueEffects(player, data);
        }

        if (player.tickCount % 10 == 0) {
            ClimateSync.send(player, data.getInt("Temperature"), data.getInt("Hydration"), data.getInt("Fatigue"));
        }
    }

    private int targetTemperature(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        float biome = player.level().getBiome(pos).value().getBaseTemperature();
        long time = player.level().getDayTime() % 24000L;
        boolean night = time >= 13000L && time <= 23000L;
        boolean raining = player.level().isRainingAt(pos);
        int armorWarmth = 0;
        for (var stack : player.getArmorSlots()) {
            if (stack.isEmpty()) continue;
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if (id.contains("leather") || id.contains("wool")) armorWarmth += 4;
            else if (id.contains("fur") || id.contains("hide")) armorWarmth += 5;
            else if (id.contains("chainmail") || id.contains("iron")) armorWarmth += 1;
        }
        int heat = nearbyHeat(player, pos);
        return ClimateMath.targetTemperature(biome, night, raining, pos.getY(),
            player.isInWater() || player.isUnderWater(), armorWarmth, heat);
    }

    private int nearbyHeat(ServerPlayer player, BlockPos center) {
        int best = 0;
        for (int x = -4; x <= 4; x += 2) for (int y = -2; y <= 2; y += 2) for (int z = -4; z <= 4; z += 2) {
            var state = player.level().getBlockState(center.offset(x, y, z));
            if (state.is(Blocks.LAVA)) best = Math.max(best, 28);
            else if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) best = Math.max(best, 18);
            else if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.MAGMA_BLOCK)) best = Math.max(best, 12);
        }
        return best;
    }

    private void updateThermalEffects(ServerPlayer player, net.minecraft.nbt.CompoundTag data, int temperature) {
        if (!Settings.on("effectsEnabled")) return;
        int coldTicks = data.getInt("ColdTicks");
        int hotTicks = data.getInt("HotTicks");
        if (ClimateMath.isCold(temperature)) {
            coldTicks += Settings.num("temperatureStepTicks", 40, 5, 200);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0, true, false, false));
            if (ClimateMath.isSevereCold(temperature) && coldTicks >= 1200 && player.tickCount % 200 == 0) {
                player.hurt(player.damageSources().freeze(), 1.0F);
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0, true, false, false));
            }
            if (temperature <= 5 && coldTicks >= 2400) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1, true, false, false));
            }
        } else coldTicks = Math.max(0, coldTicks - 80);

        if (ClimateMath.isHot(temperature)) {
            hotTicks += Settings.num("temperatureStepTicks", 40, 5, 200);
            player.getFoodData().addExhaustion(0.02F);
            if (ClimateMath.isSevereHeat(temperature) && hotTicks >= 600 && player.tickCount % 200 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, true, false, false));
            }
            if (temperature >= 97 && hotTicks >= 2400 && player.tickCount % 400 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, true, false, false));
            }
        } else hotTicks = Math.max(0, hotTicks - 80);
        data.putInt("ColdTicks", coldTicks);
        data.putInt("HotTicks", hotTicks);
    }

    private void updateHydrationEffects(ServerPlayer player, net.minecraft.nbt.CompoundTag data) {
        if (!Settings.on("effectsEnabled")) return;
        int hydration = data.getInt("Hydration");
        if (hydration <= 25) player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, false));
        if (hydration <= 0 && player.tickCount % 400 == 0) {
            player.getFoodData().addExhaustion(1.0F);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 0, true, false, false));
        }
    }

    private void updateFatigueEffects(ServerPlayer player, net.minecraft.nbt.CompoundTag data) {
        if (!Settings.on("effectsEnabled")) return;
        int fatigue = data.getInt("Fatigue");
        if (fatigue >= 70 && player.tickCount % 600 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
        }
        if (fatigue >= 95 && player.tickCount % 400 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1, true, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, true, false, false));
        }
    }

    private void drink(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.getMainHandItem().isEmpty()) return;
        var fluid = event.getLevel().getFluidState(event.getPos());
        if (!fluid.is(Fluids.WATER) || !fluid.isSource()) return;
        var data = state(player);
        if (data.getInt("DrinkCooldown") > 0) return;
        int before = data.getInt("Hydration");
        data.putInt("Hydration", ClimateMath.clamp(before + 35));
        data.putInt("DrinkCooldown", 200);
        player.displayClientMessage(Component.literal("You drink from the water source."), true);
        event.setCanceled(true);
    }

    private void canSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != Player.BedSleepingProblem.NOT_POSSIBLE_NOW) return;
        ServerPlayer player = event.getEntity();
        var data = state(player);
        data.putBoolean("DayRest", true);
        data.putInt("RestTicks", 0);
        event.setProblem(null);
    }

    private void continueSleeping(CanContinueSleepingEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = state(player);
        if (!data.getBoolean("DayRest")) return;
        event.setContinueSleeping(data.getInt("RestTicks") < Settings.num("daySleepTicks", 400, 100, 1200));
    }

    private void wake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = state(player);
        data.putInt("Fatigue", 0);
        data.putInt("FatigueTicks", 0);
        data.putBoolean("DayRest", false);
        data.putInt("RestTicks", 0);
    }
}
