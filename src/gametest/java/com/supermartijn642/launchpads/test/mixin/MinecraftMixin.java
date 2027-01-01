package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives client game tests a turn after every client tick. Frames never run more than one tick, so the tests see each of them.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Unique
    private boolean launchpadsTest$ticked;

    @Redirect(
        method = "runTick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DeltaTracker$Timer;advanceTime(JZ)I")
    )
    private int oneTickPerFrame(DeltaTracker.Timer timer, long time, boolean advanceGameTime){
        int ticks = timer.advanceTime(time, advanceGameTime);
        if(!advanceGameTime || !ClientTestRunner.isEnabled())
            return ticks;
        this.launchpadsTest$ticked = ticks > 0;
        return Math.min(ticks, 1);
    }

    /**
     * The second error section of a frame is where its rendering starts.
     */
    @Inject(
        method = "runTick",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;setErrorSection(Ljava/lang/String;)V", ordinal = 1)
    )
    private void testTurn(boolean advanceGameTime, CallbackInfo ci){
        if(this.launchpadsTest$ticked){
            this.launchpadsTest$ticked = false;
            ClientTestRunner.afterClientTick((Minecraft)(Object)this);
        }
    }
}
