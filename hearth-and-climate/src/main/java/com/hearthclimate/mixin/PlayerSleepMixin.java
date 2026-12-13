package com.hearthclimate.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerSleepMixin {
    @Inject(method = "isSleepingLongEnough", at = @At("HEAD"), cancellable = true)
    private void hearthclimate$letNapFinish(CallbackInfoReturnable<Boolean> callback) {
        if ((Object)this instanceof ServerPlayer player && !player.isCreative()
                && player.isSleeping() && player.level().isDay()) {
            callback.setReturnValue(false);
        }
    }
}
