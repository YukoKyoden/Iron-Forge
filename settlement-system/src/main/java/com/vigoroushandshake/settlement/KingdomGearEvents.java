package com.vigoroushandshake.settlement;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class KingdomGearEvents {
    private KingdomGearEvents() {}
    private static final Map<UUID,Vec3> LAST_POS=new HashMap<>();
    private static final Map<UUID,SettlementNetworking.GearStatusS2C> LAST_STATUS=new HashMap<>();
    private static final Map<UUID,Integer> LAST_NOTICE=new HashMap<>();
    private static final Map<UUID,Integer> LAST_ACTION=new HashMap<>();
    private static void active(ServerPlayer p) { LAST_ACTION.put(p.getUUID(),p.tickCount); }

    public static int xp(int t) { return switch(t) {
        case 2 -> SettlementConfig.XP_ASCENT.get(); case 3 -> SettlementConfig.XP_STRONGHOLD.get();
        case 4 -> SettlementConfig.XP_SUMMIT.get(); case 5 -> SettlementConfig.XP_PINNACLE.get();
        default -> t>=6?Integer.MAX_VALUE:0;
    }; }
    public static int cost(int t) { return switch(t) {
        case 2 -> SettlementConfig.COST_ASCENT.get(); case 3 -> SettlementConfig.COST_STRONGHOLD.get();
        case 4 -> SettlementConfig.COST_SUMMIT.get(); case 5 -> SettlementConfig.COST_PINNACLE.get();
        default -> 1;
    }; }
    public static boolean allowed(ServerPlayer p,ItemStack s) {
        return p.isCreative()||p.isSpectator()||!SettlementConfig.ENABLE_GEAR_REQUIREMENTS.get()
            ||hasForgeAccess(p,s);
    }
    private static boolean hasForgeAccess(ServerPlayer p,ItemStack stack) {
        SettlementData data=SettlementData.get(p.server);
        SettlementData.Settlement kingdom=data.primaryForPlayer(p.getUUID());
        int required=KingdomGear.requiredForge(stack);
        return required==0 || kingdom!=null && kingdom.activeForgeLevel()>=required
            && data.equipmentTier(p.getUUID()).ordinal()>=KingdomGear.required(stack);
    }
    private static boolean denied(ServerPlayer p,ItemStack s) {
        if(allowed(p,s)) return false;
        Integer old=LAST_NOTICE.get(p.getUUID());
        if(old==null||p.tickCount-old>=40||p.tickCount<old) {
            LAST_NOTICE.put(p.getUUID(),p.tickCount);
            p.displayClientMessage(Component.literal("Requires forge level "+KingdomGear.requiredForge(s)+" and "+KingdomGear.label(KingdomGear.required(s))+" equipment access.").withStyle(ChatFormatting.RED),true);
        }
        return true;
    }
    public static void attack(AttackEntityEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) { if(denied(p,p.getMainHandItem())) e.setCanceled(true); else active(p); }
    }
    public static void damage(LivingIncomingDamageEvent e) {
        if(e.getSource().getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity()==p
            && denied(p,p.getMainHandItem())) e.setCanceled(true);
    }
    public static void breakBlock(BlockEvent.BreakEvent e) {
        if(e.getPlayer() instanceof ServerPlayer p) { if(denied(p,p.getMainHandItem())) e.setCanceled(true); else active(p); }
    }
    public static void speed(PlayerEvent.BreakSpeed e) {
        if(e.getEntity() instanceof ServerPlayer p && !allowed(p,p.getMainHandItem())) e.setCanceled(true);
    }
    public static void useItem(PlayerInteractEvent.RightClickItem e) {
        if(e.getEntity() instanceof ServerPlayer p) { if(denied(p,e.getItemStack())) e.setCanceled(true); else active(p); }
    }
    public static void useBlock(PlayerInteractEvent.RightClickBlock e) {
        if(e.getEntity() instanceof ServerPlayer p) { if(denied(p,e.getItemStack())) e.setCanceled(true); else active(p); }
    }
    public static void useEntity(PlayerInteractEvent.EntityInteract e) {
        if(e.getEntity() instanceof ServerPlayer p) { if(denied(p,e.getItemStack())) e.setCanceled(true); else active(p); }
    }
    public static void useStart(LivingEntityUseItemEvent.Start e) {
        if(e.getEntity() instanceof ServerPlayer p && denied(p,e.getItem())) e.setCanceled(true);
    }
    public static void useTick(LivingEntityUseItemEvent.Tick e) {
        if(e.getEntity() instanceof ServerPlayer p && denied(p,e.getItem())) e.setCanceled(true);
    }
    public static void bow(ArrowLooseEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && denied(p,e.getBow())) e.setCanceled(true);
    }
    public static void tick(PlayerTickEvent.Post e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        SettlementData data=SettlementData.get(p.server);
        if(!p.isCreative()&&!p.isSpectator()&&SettlementConfig.ENABLE_GEAR_REQUIREMENTS.get()) {
            for(EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.OFFHAND)) {
                ItemStack stack=p.getItemBySlot(slot);
                if(stack.isEmpty()||allowed(p,stack)) continue;
                ItemStack returned=stack.copy();
                p.setItemSlot(slot,ItemStack.EMPTY);
                if(!p.getInventory().add(returned)&&!returned.isEmpty()) {
                    var dropped=p.drop(returned,false);
                    if(dropped!=null) dropped.setTarget(p.getUUID());
                }
                denied(p,stack);
            }
        }
        if(p.tickCount%20!=0) return;
        Vec3 old=LAST_POS.put(p.getUUID(),p.position());
        SettlementData.Settlement s=data.primaryForPlayer(p.getUUID());
        if(!p.isCreative()&&!p.isSpectator()&&data.isRecruit(s,p.getUUID())
            &&(old!=null&&p.position().distanceToSqr(old)>0.04D || p.tickCount-LAST_ACTION.getOrDefault(p.getUUID(),-10000)<100)) data.recruitActivity(p,1);
        var status=new SettlementNetworking.GearStatusS2C(data.equipmentTier(p.getUUID()).ordinal(),
            data.isRecruit(s,p.getUUID()),SettlementConfig.ENABLE_GEAR_REQUIREMENTS.get(),data.citizenshipStatus(p.getUUID()),xp(2),xp(3),xp(4),xp(5));
        if(!status.equals(LAST_STATUS.put(p.getUUID(),status))) PacketDistributor.sendToPlayer(p,status);
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        LAST_STATUS.remove(e.getEntity().getUUID()); LAST_POS.remove(e.getEntity().getUUID()); LAST_ACTION.remove(e.getEntity().getUUID());
    }
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id=e.getEntity().getUUID(); LAST_STATUS.remove(id); LAST_POS.remove(id); LAST_NOTICE.remove(id); LAST_ACTION.remove(id);
    }
    public static int citizenshipSupplies(ServerPlayer p,SettlementData data,SettlementData.Settlement s) {
        if(!data.isRecruit(s,p.getUUID())||p.isCreative()||p.isSpectator()) return 0;
        int n=Math.max(0,SettlementConfig.CITIZEN_MATERIALS.get()-s.recruits.get(p.getUUID()).materials);
        if(n==0) return 0;
        if(!SettlementBlueprintConstructionData.consumeMaterials(p.getInventory(),Map.of("minecraft:iron_ingot",n))) return 0;
        data.recruitContribution(p,s,n); return n;
    }
    public static void anvil(AnvilUpdateEvent e) {
        if(!(e.getPlayer() instanceof ServerPlayer p)||e.getRight().isEmpty()||e.getLeft().isEmpty()) return;
        ItemStack left=e.getLeft(), right=e.getRight();
        boolean books=left.is(Items.ENCHANTED_BOOK);
        boolean repair=left.isDamageableItem() && left.is(right.getItem());
        if(!right.is(Items.ENCHANTED_BOOK) && !repair) return;
        var existing=EnchantmentHelper.getEnchantmentsForCrafting(left);
        var additions=EnchantmentHelper.getEnchantmentsForCrafting(right);
        Map<Holder<Enchantment>,Integer> merged=new LinkedHashMap<>();
        for(var ent:existing.entrySet()) merged.put(ent.getKey(),ent.getIntValue());
        boolean extended=KingdomGear.xpTier(left)>0, changed=false;
        for(var ent:additions.entrySet()) {
            var enchant=ent.getKey(); int incoming=ent.getIntValue();
            int vanilla=enchant.value().getMaxLevel(); String id=KingdomGear.enchantId(enchant);
            int prev=merged.getOrDefault(enchant,0);
            int result=prev==incoming?Math.min(prev+1,Math.max(prev,KingdomGearRules.combineLimit(id,vanilla))):Math.max(prev,incoming);
            if(result>vanilla) extended=true;
            if(result<=prev) continue;
            if(!books && !enchant.value().canEnchant(left)) continue;
            if(merged.keySet().stream().anyMatch(other -> !other.equals(enchant)&&!Enchantment.areCompatible(other,enchant))) continue;
            if(result>KingdomGearRules.limit(id,5,vanilla)) { e.setCanceled(true); return; }
            merged.put(enchant,result); changed=true;
        }
        if(!extended) return;
        ItemStack out=left.copyWithCount(1);
        if(repair) {
            int repaired=Math.max(0,left.getDamageValue()-(right.getMaxDamage()-right.getDamageValue())-left.getMaxDamage()*12/100);
            if(repaired<left.getDamageValue()) { out.setDamageValue(repaired); changed=true; }
        }
        if(!changed) { e.setCanceled(true); return; }
        EnchantmentHelper.updateEnchantments(out,m -> merged.forEach(m::set));
        if(e.getName()!=null) {
            if(e.getName().isBlank()) out.remove(DataComponents.CUSTOM_NAME);
            else if(!e.getName().equals(left.getHoverName().getString())) out.set(DataComponents.CUSTOM_NAME,Component.literal(e.getName()));
        }
        if(!allowed(p,out)) { e.setCanceled(true); return; }
        int tier=KingdomGear.xpTier(out);
        if(tier>=6) { e.setCanceled(true); return; }
        e.setOutput(out); e.setMaterialCost(1); e.setCost(cost(tier));
    }
    public static boolean mayTakeAnvil(ServerPlayer p,ItemStack left,ItemStack output) {
        if(p.isCreative()) return true;
        if(output.isEmpty()) return false;
        var before=EnchantmentHelper.getEnchantmentsForCrafting(left);
        var after=EnchantmentHelper.getEnchantmentsForCrafting(output);
        int changedTier=0; boolean added=false;
        for(var ent:after.entrySet()) if(ent.getIntValue()>before.getLevel(ent.getKey())) {
            added=true;
            if(ent.getIntValue()>ent.getKey().value().getMaxLevel()) changedTier=Math.max(changedTier,KingdomGear.enchantTier(ent.getKey(),ent.getIntValue()));
        }
        if(!added) return true;
        return allowed(p,output)&&p.experienceLevel>=xp(changedTier);
    }
    public static void raidReward(ServerPlayer p,int tier) {
        if(tier>=2&&p.getRandom().nextFloat()<0.12F) giveBook(p,tier,false);
    }
    public static void bossReward(LivingDeathEvent e) {
        if(!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        if(!(e.getEntity() instanceof WitherBoss||e.getEntity() instanceof EnderDragon)) return;
        if(p.getRandom().nextFloat()<0.40F) giveBook(p,e.getEntity() instanceof EnderDragon?5:4,true);
    }
    private static void giveBook(ServerPlayer p,int tier,boolean boss) {
        var registry=p.serverLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        List<Holder<Enchantment>> possible=new ArrayList<>();
        registry.holders().forEach(h -> {
            int vanilla=h.value().getMaxLevel();
            if(KingdomGearRules.limit(KingdomGear.enchantId(h),tier,vanilla)>vanilla) possible.add(h);
        });
        if(possible.isEmpty()) return;
        var enchant=possible.get(p.getRandom().nextInt(possible.size()));
        int vanilla=enchant.value().getMaxLevel();
        int max=KingdomGearRules.limit(KingdomGear.enchantId(enchant),tier,vanilla);
        if(!boss) max=Math.min(max,KingdomGearRules.combineLimit(KingdomGear.enchantId(enchant),vanilla));
        if(max<=vanilla) return;
        ItemStack book=new ItemStack(Items.ENCHANTED_BOOK);
        int value=max;
        EnchantmentHelper.updateEnchantments(book,m->m.set(enchant,value));
        if(!p.getInventory().add(book)&&!book.isEmpty()) p.drop(book,false);
    }
}
