package com.vigoroushandshake.settlement.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "xaero.map.gui.GuiMap", remap = false)
public interface XaeroWorldMapAccessor {
    @Accessor("cameraX") double settlement$getCameraX();
    @Accessor("cameraZ") double settlement$getCameraZ();
    @Accessor("scale") double settlement$getScale();
    @Accessor("mapProcessor") Object settlement$getMapProcessor();
}
