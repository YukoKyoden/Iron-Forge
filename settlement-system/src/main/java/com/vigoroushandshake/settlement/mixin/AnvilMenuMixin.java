package com.vigoroushandshake.settlement.mixin;

import com.vigoroushandshake.settlement.KingdomGearEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Revalidate tier and XP on the server at the instant an output is taken. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    @Inject(method="mayPickup",at=@At("RETURN"),cancellable=true,require=1)
    private void vh$checkPickup(Player player,boolean hasStack,CallbackInfoReturnable<Boolean> cir) {
        if(cir.getReturnValue()&&player instanceof ServerPlayer p) {
            AnvilMenu menu=(AnvilMenu)(Object)this;
            if(!KingdomGearEvents.mayTakeAnvil(p,menu.getSlot(0).getItem(),menu.getSlot(2).getItem())) cir.setReturnValue(false);
        }
    }
}
