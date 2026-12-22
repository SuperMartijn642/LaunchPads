package com.supermartijn642.launchpads.test.mixin;

import net.neoforged.neoforge.client.loading.earlydisplay.EarlyWindowHandoff;
import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NeoForge shows the window itself once the game is loaded, which would undo creating it hidden.
 */
@Mixin(value = EarlyWindowHandoff.class, remap = false)
public class EarlyWindowHandoffMixin {

    @Redirect(method = "completeWindowHandoff", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_ShowWindow(J)Z"))
    private static boolean keepHidden(long window){
        return Boolean.getBoolean("launchpads.hideWindow") || SDLVideo.SDL_ShowWindow(window);
    }
}
