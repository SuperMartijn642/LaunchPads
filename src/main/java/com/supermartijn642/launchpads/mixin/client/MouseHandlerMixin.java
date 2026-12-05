package com.supermartijn642.launchpads.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.supermartijn642.launchpads.client.AimMode;
import net.minecraft.client.MouseHandler;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * In aim mode the scroll wheel changes the arc height instead of the hotbar slot.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @ModifyExpressionValue(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;"))
    private Vector2i onScroll(Vector2i wheel){
        if(!AimMode.isAiming() || (wheel.x == 0 && wheel.y == 0))
            return wheel;
        AimMode.onScroll(wheel.y == 0 ? -wheel.x : wheel.y);
        return new Vector2i();
    }
}
