package com.supermartijn642.launchpads.test.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client game tests never move or capture the real mouse.
 */
@Mixin(InputConstants.class)
public class InputConstantsMixin {

    @Inject(method = {"grabMouse", "releaseMouse"}, at = @At("HEAD"), cancellable = true)
    private static void keepRealMouse(CallbackInfo ci){
        if(ClientTestRunner.isEnabled())
            ci.cancel();
    }
}
