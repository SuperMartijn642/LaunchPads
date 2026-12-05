package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Opening an elytra ends the flight and keeps its speed.
 */
@Mixin(Player.class)
public class PlayerMixin {

    @Inject(method = "startFallFlying", at = @At("HEAD"))
    private void startFallFlying(CallbackInfo ci){
        Flights.end((Player)(Object)this, Flights.EndReason.ELYTRA);
    }
}
