package com.supermartijn642.launchpads.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.supermartijn642.launchpads.client.AimMode;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Esc cancels aim mode instead of opening the pause menu.
 */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pauseGame(Z)V"))
    private void pauseGame(Minecraft minecraft, boolean pauseOnly, Operation<Void> original){
        if(AimMode.isAiming())
            AimMode.cancel();
        else
            original.call(minecraft, pauseOnly);
    }
}
