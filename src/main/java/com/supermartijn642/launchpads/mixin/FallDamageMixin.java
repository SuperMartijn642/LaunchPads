package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Overrides of {@link Entity#causeFallDamage} are targets too, since several don't call the super method first.
 */
@Mixin({Entity.class, LivingEntity.class, AbstractHorse.class, Llama.class, Creeper.class, Breeze.class, FallingBlockEntity.class, MinecartTNT.class})
public class FallDamageMixin {

    @Inject(
        method = "causeFallDamage",
        at = @At("HEAD"),
        cancellable = true
    )
    private void causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource, CallbackInfoReturnable<Boolean> ci){
        if(Flights.hasSafeFlight((Entity)(Object)this))
            ci.setReturnValue(false);
    }
}
