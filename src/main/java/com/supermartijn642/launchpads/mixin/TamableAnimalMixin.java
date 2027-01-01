package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pets teleport to their owner without calling the entity teleport methods.
 */
@Mixin(TamableAnimal.class)
public class TamableAnimalMixin {

    @Inject(
        method = "maybeTeleportTo",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/TamableAnimal;snapTo(DDDFF)V"
        )
    )
    private void maybeTeleportTo(int x, int y, int z, CallbackInfoReturnable<Boolean> ci){
        Flights.end((TamableAnimal)(Object)this, Flights.EndReason.TELEPORT);
    }
}
