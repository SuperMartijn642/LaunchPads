package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the window of client game tests hidden, unless they're run with '-PshowClient'.
 */
@Mixin(Window.class)
public class WindowMixin {

    /**
     * The game never shows its window itself, it's visible from the start unless the hint says otherwise.
     */
    @Inject(
        method = "createGlfwWindow",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false)
    )
    private static void hideWindow(CallbackInfoReturnable<Long> callback){
        if(Boolean.getBoolean("launchpads.hideWindow"))
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
    }
}
