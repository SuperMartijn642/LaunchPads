package com.supermartijn642.launchpads.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
public class ItemEntityMixin {

    @ModifyReturnValue(
        method = "isMergable",
        at = @At("RETURN")
    )
    private boolean isMergable(boolean mergable){
        return mergable && !Flights.isFlying((ItemEntity)(Object)this);
    }
}
