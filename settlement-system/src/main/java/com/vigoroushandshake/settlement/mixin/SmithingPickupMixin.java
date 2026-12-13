package com.vigoroushandshake.settlement.mixin;

import com.vigoroushandshake.settlement.KingdomGearEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SmithingMenu.class)
public abstract class SmithingPickupMixin {
    @Inject(method="mayPickup",at=@At("RETURN"),cancellable=true)
    private void vh$smithAccess(Player player,boolean hasStack,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValue()&&player instanceof ServerPlayer p){
            SmithingMenu menu=(SmithingMenu)(Object)this;
            if(!KingdomGearEvents.allowed(p,menu.getSlot(3).getItem()))cir.setReturnValue(false);
        }
    }
}
