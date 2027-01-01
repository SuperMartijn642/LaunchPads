package com.supermartijn642.launchpads.test.mixin;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps the window of client game tests hidden, unless they're run with '-PshowClient'.
 */
@Mixin(Minecraft.class)
public class WindowMixin {

    /**
     * The window is created hidden and only shown once the game has set it up.
     */
    @Redirect(
        method = "<init>",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwShowWindow(J)V", remap = false)
    )
    private void hideWindow(long window){
        if(!Boolean.getBoolean("launchpads.hideWindow"))
            GLFW.glfwShowWindow(window);
    }
}
