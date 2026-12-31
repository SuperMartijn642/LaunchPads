package com.supermartijn642.launchpads.mixin.client;

import com.supermartijn642.launchpads.client.FlightKeys;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends Input {

    @Inject(
        method = "tick",
        at = @At("TAIL")
    )
    private void tick(boolean movingSlowly, float slowdown, CallbackInfo ci){
        if(!FlightKeys.filter(this))
            return;
        float factor = movingSlowly ? slowdown : 1;
        this.forwardImpulse = impulse(this.up, this.down) * factor;
        this.leftImpulse = impulse(this.left, this.right) * factor;
    }

    @Unique
    private static float impulse(boolean positive, boolean negative){
        return positive == negative ? 0 : positive ? 1 : -1;
    }
}
