package com.vigoroushandshake.settlement.mixin.client;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.vigoroushandshake.settlement.SettlementClient;

@Pseudo
@Mixin(targets = "xaero.map.gui.GuiMap", remap = false)
public abstract class XaeroWorldMapMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
        at = @At("TAIL"), remap = false, require = 0)
    private void settlement$renderKingdomBorders(GuiGraphics graphics, int mouseX, int mouseY,
                                                   float partialTick, CallbackInfo callback) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) return;
            XaeroWorldMapAccessor accessor = (XaeroWorldMapAccessor)(Object)this;
            double guiScale = (double)minecraft.getWindow().getWidth()
                / Math.max(1, minecraft.getWindow().getGuiScaledWidth());
            double mapScale = accessor.settlement$getScale() / guiScale;
            ResourceLocation dimension = settlement$viewedDimension(accessor, minecraft);
            SettlementClient.renderKingdomMapOverlay(graphics, accessor.settlement$getCameraX(),
                accessor.settlement$getCameraZ(), mapScale,
                minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight(), dimension);
        } catch (Throwable ignored) {
            // Xaero is an optional client integration; the settlement mod remains standalone.
        }
    }

    private static ResourceLocation settlement$viewedDimension(XaeroWorldMapAccessor accessor, Minecraft minecraft) {
        try {
            Object processor = accessor.settlement$getMapProcessor();
            Method getMapWorld = processor.getClass().getMethod("getMapWorld");
            Object mapWorld = getMapWorld.invoke(processor);
            Method getCurrentDimension = mapWorld.getClass().getMethod("getCurrentDimension");
            Object currentDimension = getCurrentDimension.invoke(mapWorld);
            Method getDimId = currentDimension.getClass().getMethod("getDimId");
            Object dimId = getDimId.invoke(currentDimension);
            if (dimId instanceof ResourceKey<?> key) return key.location();
        } catch (Throwable ignored) {
        }
        return minecraft.level == null ? null : minecraft.level.dimension().location();
    }
}
