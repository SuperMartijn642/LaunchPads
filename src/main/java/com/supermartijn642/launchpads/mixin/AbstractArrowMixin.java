package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.FlightArrow;
import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Arrows move themselves instead of through {@code Entity#move}, so their flights are followed here.
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin implements FlightArrow {

    @Shadow
    public int shakeTime;

    @Shadow
    protected abstract boolean isInGround();

    @Shadow
    protected abstract void setInGround(boolean inGround);

    @Shadow
    public abstract boolean isNoPhysics();

    @Override
    public boolean launchpads$isStuck(){
        return this.isInGround() && !this.isNoPhysics();
    }

    @Override
    public void launchpads$release(){
        this.setInGround(false);
        this.shakeTime = 0;
    }

    @Inject(
        method = "tick",
        at = @At("HEAD")
    )
    private void tickHead(CallbackInfo ci){
        Flights.beforeArrowTick((AbstractArrow)(Object)this);
    }

    @Inject(
        method = "tick",
        at = @At("RETURN")
    )
    private void tickReturn(CallbackInfo ci){
        Flights.afterArrowTick((AbstractArrow)(Object)this);
    }
}
