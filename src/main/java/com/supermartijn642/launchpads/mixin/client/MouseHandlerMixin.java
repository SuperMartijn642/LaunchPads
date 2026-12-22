package com.supermartijn642.launchpads.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.supermartijn642.launchpads.client.AimMode;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In aim mode the scroll wheel changes the arc height instead of the hotbar slot.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Inject(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"), cancellable = true)
    private void onScroll(CallbackInfo ci, @Local(ordinal = 2) int scrolled){
        if(!AimMode.isAiming())
            return;
        AimMode.onScroll(scrolled);
        ci.cancel();
    }
}
