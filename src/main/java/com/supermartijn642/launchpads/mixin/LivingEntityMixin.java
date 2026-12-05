package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Mobs don't steer while flying; players, and mounts a player controls, do.
 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 travel(Vec3 input){
        LivingEntity entity = (LivingEntity)(Object)this;
        if(Flights.isFlying(entity) && !(entity instanceof Player) && !(entity.getControllingPassenger() instanceof Player))
            return Vec3.ZERO;
        return input;
    }
}
