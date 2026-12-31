package com.supermartijn642.launchpads.mixin.client;

import com.supermartijn642.launchpads.client.FlightKeys;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends ClientInput {

    @Inject(
        method = "tick",
        at = @At("TAIL")
    )
    private void tick(boolean movingSlowly, float slowdown, CallbackInfo ci){
        Input filtered = FlightKeys.filter(this.keyPresses);
        if(filtered == this.keyPresses)
            return;
        this.keyPresses = filtered;
        float factor = movingSlowly ? slowdown : 1;
        this.forwardImpulse = impulse(filtered.forward(), filtered.backward()) * factor;
        this.leftImpulse = impulse(filtered.left(), filtered.right()) * factor;
    }

    @Unique
    private static float impulse(boolean positive, boolean negative){
        return positive == negative ? 0 : positive ? 1 : -1;
    }
}
