package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Keeps the window of client game tests hidden, unless they're run with '-PshowClient'.
 */
@Mixin(Window.class)
public class WindowMixin {

    private static final long SDL_WINDOW_HIDDEN = 0x8;

    @ModifyArg(
        method = "createWindow",
        at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"),
        index = 3
    )
    private long hideWindow(long flags){
        return Boolean.getBoolean("launchpads.hideWindow") ? flags | SDL_WINDOW_HIDDEN : flags;
    }
}
