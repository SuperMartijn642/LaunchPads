package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An arrow that bounces off something leaves its arc.
 */
@Mixin(Projectile.class)
public class ProjectileMixin {

    @Inject(method = "onDeflection", at = @At("HEAD"))
    private void onDeflection(CallbackInfo ci){
        Flights.end((Projectile)(Object)this, Flights.EndReason.SERVER);
    }
}
