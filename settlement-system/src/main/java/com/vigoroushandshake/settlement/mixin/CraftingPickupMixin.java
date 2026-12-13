package com.vigoroushandshake.settlement.mixin;

import com.vigoroushandshake.settlement.KingdomGearEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
public abstract class CraftingPickupMixin {
    @Inject(method="mayPickup",at=@At("RETURN"),cancellable=true)
    private void vh$craftAccess(Player player,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValue()&&player instanceof ServerPlayer p&&(Object)this instanceof ResultSlot){
            Slot slot=(Slot)(Object)this;
            if(!KingdomGearEvents.allowed(p,slot.getItem()))cir.setReturnValue(false);
        }
    }
}
