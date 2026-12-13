package com.vigoroushandshake.settlement;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.providers.EnchantmentProvider;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/** Player-local, kingdom-driven hostile difficulty. It never uses distance from a settlement. */
public final class SettlementDifficulty {
    public static final String RAID_TAG = "settlement_system_raid";
    public static final String SCALED_TAG = "settlement_system_scaled";
    public static final String ELITE_TAG = "settlement_system_elite";
    public static final String CHAMPION_TAG = "settlement_system_champion";
    public static final String INVADER_TAG = "settlement_system_invader";

    private SettlementDifficulty() {}

    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!SettlementConfig.ENABLE_WORLD_DIFFICULTY.get()) return;
        if (!(event.getEntity() instanceof Monster mob) || !(mob.level() instanceof ServerLevel level)
                || mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return;
        if (mob.getTags().contains(SCALED_TAG) || mob.getTags().contains(RAID_TAG)) return;
        if (SettlementConfig.ENABLE_DEFENSE_AURA.get()
                && event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.NATURAL
                && suppressNearDefenses(event, mob, level)) return;
        ServerPlayer nearest = null;
        double playerRadius = SettlementConfig.PLAYER_DIFFICULTY_RADIUS.get();
        double nearestDistance = playerRadius * playerRadius;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            double distance = player.distanceToSqr(mob);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = player;
            }
        }
        if (nearest == null) return;
        SettlementTier tier = SettlementData.get(level.getServer()).playerTier(nearest.getUUID());
        if (tier == SettlementTier.HAVEN) return;
        apply(mob, tier, true);
    }

    /** Active defenses make only the immediate Town Center area safer; they never lower the player's world tier. */
    private static boolean suppressNearDefenses(FinalizeSpawnEvent event, Monster mob, ServerLevel level) {
        SettlementData.Settlement settlement = SettlementData.get(level.getServer())
            .findAt(level.dimension().location(), mob.blockPosition());
        if (settlement == null || !SettlementMath.inside(settlement.center.getX(), settlement.center.getZ(),
                mob.blockPosition().getX(), mob.blockPosition().getZ(), 48)) return false;
        int nearbyTowers = (int)settlement.positions("watchtower").stream()
            .filter(pos -> mob.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= Math.pow(SettlementConfig.DEFENSE_AURA_RADIUS.get(), 2)).count();
        int nearbyBallistas = (int)settlement.positions("ballista").stream()
            .filter(pos -> mob.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= Math.pow(SettlementConfig.DEFENSE_AURA_RADIUS.get(), 2)).count();
        int nearbyTraps = (int)settlement.positions("trap").stream()
            .filter(pos -> mob.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= Math.pow(SettlementConfig.DEFENSE_AURA_RADIUS.get(), 2)).count();
        float suppression = (float)Math.min(SettlementConfig.MAX_DEFENSE_SPAWN_SUPPRESSION.get(),
            nearbyTowers * 0.08D + nearbyBallistas * 0.12D + nearbyTraps * 0.05D);
        if (suppression > 0.0F && mob.getRandom().nextFloat() < suppression) {
            event.setSpawnCancelled(true);
            return true;
        }
        return false;
    }

    /** Raid mobs are scaled to the raid's target tier, not whichever player happens to be nearest. */
    public static void applyRaidMob(Mob mob, SettlementTier tier) {
        if (mob instanceof Monster monster && tier != null) {
            if (tier != SettlementTier.HAVEN) apply(monster, tier, false);
            AttributeInstance health = monster.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(Math.min(160.0D, health.getBaseValue() * (1.25D + tier.ordinal() * 0.12D)));
                monster.setHealth((float)health.getValue());
            }
            AttributeInstance damage = monster.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage != null) damage.setBaseValue(damage.getBaseValue() * (1.15D + tier.ordinal() * 0.08D));
        }
    }

    private static void apply(Monster mob, SettlementTier tier, boolean allowElite) {
        int level = tier.ordinal();
        double[] armor = {0.0D, 1.0D, 2.0D, 3.0D, 5.0D, 7.0D};
        double[] toughness = {0.0D, 0.0D, 0.0D, 0.5D, 1.0D, 2.0D};
        double[] damage = {1.0D, 1.04D, 1.08D, 1.12D, 1.16D, 1.20D};

        AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(Math.min(80.0D, maxHealth.getBaseValue() * tier.healthMultiplier()));
            mob.setHealth((float)maxHealth.getValue());
        }
        addAttribute(mob, Attributes.ARMOR, armor[level]);
        addAttribute(mob, Attributes.ARMOR_TOUGHNESS, toughness[level]);
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) attack.setBaseValue(attack.getBaseValue() * damage[level]);

        equipForTier(mob, tier);
        mob.addTag(SCALED_TAG);
        mob.addTag("settlement_system_tier_" + level);

        if (!allowElite || !SettlementConfig.ENABLE_ELITE_ENCOUNTERS.get()) return;
        float eliteChance = new float[]{0.0F, 0.012F, 0.022F, 0.035F, 0.05F, 0.065F}[level];
        float championChance = level >= 3 ? new float[]{0,0,0,0.004F,0.009F,0.014F}[level] : 0.0F;
        float invaderChance = level >= 4 ? new float[]{0,0,0,0,0.0015F,0.003F}[level] : 0.0F;
        float roll = mob.getRandom().nextFloat();
        if (roll < invaderChance) {
            empower(mob, tier, INVADER_TAG, "Invader", ChatFormatting.DARK_PURPLE, 1.65D, 6.0D);
            announceInvader(mob, tier);
        } else if (roll < invaderChance + championChance) {
            empower(mob, tier, CHAMPION_TAG, "Champion", ChatFormatting.GOLD, 1.45D, 4.0D);
        } else if (roll < invaderChance + championChance + eliteChance) {
            empower(mob, tier, ELITE_TAG, "Elite", ChatFormatting.YELLOW, 1.28D, 2.0D);
        }
    }

    private static void addAttribute(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(instance.getBaseValue() + amount);
    }

    private static void equipForTier(Monster mob, SettlementTier tier) {
        int level = tier.ordinal();
        float chance = new float[]{0.0F, 0.22F, 0.32F, 0.42F, 0.55F, 0.68F}[level];
        if (mob.getRandom().nextFloat() > chance) return;

        ItemStack helmet = ItemStack.EMPTY, chest = ItemStack.EMPTY, legs = ItemStack.EMPTY, boots = ItemStack.EMPTY;
        if (level == 1) {
            helmet = new ItemStack(Items.LEATHER_HELMET); chest = new ItemStack(Items.CHAINMAIL_CHESTPLATE);
            legs = new ItemStack(Items.LEATHER_LEGGINGS); boots = new ItemStack(Items.LEATHER_BOOTS);
        } else if (level == 2) {
            helmet = new ItemStack(Items.CHAINMAIL_HELMET); chest = new ItemStack(Items.IRON_CHESTPLATE);
            legs = new ItemStack(Items.CHAINMAIL_LEGGINGS); boots = new ItemStack(Items.IRON_BOOTS);
        } else if (level == 3) {
            helmet = new ItemStack(Items.IRON_HELMET); chest = new ItemStack(Items.IRON_CHESTPLATE);
            legs = new ItemStack(Items.IRON_LEGGINGS); boots = new ItemStack(Items.IRON_BOOTS);
        } else {
            helmet = new ItemStack(Items.DIAMOND_HELMET); chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
            legs = new ItemStack(Items.DIAMOND_LEGGINGS); boots = new ItemStack(Items.DIAMOND_BOOTS);
        }
        equip(mob, EquipmentSlot.HEAD, helmet);
        equip(mob, EquipmentSlot.CHEST, chest);
        equip(mob, EquipmentSlot.LEGS, legs);
        equip(mob, EquipmentSlot.FEET, boots);
        if (mob instanceof Zombie && mob.getRandom().nextFloat() < 0.6F) {
            ItemStack weapon = level >= 4
                ? new ItemStack(mob.getRandom().nextBoolean() ? Items.DIAMOND_SWORD : Items.DIAMOND_AXE)
                : new ItemStack(mob.getRandom().nextBoolean() ? Items.IRON_SWORD : Items.IRON_AXE);
            mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.08F);
        } else if (mob instanceof Vindicator && level >= 4) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.08F);
        } else if (mob instanceof Skeleton && level >= 3) {
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.06F);
        } else if (mob instanceof Pillager && level >= 3) {
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.06F);
        }
        if (level >= 3 && mob.level() instanceof ServerLevel serverLevel) enchantOnePiece(mob, tier, serverLevel);
    }

    private static void enchantOnePiece(Mob mob, SettlementTier tier, ServerLevel level) {
        float chance = switch (tier) {
            case STRONGHOLD -> 0.05F;
            case SUMMIT -> 0.12F;
            case PINNACLE -> 0.18F;
            default -> 0.0F;
        };
        if (level.random.nextFloat() >= chance) return;
        java.util.List<EquipmentSlot> slots = java.util.List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND);
        java.util.List<EquipmentSlot> eligible = new java.util.ArrayList<>();
        for (EquipmentSlot slot : slots) {
            ItemStack stack = mob.getItemBySlot(slot);
            if (!stack.isEmpty() && EnchantmentHelper.canStoreEnchantments(stack)) eligible.add(slot);
        }
        if (eligible.isEmpty()) return;
        EquipmentSlot chosen = eligible.get(level.random.nextInt(eligible.size()));
        ItemStack stack = mob.getItemBySlot(chosen);
        ResourceKey<EnchantmentProvider> provider = ResourceKey.create(Registries.ENCHANTMENT_PROVIDER,
            ResourceLocation.parse("minecraft:mob_spawn_equipment"));
        EnchantmentHelper.enchantItemFromProvider(stack, level.registryAccess(), provider,
            level.getCurrentDifficultyAt(mob.blockPosition()), level.random);
        mob.setItemSlot(chosen, stack);
    }

    private static void equip(Mob mob, EquipmentSlot slot, ItemStack stack) {
        if (stack.isEmpty()) return;
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0.025F);
    }

    private static void empower(Monster mob, SettlementTier tier, String tag, String title,
                                ChatFormatting color, double healthMultiplier, double armorBonus) {
        mob.addTag(tag);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Math.min(100.0D, health.getBaseValue() * healthMultiplier));
            mob.setHealth((float)health.getValue());
        }
        addAttribute(mob, Attributes.ARMOR, armorBonus);
        if (tag.equals(ELITE_TAG)) {
            // Pillagers retain their vanilla movement speed at every world tier.
            if (!(mob instanceof Pillager)) mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 60 * 20, 0, true, false));
        } else if (tag.equals(CHAMPION_TAG)) {
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20 * 60 * 20, tier.ordinal() >= 5 ? 1 : 0, true, false));
        } else if (tag.equals(INVADER_TAG)) {
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 60 * 20, 0, true, false));
        }
        String mobName = mob.getType().getDescription().getString();
        mob.setCustomName(net.minecraft.network.chat.Component.literal(title + " " + mobName).withStyle(color));
        mob.setCustomNameVisible(true);
    }

    private static void announceInvader(Monster mob, SettlementTier tier) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(mob) <= 96.0D * 96.0D) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "A powerful invader has appeared nearby! (" + tier.label + " threat)").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
                SettlementNetworking.sendNotice(player, "INVADER SIGHTED", "A powerful enemy is roaming nearby.", 3);
            }
        }
    }
}
