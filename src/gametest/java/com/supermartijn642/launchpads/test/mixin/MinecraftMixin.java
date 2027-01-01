package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives client game tests a turn after every client tick. Frames never run more than one tick, so the tests see each of them.
 * Also keeps the window of the tests hidden, unless they're run with '-PshowClient'.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Unique
    private boolean launchpadsTest$ticked;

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

    @Redirect(
        method = "runTick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DeltaTracker$Timer;advanceGameTime(J)I")
    )
    private int oneTickPerFrame(DeltaTracker.Timer timer, long time){
        int ticks = timer.advanceGameTime(time);
        if(!ClientTestRunner.isEnabled())
            return ticks;
        this.launchpadsTest$ticked = ticks > 0;
        return Math.min(ticks, 1);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;renderFrame(Z)V"))
    private void testTurn(boolean advanceGameTime, CallbackInfo ci){
        if(this.launchpadsTest$ticked){
            this.launchpadsTest$ticked = false;
            ClientTestRunner.afterClientTick((Minecraft)(Object)this);
        }
    }
}
