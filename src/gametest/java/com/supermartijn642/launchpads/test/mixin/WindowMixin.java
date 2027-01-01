package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps the window of client game tests hidden, unless they're run with '-PshowClient'.
 */
@Mixin(Window.class)
public class WindowMixin {

    /**
     * The window is created hidden and only shown once the game has set it up.
     */
    @Redirect(
        method = "show",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_ShowWindow(J)Z")
    )
    private boolean hideWindow(long window){
        return Boolean.getBoolean("launchpads.hideWindow") || SDLVideo.SDL_ShowWindow(window);
    }
}
