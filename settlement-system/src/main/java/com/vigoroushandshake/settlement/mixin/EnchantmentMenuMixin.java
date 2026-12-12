package com.vigoroushandshake.settlement.mixin;

import com.vigoroushandshake.settlement.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The ordinary table never produces above-vanilla levels; it obeys the kingdom's normal caps. */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
    @Unique private ServerPlayer vh$player;
    @Inject(method="<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",at=@At("RETURN"),require=1)
    private void vh$player(int id,Inventory inventory,ContainerLevelAccess access,CallbackInfo ci) {
        if(inventory.player instanceof ServerPlayer p) vh$player=p;
    }
    @Inject(method="getEnchantmentList",at=@At("RETURN"),cancellable=true,require=1)
    private void vh$cap(RegistryAccess registries,ItemStack stack,int slot,int level,CallbackInfoReturnable<List<EnchantmentInstance>> cir) {
        ServerPlayer p=vh$player;
        if(p==null||p.isCreative()||!SettlementConfig.ENABLE_GEAR_REQUIREMENTS.get()) return;
        if(!KingdomGearEvents.allowed(p,stack)) { cir.setReturnValue(List.of()); return; }
        int tier=SettlementData.get(p.server).equipmentTier(p.getUUID()).ordinal();
        List<EnchantmentInstance> capped=new ArrayList<>();
        for(EnchantmentInstance entry:cir.getReturnValue()) {
            int max=KingdomGearRules.limit(KingdomGear.enchantId(entry.enchantment),tier,entry.enchantment.value().getMaxLevel());
            int actual=Math.min(entry.level,max);
            if(actual>0) capped.add(new EnchantmentInstance(entry.enchantment,actual));
        }
        cir.setReturnValue(capped);
    }
}
